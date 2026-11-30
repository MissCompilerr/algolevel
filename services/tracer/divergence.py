"""
AlgoLevel Divergence Comparator (Phase 0 Spike)
Compares a student's code trace against a reference implementation trace.
Detects the exact first step where key variables (lo, hi, mid, etc.) diverge,
and handles awkward cases like different step counts, alternate valid structures,
and student infinite loops.
"""

from typing import Dict, List, Optional, Any
try:
    from tracer.harness import run_traced_code
except ImportError:
    from harness import run_traced_code

DEFAULT_KEY_VARS = ("lo", "hi", "mid", "result", "target", "ans")

class DivergenceResult:
    def __init__(
        self,
        has_divergence: bool,
        step_index: Optional[int] = None,
        line: Optional[int] = None,
        variable: Optional[str] = None,
        expected: Any = None,
        actual: Any = None,
        explanation: str = "",
        status: str = "ok",
        reliability_score: float = 1.0,
        metadata: Optional[Dict[str, Any]] = None
    ):
        self.has_divergence = has_divergence
        self.step_index = step_index
        self.line = line
        self.variable = variable
        self.expected = expected
        self.actual = actual
        self.explanation = explanation
        self.status = status
        self.reliability_score = reliability_score
        self.metadata = metadata or {}

    def to_dict(self) -> Dict[str, Any]:
        return {
            "hasDivergence": self.has_divergence,
            "stepIndex": self.step_index,
            "line": self.line,
            "variable": self.variable,
            "expected": self.expected,
            "actual": self.actual,
            "explanation": self.explanation,
            "status": self.status,
            "reliabilityScore": self.reliability_score,
            "metadata": self.metadata
        }

def extract_state_snapshots(steps: List[Dict[str, Any]], key_vars: List[str]) -> List[Dict[str, Any]]:
    snapshots = []
    last_state = None

    for step in steps:
        locals_dict = step.get("locals", {})
        current_state = {k: locals_dict[k] for k in key_vars if k in locals_dict}
        if not current_state:
            continue

        if current_state != last_state:
            snapshots.append({
                "step_index": step.get("i", 0),
                "line": step.get("line", 0),
                "state": current_state,
                "func": step.get("func", ""),
                "event": step.get("event", "")
            })
            last_state = current_state

    return snapshots

def compare_traces(
    ref_trace: Dict[str, Any],
    student_trace: Dict[str, Any],
    key_vars: Optional[List[str]] = None
) -> DivergenceResult:
    if key_vars is None:
        key_vars = list(DEFAULT_KEY_VARS)

    ref_snapshots = extract_state_snapshots(ref_trace.get("steps", []), key_vars)
    student_snapshots = extract_state_snapshots(student_trace.get("steps", []), key_vars)

    min_len = min(len(ref_snapshots), len(student_snapshots))

    for i in range(min_len):
        ref_state = ref_snapshots[i]["state"]
        stud_snap = student_snapshots[i]
        stud_state = stud_snap["state"]

        common_keys = [k for k in key_vars if k in ref_state and k in stud_state]
        for k in common_keys:
            if ref_state[k] != stud_state[k]:
                return DivergenceResult(
                    has_divergence=True,
                    step_index=stud_snap["step_index"],
                    line=stud_snap["line"],
                    variable=k,
                    expected=ref_state[k],
                    actual=stud_state[k],
                    explanation=(
                        f"At line {stud_snap['line']}, key variable '{k}' diverged: "
                        f"expected {ref_state[k]}, but got {stud_state[k]}."
                    ),
                    status="diverged",
                    reliability_score=0.98,
                    metadata={"snapshotIndex": i}
                )

    if student_trace.get("status") == "error":
        err = student_trace.get("error") or {}
        line = err.get("line", 1)
        err_type = err.get("type", "Error")
        err_msg = err.get("message", "Runtime exception")
        return DivergenceResult(
            has_divergence=True,
            step_index=len(student_trace.get("steps", [])) - 1,
            line=line,
            variable=None,
            expected="Clean execution",
            actual=f"{err_type}: {err_msg}",
            explanation=f"Student code crashed at line {line} with {err_type}: {err_msg}",
            status="student_error",
            reliability_score=1.0
        )

    if student_trace.get("status") == "step_limit":
        steps = student_trace.get("steps", [])
        last_step = steps[-1] if steps else {}
        last_line = last_step.get("line", 1)
        return DivergenceResult(
            has_divergence=True,
            step_index=last_step.get("i", len(steps) - 1),
            line=last_line,
            variable="iteration",
            expected="Loop termination within bounds",
            actual=f"Exceeded maximum step limit ({len(steps)} steps)",
            explanation=f"Infinite loop detected around line {last_line}. The loop failed to terminate.",
            status="step_limit",
            reliability_score=0.95
        )

    if len(student_snapshots) < len(ref_snapshots):
        missing_snap = ref_snapshots[len(student_snapshots)]
        stud_last = student_snapshots[-1] if student_snapshots else {"step_index": 0, "line": 1}
        return DivergenceResult(
            has_divergence=True,
            step_index=stud_last.get("step_index", 0),
            line=stud_last.get("line", 1),
            variable="control_flow",
            expected=f"Continue execution with state {missing_snap['state']}",
            actual="Terminated prematurely",
            explanation=f"Student code exited prematurely before reaching all necessary search steps.",
            status="early_termination",
            reliability_score=0.90
        )

    if len(student_snapshots) > len(ref_snapshots):
        extra_snap = student_snapshots[len(ref_snapshots)]
        return DivergenceResult(
            has_divergence=True,
            step_index=extra_snap.get("step_index", 0),
            line=extra_snap.get("line", 1),
            variable="control_flow",
            expected="Search termination",
            actual=f"Continued executing with state {extra_snap['state']}",
            explanation=f"Student code executed redundant iterations after the target condition was already met.",
            status="extra_steps",
            reliability_score=0.88
        )

    ref_final = ref_trace.get("steps", [])[-1].get("locals", {}) if ref_trace.get("steps") else {}
    stud_final = student_trace.get("steps", [])[-1].get("locals", {}) if student_trace.get("steps") else {}

    for res_var in ("ans", "result", "target_idx"):
        if res_var in ref_final and res_var in stud_final:
            if ref_final[res_var] != stud_final[res_var]:
                last_step = student_trace.get("steps", [])[-1]
                return DivergenceResult(
                    has_divergence=True,
                    step_index=last_step.get("i", 0),
                    line=last_step.get("line", 1),
                    variable=res_var,
                    expected=ref_final[res_var],
                    actual=stud_final[res_var],
                    explanation=f"Final answer '{res_var}' mismatch: expected {ref_final[res_var]}, got {stud_final[res_var]}.",
                    status="diverged",
                    reliability_score=1.0
                )

    return DivergenceResult(
        has_divergence=False,
        explanation="Student code execution matches the reference implementation.",
        status="equivalent",
        reliability_score=1.0
    )

def run_divergence_spike(reference_code: str, student_code: str, key_vars: Optional[List[str]] = None) -> Dict[str, Any]:
    ref_trace = run_traced_code(reference_code)
    stud_trace = run_traced_code(student_code)
    diff = compare_traces(ref_trace, stud_trace, key_vars)

    return {
        "divergence": diff.to_dict(),
        "referenceTrace": ref_trace,
        "studentTrace": stud_trace
    }
