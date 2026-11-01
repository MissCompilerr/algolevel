"""
Python Trace Harness
Wraps user code with sys.settrace to record execution steps.
Filters execution strictly to the user script file.
Emits structured JSON trace between start/end delimiter tokens.
"""

import sys
import io
import json
import os
try:
    from services.tracer.serializer import safe_serialize
except ImportError:
    try:
        from tracer.serializer import safe_serialize
    except ImportError:
        from serializer import safe_serialize

MAX_STEPS = 2000
MAX_TRACE_SIZE_BYTES = 1024 * 1024  # 1 MB

class TraceLimitExceeded(Exception):
    pass

class TraceHarness:
    def __init__(self, target_filename, max_steps=MAX_STEPS):
        self.target_filename = os.path.abspath(target_filename)
        self.max_steps = max_steps
        self.steps = []
        self.status = "ok"
        self.error_info = None
        self.step_counter = 0
        self.stdout_capture = io.StringIO()
        self.last_stdout_pos = 0

    def trace_callback(self, frame, event, arg):
        # Filter: only trace code originating inside the target user script
        frame_filename = os.path.abspath(frame.f_code.co_filename)
        if frame_filename != self.target_filename:
            return self.trace_callback

        # We care about: line execution, function call/return, exception
        if event not in ("line", "call", "return", "exception"):
            return self.trace_callback

        if self.step_counter >= self.max_steps:
            self.status = "step_limit"
            raise TraceLimitExceeded("Step cap exceeded")

        # Capture incremental stdout emitted since the last step
        curr_stdout = self.stdout_capture.getvalue()
        step_stdout = curr_stdout[self.last_stdout_pos:]
        self.last_stdout_pos = len(curr_stdout)

        # Filter out harness/internal locals if any
        local_vars = {}
        for k, v in frame.f_locals.items():
            if k.startswith("__") and k.endswith("__"):
                continue
            local_vars[k] = safe_serialize(v)

        explain_text = None
        if event == "exception":
            exc_type, exc_val, _ = arg
            self.error_info = {
                "type": getattr(exc_type, "__name__", str(exc_type)),
                "message": str(exc_val),
                "line": frame.f_lineno
            }
            explain_text = f"Exception: {self.error_info['type']} - {self.error_info['message']}"

        step_record = {
            "i": self.step_counter,
            "line": frame.f_lineno,
            "event": event,
            "func": frame.f_code.co_name,
            "locals": local_vars,
            "stdout": step_stdout,
            "explain": explain_text
        }

        self.steps.append(step_record)
        self.step_counter += 1

        return self.trace_callback

    def build_trace_payload(self):
        # Remaining stdout
        remaining_stdout = self.stdout_capture.getvalue()[self.last_stdout_pos:]
        if remaining_stdout and self.steps:
            self.steps[-1]["stdout"] += remaining_stdout

        payload = {
            "version": 1,
            "status": self.status,
            "steps": self.steps,
            "error": self.error_info,
            "meta": {
                "stepCount": len(self.steps),
                "truncated": self.status == "step_limit"
            }
        }
        return payload

def run_traced_code(code_str, start_token="__TRACE_START__", end_token="__TRACE_END__", max_steps=MAX_STEPS, stdin_content=""):
    # Target virtual filename
    target_file = os.path.abspath("user_code.py")
    harness = TraceHarness(target_filename=target_file, max_steps=max_steps)

    # Prepare isolated environment
    old_stdout = sys.stdout
    old_stdin = sys.stdin
    sys.stdout = harness.stdout_capture
    if stdin_content is not None:
        sys.stdin = io.StringIO(stdin_content)

    compiled = None
    try:
        compiled = compile(code_str, target_file, "exec")
    except SyntaxError as se:
        sys.stdout = old_stdout
        sys.stdin = old_stdin
        return {
            "version": 1,
            "status": "error",
            "steps": [],
            "error": {
                "type": "SyntaxError",
                "message": str(se),
                "line": se.lineno or 1
            },
            "meta": { "stepCount": 0, "truncated": false }
        }

    exec_globals = {
        "__name__": "__main__",
        "__file__": target_file,
        "__builtins__": __builtins__,
    }

    sys.settrace(harness.trace_callback)
    try:
        exec(compiled, exec_globals)
    except TraceLimitExceeded:
        harness.status = "step_limit"
    except Exception as e:
        harness.status = "error"
        if not harness.error_info:
            # Capture if not caught by trace callback
            tb = sys.exc_info()[2]
            line_no = tb.tb_next.tb_lineno if tb and tb.tb_next else 1
            harness.error_info = {
                "type": type(e).__name__,
                "message": str(e),
                "line": line_no
            }
    finally:
        sys.settrace(None)
        sys.stdout = old_stdout
        sys.stdin = old_stdin

    result = harness.build_trace_payload()

    # Size cap validation
    serialized_json = json.dumps(result)
    if len(serialized_json.encode('utf-8')) > MAX_TRACE_SIZE_BYTES:
        # Gracefully truncate steps to stay within 1MB cap
        while len(serialized_json.encode('utf-8')) > MAX_TRACE_SIZE_BYTES and len(result["steps"]) > 10:
            result["steps"] = result["steps"][:int(len(result["steps"]) * 0.75)]
            result["meta"]["truncated"] = True
            result["meta"]["stepCount"] = len(result["steps"])
            serialized_json = json.dumps(result)

    return result

if __name__ == "__main__":
    import argparse

    parser = argparse.ArgumentParser()
    parser.add_argument("--code-file", required=True)
    parser.add_argument("--start-token", default="__TRACE_START__")
    parser.add_argument("--end-token", default="__TRACE_END__")
    parser.add_argument("--max-steps", type=int, default=MAX_STEPS)
    args = parser.parse_args()

    with open(args.code_file, "r", encoding="utf-8") as f:
        user_code = f.read()

    trace_result = run_traced_code(
        user_code,
        start_token=args.start_token,
        end_token=args.end_token,
        max_steps=args.max_steps
    )

    print(args.start_token)
    print(json.dumps(trace_result))
    print(args.end_token)

