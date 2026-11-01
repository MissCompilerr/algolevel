import os
import sys
import pytest
import time

sys.path.insert(0, os.path.abspath(os.path.join(os.path.dirname(__file__), "..")))
sys.path.insert(0, os.path.abspath(os.path.join(os.path.dirname(__file__), "../..")))
sys.path.insert(0, os.path.abspath(os.path.join(os.path.dirname(__file__), "../../..")))

try:
    from harness import run_traced_code
except ImportError:
    from tracer.harness import run_traced_code

def test_correct_binary_search():
    code = """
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

result = binary_search([1, 3, 5, 7, 9, 11, 13, 15], 7)
print("Found at:", result)
"""
    trace = run_traced_code(code)
    assert trace["version"] == 1
    assert trace["status"] == "ok"
    assert trace["error"] is None
    assert len(trace["steps"]) > 0

    # Verify locals are captured
    found_mid = any("mid" in s["locals"] for s in trace["steps"])
    assert found_mid is True

    # Verify stdout was captured
    combined_stdout = "".join(s["stdout"] for s in trace["steps"])
    assert "Found at: 3" in combined_stdout

def test_off_by_one_bug():
    code = """
def broken_search(arr, target):
    lo = 0
    hi = len(arr)  # off by one (can cause IndexError)
    return arr[hi]

try:
    broken_search([1, 2, 3], 2)
except Exception as e:
    print("Caught error")
"""
    trace = run_traced_code(code)
    assert trace["version"] == 1
    assert trace["status"] == "ok"
    assert "Caught error" in "".join(s["stdout"] for s in trace["steps"])

def test_infinite_loop_hits_step_limit():
    code = """
i = 0
while True:
    i += 1
"""
    trace = run_traced_code(code, max_steps=100)
    assert trace["status"] == "step_limit"
    assert trace["meta"]["truncated"] is True
    assert len(trace["steps"]) == 100

def test_recursion_depth_bomb():
    code = """
def blow_stack(n):
    return blow_stack(n + 1)

blow_stack(1)
"""
    trace = run_traced_code(code, max_steps=500)
    # Either step limit or RecursionError
    assert trace["status"] in ("error", "step_limit")
    if trace["status"] == "error":
        assert trace["error"]["type"] == "RecursionError"

def test_runtime_exception():
    code = """
x = 10
y = 0
z = x / y
"""
    trace = run_traced_code(code)
    assert trace["status"] == "error"
    assert trace["error"] is not None
    assert trace["error"]["type"] == "ZeroDivisionError"
    assert trace["error"]["line"] == 4

def test_big_output_and_collection():
    code = """
arr = [i for i in range(500)]
big_str = "A" * 5000
for i in range(10):
    print("Log statement", i)
"""
    trace = run_traced_code(code)
    assert trace["status"] == "ok"
    # Find step with arr
    last_step = trace["steps"][-1]
    # Serializer truncates large list
    if "arr" in last_step["locals"]:
        assert len(last_step["locals"]["arr"]) <= 51  # 50 items + truncation note
    if "big_str" in last_step["locals"]:
        assert "chars]" in last_step["locals"]["big_str"]

def test_circular_reference_handling():
    code = """
a = []
a.append(a)
"""
    trace = run_traced_code(code)
    assert trace["status"] == "ok"
    last_step = trace["steps"][-1]
    assert "<circular_ref>" in str(last_step["locals"]["a"])

def test_tracing_overhead_benchmark():
    code = """
total = 0
for i in range(1000):
    total += i
"""
    # Plain execution
    t0 = time.perf_counter()
    exec(code, {})
    plain_time = time.perf_counter() - t0

    # Traced execution
    t0 = time.perf_counter()
    trace = run_traced_code(code, max_steps=2500)
    traced_time = time.perf_counter() - t0

    assert trace["status"] == "ok"
    print(f"\nBenchmark: plain={plain_time*1000:.2f}ms, traced={traced_time*1000:.2f}ms")
    # Traced execution should still be reasonable (<1s for 1000 iterations)
    assert traced_time < 1.5

