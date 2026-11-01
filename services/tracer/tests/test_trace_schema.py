import os
import sys
import json
import pytest
import jsonschema

sys.path.insert(0, os.path.abspath(os.path.join(os.path.dirname(__file__), "..")))
sys.path.insert(0, os.path.abspath(os.path.join(os.path.dirname(__file__), "../..")))

from harness import run_traced_code

SCHEMA_PATH = os.path.abspath(os.path.join(os.path.dirname(__file__), "../../../docs/schemas/trace.v1.json"))

@pytest.fixture
def trace_schema():
    assert os.path.exists(SCHEMA_PATH), f"Schema file not found at {SCHEMA_PATH}"
    with open(SCHEMA_PATH, "r", encoding="utf-8") as f:
        return json.load(f)

def test_tracer_output_conforms_to_schema_v1_on_success(trace_schema):
    code = """
def binary_search(arr, target):
    lo, hi = 0, len(arr) - 1
    while lo <= hi:
        mid = (lo + hi) // 2
        if arr[mid] == target:
            return mid
        elif arr[mid] < target:
            lo = mid + 1
        else:
            hi = mid - 1
    return -1

idx = binary_search([10, 20, 30, 40, 50], 30)
print("Found:", idx)
"""
    trace = run_traced_code(code)
    # Validate against JSON schema - raises ValidationError on mismatch
    jsonschema.validate(instance=trace, schema=trace_schema)
    assert trace["status"] == "ok"
    assert trace["error"] is None
    assert len(trace["steps"]) > 0

def test_tracer_output_conforms_to_schema_v1_on_error(trace_schema):
    code = """
x = 10
y = 0
result = x / y
"""
    trace = run_traced_code(code)
    jsonschema.validate(instance=trace, schema=trace_schema)
    assert trace["status"] == "error"
    assert trace["error"] is not None

def test_tracer_output_conforms_to_schema_v1_on_step_limit(trace_schema):
    code = """
while True:
    pass
"""
    trace = run_traced_code(code, max_steps=50)
    jsonschema.validate(instance=trace, schema=trace_schema)
    assert trace["status"] == "step_limit"
    assert trace["meta"]["truncated"] is True
    assert len(trace["steps"]) == 50

