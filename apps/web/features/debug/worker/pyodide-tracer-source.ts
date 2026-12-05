export const PYODIDE_TRACER_SOURCE = `"""
Browser Pyodide Trace Harness (ported from services/tracer/harness.py & serializer.py).
Scopes sys.settrace strictly to /tmp/user_code.py so Pyodide internals are never traced.
"""

import io
import json
import math
import os
import sys

MAX_STEPS = 2000
MAX_TRACE_SIZE_BYTES = 1024 * 1024  # 1 MB
MAX_STDOUT_CHARS = 65536


def safe_serialize(value, max_depth=3, max_len=50, max_str_len=100, seen=None):
    if seen is None:
        seen = set()

    if value is None:
        return None
    if isinstance(value, bool):
        return value
    if isinstance(value, (int, float)):
        if math.isnan(value) or math.isinf(value):
            return str(value)
        return value

    if isinstance(value, str):
        if len(value) > max_str_len:
            return value[:max_str_len] + f"... [+{len(value) - max_str_len} chars]"
        return value

    if isinstance(value, (bytes, bytearray)):
        b_repr = repr(value)
        if len(b_repr) > max_str_len:
            return b_repr[:max_str_len] + "..."
        return b_repr

    if max_depth <= 0:
        return "<depth_limit_exceeded>"

    val_id = id(value)
    if val_id in seen:
        return "<circular_ref>"

    if isinstance(value, (list, tuple, set, frozenset)):
        seen_child = seen.copy()
        seen_child.add(val_id)
        items = list(value)
        truncated = len(items) > max_len
        serialized = [
            safe_serialize(x, max_depth - 1, max_len, max_str_len, seen_child)
            for x in items[:max_len]
        ]
        if truncated:
            serialized.append(f"... +{len(items) - max_len} more")
        return serialized

    if isinstance(value, dict):
        seen_child = seen.copy()
        seen_child.add(val_id)
        items = list(value.items())
        truncated = len(items) > max_len
        serialized_dict = {}
        for k, v in items[:max_len]:
            key_str = str(k) if isinstance(k, (int, float, bool, str)) else repr(k)
            if len(key_str) > 30:
                key_str = key_str[:30] + "..."
            serialized_dict[key_str] = safe_serialize(
                v, max_depth - 1, max_len, max_str_len, seen_child
            )
        if truncated:
            serialized_dict["__truncated__"] = f"... +{len(items) - max_len} more entries"
        return serialized_dict

    if callable(value):
        return f"<function {getattr(value, '__name__', repr(value))}>"

    try:
        r = repr(value)
        if len(r) > max_str_len:
            return r[:max_str_len] + "..."
        return r
    except Exception:
        return "<unprintable_object>"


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
        frame_filename = os.path.abspath(frame.f_code.co_filename)
        if frame_filename != self.target_filename:
            return self.trace_callback

        if event not in ("line", "call", "return", "exception"):
            return self.trace_callback

        if self.step_counter >= self.max_steps:
            self.status = "step_limit"
            raise TraceLimitExceeded("Step cap exceeded")

        curr_stdout = self.stdout_capture.getvalue()
        if len(curr_stdout) > MAX_STDOUT_CHARS:
            curr_stdout = curr_stdout[:MAX_STDOUT_CHARS]
        step_stdout = curr_stdout[self.last_stdout_pos :]
        self.last_stdout_pos = len(curr_stdout)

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
                "line": frame.f_lineno,
            }
            explain_text = (
                f"Exception: {self.error_info['type']} - {self.error_info['message']}"
            )

        self.steps.append(
            {
                "i": self.step_counter,
                "line": frame.f_lineno,
                "event": event,
                "func": frame.f_code.co_name,
                "locals": local_vars,
                "stdout": step_stdout,
                "explain": explain_text,
            }
        )
        self.step_counter += 1
        return self.trace_callback

    def build_trace_payload(self):
        full_stdout = self.stdout_capture.getvalue()
        if len(full_stdout) > MAX_STDOUT_CHARS:
            full_stdout = full_stdout[:MAX_STDOUT_CHARS]
        remaining_stdout = full_stdout[self.last_stdout_pos :]
        if remaining_stdout and self.steps:
            self.steps[-1]["stdout"] += remaining_stdout

        return {
            "version": 1,
            "status": self.status,
            "steps": self.steps,
            "error": self.error_info,
            "meta": {
                "stepCount": len(self.steps),
                "truncated": self.status == "step_limit",
            },
        }


def run_traced_code(code_str, max_steps=MAX_STEPS, stdin_content=""):
    target_file = os.path.abspath("/tmp/user_code.py")
    harness = TraceHarness(target_filename=target_file, max_steps=max_steps)

    old_stdout = sys.stdout
    old_stdin = sys.stdin
    sys.stdout = harness.stdout_capture
    sys.stdin = io.StringIO(stdin_content or "")

    try:
        compiled = compile(code_str, target_file, "exec")
    except SyntaxError as se:
        sys.stdout = old_stdout
        sys.stdin = old_stdin
        return json.dumps(
            {
                "version": 1,
                "status": "syntax_error",
                "steps": [],
                "error": {
                    "type": "SyntaxError",
                    "message": str(se),
                    "line": se.lineno or 1,
                },
                "meta": {"stepCount": 0, "truncated": False},
            }
        )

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
            tb = sys.exc_info()[2]
            line_no = tb.tb_next.tb_lineno if tb and tb.tb_next else 1
            harness.error_info = {
                "type": type(e).__name__,
                "message": str(e),
                "line": line_no,
            }
    finally:
        sys.settrace(None)
        sys.stdout = old_stdout
        sys.stdin = old_stdin

    result = harness.build_trace_payload()
    serialized_json = json.dumps(result)
    if len(serialized_json.encode("utf-8")) > MAX_TRACE_SIZE_BYTES:
        while (
            len(serialized_json.encode("utf-8")) > MAX_TRACE_SIZE_BYTES
            and len(result["steps"]) > 10
        ):
            result["steps"] = result["steps"][: int(len(result["steps"]) * 0.75)]
            result["meta"]["truncated"] = True
            result["meta"]["stepCount"] = len(result["steps"])
            serialized_json = json.dumps(result)

    return serialized_json
`;
