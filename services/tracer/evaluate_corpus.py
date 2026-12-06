"""
Evaluates the Two-Stage Divergence Engine against services/tracer/corpus/*.json
and computes per-algorithm and overall precision/recall.
"""

from __future__ import annotations

import json
import pathlib
from typing import Any, Dict, List

try:
    from tracer.two_stage_divergence import evaluate_two_stage
except ImportError:
    from two_stage_divergence import evaluate_two_stage


def evaluate_all_corpora(repo_root: pathlib.Path) -> Dict[str, Any]:
    corpus_dir = repo_root / "services" / "tracer" / "corpus"
    content_dir = repo_root / "content" / "algorithms"

    total_tp = 0
    total_fp = 0
    total_tn = 0
    total_fn = 0
    per_algo: Dict[str, Dict[str, Any]] = {}

    for corpus_path in sorted(corpus_dir.glob("*.json")):
        corpus = json.loads(corpus_path.read_text(encoding="utf-8"))
        slug = corpus["slug"]
        entrypoint = corpus["entrypoint"]

        algo_json = json.loads((content_dir / f"{slug}.json").read_text(encoding="utf-8"))
        ref = algo_json["reference"]
        ref_source = ref["source"]
        test_inputs = ref["test_inputs"]
        semantic_vars = ref["semantic_state_vars"]

        tp = fp = tn = fn = 0
        failures: List[str] = []

        for case in corpus["correct"]:
            res = evaluate_two_stage(
                student_code=case["code"],
                ref_source=ref_source,
                entrypoint=entrypoint,
                test_inputs=test_inputs,
                semantic_vars=semantic_vars,
                slug=slug,
            )
            if res["hasDivergence"]:
                fp += 1
                failures.append(f"FP:{slug}/{case['name']} -> {res['explanation']}")
            else:
                tn += 1

        for case in corpus["buggy"]:
            res = evaluate_two_stage(
                student_code=case["code"],
                ref_source=ref_source,
                entrypoint=entrypoint,
                test_inputs=test_inputs,
                semantic_vars=semantic_vars,
                slug=slug,
            )
            if res["hasDivergence"]:
                tp += 1
            else:
                fn += 1
                failures.append(f"FN:{slug}/{case['name']}")

        total_tp += tp
        total_fp += fp
        total_tn += tn
        total_fn += fn

        precision = tp / (tp + fp) if (tp + fp) > 0 else 1.0
        recall = tp / (tp + fn) if (tp + fn) > 0 else 1.0
        per_algo[slug] = {
            "correctCount": len(corpus["correct"]),
            "buggyCount": len(corpus["buggy"]),
            "tp": tp,
            "fp": fp,
            "tn": tn,
            "fn": fn,
            "precision": round(precision, 4),
            "recall": round(recall, 4),
            "failures": failures,
        }

    overall_precision = total_tp / (total_tp + total_fp) if (total_tp + total_fp) > 0 else 1.0
    overall_recall = total_tp / (total_tp + total_fn) if (total_tp + total_fn) > 0 else 1.0

    return {
        "perAlgorithm": per_algo,
        "summary": {
            "totalCorrect": total_tn + total_fp,
            "totalBuggy": total_tp + total_fn,
            "tp": total_tp,
            "fp": total_fp,
            "tn": total_tn,
            "fn": total_fn,
            "precision": round(overall_precision, 4),
            "recall": round(overall_recall, 4),
        },
    }


if __name__ == "__main__":
    root = pathlib.Path(__file__).resolve().parents[2]
    report = evaluate_all_corpora(root)
    print(json.dumps(report, indent=2))
