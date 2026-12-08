#!/usr/bin/env python3
"""Verify the structure-only Pattern Failure Ledger v2 output."""
from __future__ import annotations
import argparse
import csv
import sys
from collections import Counter
from pathlib import Path

NUMERIC_COLUMNS = [
    "side", "target_cm", "lower_cm", "upper_current_cm",
    "upper_proposed_cm", "status_current", "status_proposed",
]
REQUIRED_COLUMNS = NUMERIC_COLUMNS + [
    "failure_bucket", "classification", "test_class", "test_method",
    "exception_type", "evidence_source",
]
CSV_BY_BUCKET = {
    "SLEEVE_CAP_FAMILY": "sleeve_cap_failures.csv",
    "MIXED_BOUNDARY_OFFSET": "mixed_boundary_offset_failures.csv",
    "BEZIER_CONTACT": "bezier_contact_failures.csv",
    "SUBDIVISION_AMBIGUOUS": "subdivision_ambiguous_failures.csv",
    "TOPOLOGY_MISSING_EDGE": "topology_missing_edge_failures.csv",
    "OTHER": "other_failures.csv",
}

def parse_pair(value: str) -> tuple[str, str]:
    if "=" not in value:
        raise argparse.ArgumentTypeError(f"Expected KEY=VALUE, got: {value}")
    return tuple(part.strip() for part in value.split("=", 1))

def read_csv(path: Path) -> list[dict[str, str]]:
    if not path.is_file():
        raise FileNotFoundError(f"Missing ledger file: {path}")
    with path.open(newline="", encoding="utf-8") as stream:
        reader = csv.DictReader(stream)
        missing = [c for c in REQUIRED_COLUMNS if c not in (reader.fieldnames or [])]
        if missing:
            raise ValueError(f"{path.name} missing columns: {missing}")
        return list(reader)

def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("ledger_dir")
    parser.add_argument("--expected-total", type=int, required=True)
    parser.add_argument("--expected-tests", type=int)
    parser.add_argument("--expected-errors", type=int)
    parser.add_argument("--expected-skipped", type=int)
    parser.add_argument("--expected-bucket", action="append", type=parse_pair, default=[])
    parser.add_argument("--expected-sleeve-class", action="append", type=parse_pair, default=[])
    args = parser.parse_args()
    root = Path(args.ledger_dir)
    errors: list[str] = []
    try:
        rows = read_csv(root / "all_failures.csv")
    except Exception as exc:
        print(f"FAIL: {exc}", file=sys.stderr)
        return 1

    if len(rows) != args.expected_total:
        errors.append(f"Failure/error rows: expected {args.expected_total}, got {len(rows)}")
    for line, row in enumerate(rows, start=2):
        for col in NUMERIC_COLUMNS:
            if row.get(col) != "UNKNOWN":
                errors.append(f"Numeric field leak at all_failures.csv:{line} {col}={row.get(col)!r}")
        if row.get("evidence_source") != "JUNIT_XML_ONLY":
            errors.append(f"Unexpected evidence_source at row {line}: {row.get('evidence_source')!r}")

    bucket_counts = Counter(r["failure_bucket"] for r in rows)
    for bucket, raw_count in args.expected_bucket:
        try:
            expected = int(raw_count)
        except ValueError:
            errors.append(f"Invalid bucket count: {bucket}={raw_count}")
            continue
        if bucket_counts.get(bucket, 0) != expected:
            errors.append(f"Bucket {bucket}: expected {expected}, got {bucket_counts.get(bucket, 0)}")

    sleeve = [r for r in rows if r["failure_bucket"] == "SLEEVE_CAP_FAMILY"]
    class_counts = Counter(r["classification"] for r in sleeve)
    for label, raw_count in args.expected_sleeve_class:
        try:
            expected = int(raw_count)
        except ValueError:
            errors.append(f"Invalid sleeve classification count: {label}={raw_count}")
            continue
        if class_counts.get(label, 0) != expected:
            errors.append(f"Sleeve class {label}: expected {expected}, got {class_counts.get(label, 0)}")

    for bucket, filename in CSV_BY_BUCKET.items():
        try:
            split_rows = read_csv(root / filename)
            actual = sum(1 for r in rows if r["failure_bucket"] == bucket)
            if len(split_rows) != actual:
                errors.append(f"{filename}: expected {actual} rows from all_failures.csv, got {len(split_rows)}")
            if any(r["failure_bucket"] != bucket for r in split_rows):
                errors.append(f"{filename} contains rows from another bucket")
        except Exception as exc:
            errors.append(str(exc))

    summary_path = root / "summary.md"
    if not summary_path.is_file():
        errors.append("Missing summary.md")
    else:
        summary = summary_path.read_text(encoding="utf-8")
        expected_summary = [
            (args.expected_tests, "- Test cases: "),
            (args.expected_total, "- Failures: "),
            (args.expected_errors, "- Errors: "),
            (args.expected_skipped, "- Skipped: "),
        ]
        for expected, prefix in expected_summary:
            if expected is not None and f"{prefix}{expected}" not in summary:
                errors.append(f"summary.md does not contain {prefix}{expected}")

    if errors:
        print("FAIL: Ledger v2 verification failed.")
        for item in errors:
            print(f"- {item}")
        return 1
    print("PASS: Ledger v2 structure verification succeeded.")
    print(f"- Failure/error rows: {len(rows)}")
    print(f"- Buckets: {dict(bucket_counts)}")
    print(f"- Sleeve classifications: {dict(class_counts)}")
    print("- Numeric feasibility fields: all UNKNOWN")
    print("- Evidence source: JUNIT_XML_ONLY for every row")
    print("- Split CSVs and summary.md: consistent")
    return 0

if __name__ == "__main__":
    raise SystemExit(main())
