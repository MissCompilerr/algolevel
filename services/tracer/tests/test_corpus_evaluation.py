import pathlib
import sys

TRACER_DIR = pathlib.Path(__file__).resolve().parents[1]
if str(TRACER_DIR) not in sys.path:
    sys.path.insert(0, str(TRACER_DIR))

from evaluate_corpus import evaluate_all_corpora


def test_two_stage_divergence_corpus_precision_and_recall():
    repo_root = pathlib.Path(__file__).resolve().parents[3]
    report = evaluate_all_corpora(repo_root)
    summary = report["summary"]
    per_algo = report["perAlgorithm"]

    assert per_algo["binary-search"]["correctCount"] >= 15
    assert per_algo["binary-search"]["buggyCount"] >= 10
    assert per_algo["merge-sort"]["correctCount"] >= 8
    assert per_algo["merge-sort"]["buggyCount"] >= 6
    assert per_algo["bfs"]["correctCount"] >= 8
    assert per_algo["bfs"]["buggyCount"] >= 6

    assert summary["fp"] == 0, f"Unexpected false positives: {report}"
    assert summary["fn"] == 0, f"Unexpected false negatives: {report}"
    assert summary["precision"] == 1.0
    assert summary["recall"] == 1.0
