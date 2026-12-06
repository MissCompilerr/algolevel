"""
Two-Stage Divergence Engine (Phase 6 Chunk 4).

Stage 1: Output Comparison on `reference.test_inputs`.
  If all test cases produce exact `expected_output`, returns `hasDivergence = False`
  (zero false positives on valid alternate structures like `left/right`, recursion, or `[lo, hi)`).

Stage 2: Semantic-Checkpoint Trace Alignment + Variable Normalization.
  Only runs on the first failing test case, normalizing common variable aliases
  and returning `{ checkpoint, stepIndex, line, variable, expected, actual, explanation }`.
"""

from __future__ import annotations

import json
import pathlib
from typing import Any, Dict, List, Optional, Tuple

try:
    from tracer.harness import run_traced_code
except ImportError:
    from harness import run_traced_code

VAR_ALIASES: Dict[str, str] = {
    "left": "lo",
    "low": "lo",
    "l": "lo",
    "start": "lo",
    "right": "hi",
    "high": "hi",
    "r": "hi",
    "end": "hi",
    "m": "mid",
    "middle": "mid",
    "res": "merged",
    "result": "merged",
    "out": "merged",
    "q": "queue",
    "seen": "visited",
    "vis": "visited",
    "traversal": "order",
}


def normalize_locals(
    locals_dict: Dict[str, Any], semantic_vars: List[str]
) -> Dict[str, Any]:
    semantic_set = set(semantic_vars)
    normalized: Dict[str, Any] = {}
    for k, v in locals_dict.items():
        if k in semantic_set:
            normalized[k] = v
        elif k in VAR_ALIASES and VAR_ALIASES[k] in semantic_set:
            target = VAR_ALIASES[k]
            if target not in normalized:
                normalized[target] = v
    return normalized


def extract_semantic_checkpoints(
    steps: List[Dict[str, Any]], semantic_vars: List[str]
) -> List[Dict[str, Any]]:
    checkpoints: List[Dict[str, Any]] = []
    last_state: Optional[Dict[str, Any]] = None

    for step in steps:
        state = normalize_locals(step.get("locals", {}), semantic_vars)
        if not state:
            continue
        if state != last_state:
            checkpoints.append(
                {
                    "checkpoint": len(checkpoints),
                    "stepIndex": step.get("i", 0),
                    "line": step.get("line", 1),
                    "func": step.get("func", ""),
                    "state": state,
                }
            )
            last_state = state
    return checkpoints


def _prepare_kwargs(case_input: Dict[str, Any], slug: str) -> Dict[str, Any]:
    if slug == "bfs" and isinstance(case_input.get("adj"), dict):
        return {
            **case_input,
            "adj": {int(k): v for k, v in case_input["adj"].items()},
        }
    return dict(case_input)


def stage1_check_outputs(
    student_code: str,
    entrypoint: str,
    test_inputs: List[Dict[str, Any]],
    slug: str,
) -> Tuple[bool, Optional[Dict[str, Any]]]:
    for idx, case in enumerate(test_inputs):
        kwargs = _prepare_kwargs(case["input"], slug)
        expected = case["expected_output"]
        harness_code = (
            f"{student_code}\n\n"
            f"algolevel_actual = {entrypoint}(**{repr(kwargs)})\n"
        )
        trace = run_traced_code(harness_code, max_steps=2000)
        if trace.get("status") != "ok":
            return False, {
                "caseIndex": idx,
                "label": case.get("label", f"case_{idx}"),
                "kwargs": kwargs,
                "expected": expected,
                "actual": None,
                "trace": trace,
            }

        steps = trace.get("steps", [])
        actual = None
        for step in reversed(steps):
            if "algolevel_actual" in step.get("locals", {}):
                actual = step["locals"]["algolevel_actual"]
                break

        if actual != expected:
            return False, {
                "caseIndex": idx,
                "label": case.get("label", f"case_{idx}"),
                "kwargs": kwargs,
                "expected": expected,
                "actual": actual,
                "trace": trace,
            }

    return True, None


def evaluate_two_stage(
    student_code: str,
    ref_source: str,
    entrypoint: str,
    test_inputs: List[Dict[str, Any]],
    semantic_vars: List[str],
    slug: str,
) -> Dict[str, Any]:
    # Stage 1: Output Gate
    passed, failure = stage1_check_outputs(student_code, entrypoint, test_inputs, slug)
    if passed:
        return {
            "hasDivergence": False,
            "stage": 1,
            "passedAllTests": True,
            "checkpoint": None,
            "stepIndex": None,
            "line": None,
            "variable": None,
            "expected": None,
            "actual": None,
            "explanation": "All test outputs matched reference results.",
        }

    assert failure is not None
    stud_trace = failure["trace"]
    kwargs = failure["kwargs"]

    if stud_trace.get("status") == "syntax_error":
        err = stud_trace.get("error") or {}
        return {
            "hasDivergence": True,
            "stage": 2,
            "passedAllTests": False,
            "checkpoint": 0,
            "stepIndex": 0,
            "line": err.get("line", 1),
            "variable": "syntax",
            "expected": "Valid Python syntax",
            "actual": err.get("message", "SyntaxError"),
            "explanation": f"SyntaxError at line {err.get('line', 1)}: {err.get('message', '')}",
        }

    if stud_trace.get("status") == "step_limit":
        steps = stud_trace.get("steps", [])
        last_step = steps[-1] if steps else {}
        return {
            "hasDivergence": True,
            "stage": 2,
            "passedAllTests": False,
            "checkpoint": len(steps),
            "stepIndex": last_step.get("i", max(0, len(steps) - 1)),
            "line": last_step.get("line", 1),
            "variable": "iteration",
            "expected": "Loop termination within 2,000 steps",
            "actual": f"Reached {len(steps)} steps without finishing",
            "explanation": f"Step limit exceeded around line {last_step.get('line', 1)} on test '{failure['label']}'.",
        }

    if stud_trace.get("status") == "error":
        err = stud_trace.get("error") or {}
        steps = stud_trace.get("steps", [])
        return {
            "hasDivergence": True,
            "stage": 2,
            "passedAllTests": False,
            "checkpoint": len(steps),
            "stepIndex": max(0, len(steps) - 1),
            "line": err.get("line", 1),
            "variable": err.get("type", "Error"),
            "expected": "Clean execution",
            "actual": err.get("message", "Runtime error"),
            "explanation": f"{err.get('type', 'Error')} at line {err.get('line', 1)}: {err.get('message', '')}",
        }

    # Stage 2: Trace reference on the same failing input and align semantic checkpoints
    ref_harness = f"{ref_source}\n\nalgolevel_actual = {entrypoint}(**{repr(kwargs)})\n"
    ref_trace = run_traced_code(ref_harness, max_steps=2000)

    ref_cp = extract_semantic_checkpoints(ref_trace.get("steps", []), semantic_vars)
    stud_cp = extract_semantic_checkpoints(stud_trace.get("steps", []), semantic_vars)

    for idx in range(min(len(ref_cp), len(stud_cp))):
        r_state = ref_cp[idx]["state"]
        s_cp = stud_cp[idx]
        s_state = s_cp["state"]
        for var in semantic_vars:
            if var in r_state and var in s_state and r_state[var] != s_state[var]:
                return {
                    "hasDivergence": True,
                    "stage": 2,
                    "passedAllTests": False,
                    "checkpoint": idx,
                    "stepIndex": s_cp["stepIndex"],
                    "line": s_cp["line"],
                    "variable": var,
                    "expected": r_state[var],
                    "actual": s_state[var],
                    "explanation": (
                        f"On test '{failure['label']}', checkpoint #{idx} at line {s_cp['line']} "
                        f"diverged on '{var}': expected {r_state[var]}, got {s_state[var]}."
                    ),
                }

    last_cp = stud_cp[-1] if stud_cp else {"stepIndex": 0, "line": 1, "checkpoint": 0}
    return {
        "hasDivergence": True,
        "stage": 2,
        "passedAllTests": False,
        "checkpoint": last_cp["checkpoint"],
        "stepIndex": last_cp["stepIndex"],
        "line": last_cp["line"],
        "variable": "output",
        "expected": failure["expected"],
        "actual": failure["actual"],
        "explanation": (
            f"On test '{failure['label']}', returned {failure['actual']} "
            f"instead of expected {failure['expected']}."
        ),
    }
