"""
Pytest Suite for Divergence Debugger Spike
Verifies:
1. Detecting first wrong step in buggy student binary search
2. Outputting {stepIndex, line, expected, actual}
3. Awkward case: Student code that is correct but structured differently
4. Awkward case: Infinite loop in student code
5. Awkward case: Different step count / premature exit
6. Awkward case: Student runtime exception
"""

import pytest
import os
import sys

# Ensure tracer package importable
sys.path.insert(0, os.path.abspath(os.path.join(os.path.dirname(__file__), "..")))
try:
    from tracer.divergence import compare_traces, run_divergence_spike
except ImportError:
    from divergence import compare_traces, run_divergence_spike

REFERENCE_BINARY_SEARCH = """
def binary_search(arr, target):
    lo = 0
    hi = len(arr) - 1
    while lo <= hi:
        mid = (lo + hi) // 2
        if arr[mid] == target:
            return mid
        elif arr[mid] < target:
            lo = mid + 1
        else:
            hi = mid - 1
    return -1

ans = binary_search([1, 3, 5, 7, 9, 11, 13, 15], 7)
"""

BUGGY_STUDENT_OFF_BY_ONE_MID = """
def binary_search(arr, target):
    lo = 0
    hi = len(arr) - 1
    while lo <= hi:
        # Bug: off-by-one addition on mid
        mid = (lo + hi + 2) // 2
        if arr[mid] == target:
            return mid
        elif arr[mid] < target:
            lo = mid + 1
        else:
            hi = mid - 1
    return -1

ans = binary_search([1, 3, 5, 7, 9, 11, 13, 15], 7)
"""

CORRECT_STUDENT_DIFFERENT_STRUCTURE = """
def student_search(arr, target):
    lo = 0
    hi = len(arr) - 1
    while lo <= hi:
        mid = lo + (hi - lo) // 2
        val = arr[mid]
        if val < target:
            lo = mid + 1
        elif val > target:
            hi = mid - 1
        else:
            return mid
    return -1

ans = student_search([1, 3, 5, 7, 9, 11, 13, 15], 7)
"""

STUDENT_PREMATURE_EXIT = """
def binary_search(arr, target):
    lo = 0
    hi = len(arr) - 1
    while lo < hi:
        mid = (lo + hi) // 2
        if arr[mid] == target:
            return mid
        elif arr[mid] < target:
            lo = mid + 1
        else:
            hi = mid - 1
    return -1

ans = binary_search([1, 3, 5, 7, 9, 11, 13, 15], 15)
"""

REFERENCE_PREMATURE_EXIT = """
def binary_search(arr, target):
    lo = 0
    hi = len(arr) - 1
    while lo <= hi:
        mid = (lo + hi) // 2
        if arr[mid] == target:
            return mid
        elif arr[mid] < target:
            lo = mid + 1
        else:
            hi = mid - 1
    return -1

ans = binary_search([1, 3, 5, 7, 9, 11, 13, 15], 15)
"""

STUDENT_RUNTIME_CRASH = """
def binary_search(arr, target):
    lo = 0
    hi = len(arr) - 1
    mid = 100 // lo
    return mid

ans = binary_search([1, 3, 5, 7, 9, 11, 13, 15], 7)
"""

def test_detect_divergence_in_off_by_one_mid():
    result = run_divergence_spike(REFERENCE_BINARY_SEARCH, BUGGY_STUDENT_OFF_BY_ONE_MID)
    div = result["divergence"]

    assert div["hasDivergence"] is True
    assert div["variable"] == "mid"
    assert div["line"] == 8
    assert div["stepIndex"] is not None
    assert div["expected"] == 3
    assert div["actual"] == 4
    assert "key variable 'mid' diverged" in div["explanation"]

def test_detect_divergence_in_wrong_boundary():
    ref = """
def binary_search(arr, target):
    lo = 0
    hi = len(arr) - 1
    while lo <= hi:
        mid = (lo + hi) // 2
        if arr[mid] == target:
            return mid
        elif arr[mid] < target:
            lo = mid + 1
        else:
            hi = mid - 1
    return -1

ans = binary_search([1, 3, 5, 7, 9, 11, 13, 15], 13)
"""
    stud = """
def binary_search(arr, target):
    lo = 0
    hi = len(arr) - 1
    while lo <= hi:
        mid = (lo + hi) // 2
        if arr[mid] == target:
            return mid
        elif arr[mid] < target:
            lo = mid
        else:
            hi = mid - 1
    return -1

ans = binary_search([1, 3, 5, 7, 9, 11, 13, 15], 13)
"""
    result = run_divergence_spike(ref, stud)
    div = result["divergence"]

    assert div["hasDivergence"] is True
    assert div["variable"] == "lo"
    assert div["expected"] == 4
    assert div["actual"] == 3
    assert div["line"] in (5, 13)

def test_awkward_case_correct_code_different_structure():
    result = run_divergence_spike(REFERENCE_BINARY_SEARCH, CORRECT_STUDENT_DIFFERENT_STRUCTURE)
    div = result["divergence"]

    assert div["hasDivergence"] is False
    assert div["status"] == "equivalent"
    assert div["reliabilityScore"] == 1.0

def test_awkward_case_infinite_loop_in_student_code():
    ref = """
def search(arr, target):
    lo = 0
    hi = 1
    return lo
ans = search([1], 1)
"""
    stud = """
def search(arr, target):
    lo = 0
    while True:
        lo = 0
ans = search([1], 1)
"""
    result = run_divergence_spike(ref, stud)
    div = result["divergence"]

    assert div["hasDivergence"] is True
    assert div["status"] == "step_limit"
    assert "Infinite loop detected" in div["explanation"]

def test_awkward_case_premature_exit():
    result = run_divergence_spike(REFERENCE_PREMATURE_EXIT, STUDENT_PREMATURE_EXIT)
    div = result["divergence"]

    assert div["hasDivergence"] is True
    assert div["status"] in ("early_termination", "diverged")
    assert div["stepIndex"] is not None

def test_awkward_case_student_runtime_crash():
    result = run_divergence_spike(REFERENCE_BINARY_SEARCH, STUDENT_RUNTIME_CRASH)
    div = result["divergence"]

    assert div["hasDivergence"] is True
    assert div["status"] == "student_error"
    assert "ZeroDivisionError" in div["actual"]
    assert div["line"] in (5, 8)
