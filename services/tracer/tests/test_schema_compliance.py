import json
import os
import sys
from pathlib import Path
import pytest
from jsonschema import validate

sys.path.insert(0, os.path.abspath(os.path.join(os.path.dirname(__file__), "..")))
sys.path.insert(0, os.path.abspath(os.path.join(os.path.dirname(__file__), "../..")))
sys.path.insert(0, os.path.abspath(os.path.join(os.path.dirname(__file__), "../../..")))

try:
    from harness import run_traced_code
except ImportError:
    from tracer.harness import run_traced_code


@pytest.fixture
def trace_schema():
    schema_path = Path(__file__).resolve().parents[3] / "docs" / "schemas" / "trace.v1.json"
    with open(schema_path, "r", encoding="utf-8") as f:
        return json.load(f)


def test_schema_compliance_binary_search(trace_schema):
    code = """
def binary_search(arr, target):
    low, high = 0, len(arr) - 1
    while low <= high:
        mid = (low + high) // 2
        if arr[mid] == target:
            return mid
        elif arr[mid] < target:
            low = mid + 1
        else:
            high = mid - 1
    return -1

ans = binary_search([1, 3, 5, 7, 9], 7)
"""
    result = run_traced_code(code)
    validate(instance=result, schema=trace_schema)
    assert result["status"] == "ok"
    assert result["version"] == 1
    assert len(result["steps"]) > 0


def test_schema_compliance_merge_sort(trace_schema):
    code = """
def merge_sort(arr):
    if len(arr) <= 1:
        return arr
    mid = len(arr) // 2
    left = merge_sort(arr[:mid])
    right = merge_sort(arr[mid:])
    res = []
    i = j = 0
    while i < len(left) and j < len(right):
        if left[i] <= right[j]:
            res.append(left[i])
            i += 1
        else:
            res.append(right[j])
            j += 1
    res.extend(left[i:])
    res.extend(right[j:])
    return res

sorted_arr = merge_sort([5, 2, 4, 1])
"""
    result = run_traced_code(code)
    validate(instance=result, schema=trace_schema)
    assert result["status"] == "ok"
    assert result["version"] == 1
    assert len(result["steps"]) > 0
