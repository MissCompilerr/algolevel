#!/usr/bin/env python3
"""
Validates every content/algorithms/*.json Python reference solution by:
1. Executing `reference.source` against all `reference.test_inputs` and asserting `expected_output`.
2. Tracing line execution via `sys.settrace` to verify at least one `semantic_state_vars`
   variable is observed during execution of the first test input.
"""

from __future__ import annotations

import json
import pathlib
import sys
from typing import Any


def resolve_entrypoint(namespace: dict[str, Any], slug: str):
    preferred = slug.replace("-", "_")
    if preferred in namespace and callable(namespace[preferred]):
        return namespace[preferred]
    for name, obj in namespace.items():
        if not name.startswith("_") and callable(obj) and getattr(obj, "__module__", None) != "collections":
            return obj
    raise RuntimeError(f"No callable entrypoint found in reference.source for {slug}")


def verify_algorithm(path: pathlib.Path) -> None:
    data = json.loads(path.read_text(encoding="utf-8"))
    slug = data["identity"]["slug"]
    ref = data["reference"]
    semantic_vars = set(ref["semantic_state_vars"])

    namespace: dict[str, Any] = {}
    exec(compile(ref["source"], str(path), "exec"), namespace)
    fn = resolve_entrypoint(namespace, slug)

    observed_vars: set[str] = set()

    for idx, case in enumerate(ref["test_inputs"]):
        kwargs = case["input"]
        expected = case["expected_output"]

        if slug == "bfs" and isinstance(kwargs.get("adj"), dict):
            kwargs = {
                **kwargs,
                "adj": {int(k): v for k, v in kwargs["adj"].items()},
            }

        def tracer(frame, event, arg):
            if event in ("line", "return") and frame.f_code.co_name == fn.__name__:
                observed_vars.update(frame.f_locals.keys() & semantic_vars)
            return tracer

        if idx == 0:
            sys.settrace(tracer)
        try:
            actual = fn(**kwargs)
        finally:
            if idx == 0:
                sys.settrace(None)

        if actual != expected:
            raise AssertionError(
                f"{path.name} [{case['label']}]: expected {expected!r}, got {actual!r}"
            )

    if not observed_vars:
        raise AssertionError(
            f"{path.name}: none of semantic_state_vars {sorted(semantic_vars)} were observed by sys.settrace"
        )

    print(
        f"OK {path.name}: {len(ref['test_inputs'])} test_inputs passed; traced vars={sorted(observed_vars)}"
    )


def main() -> int:
    repo_root = pathlib.Path(__file__).resolve().parent.parent
    algo_dir = repo_root / "content" / "algorithms"
    files = sorted(algo_dir.glob("*.json"))
    if not files:
        print("No algorithm JSON files found.", file=sys.stderr)
        return 1

    for file_path in files:
        verify_algorithm(file_path)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
