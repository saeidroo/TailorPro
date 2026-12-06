#!/usr/bin/env python3
"""Failure Ledger v2: structure-only extraction from JUnit XML.

This tool is read-only with respect to production sources and tests. It never
parses geometry numbers from exception text. Numeric feasibility stays UNKNOWN
until a separate structured probe supplies verified measurements.
"""
from __future__ import annotations
import argparse
import csv
import glob
import hashlib
import re
import sys
import unicodedata
import xml.etree.ElementTree as ET
from collections import Counter
from pathlib import Path

UNKNOWN = "UNKNOWN"
NA = "NOT_APPLICABLE"
SLEEVE = "SLEEVE_CAP_FAMILY"
MIXED = "MIXED_BOUNDARY_OFFSET"
BEZIER = "BEZIER_CONTACT"
AMBIGUOUS = "SUBDIVISION_AMBIGUOUS"
MISSING_EDGE = "TOPOLOGY_MISSING_EDGE"
OTHER = "OTHER"
DIRECT = "DIRECT_ENGINE_TEST"
FIXTURE = "FIXTURE_DEPENDENT_CANDIDATE"
UNKNOWN_CLASS = "UNKNOWN_CLASSIFICATION"

FIELDS = [
    "run_id", "branch", "commit_under_test", "xml_file", "test_class",
    "test_method", "display_name", "exception_type", "exception_message_hash",
    "failure_bucket", "classification", "side", "target_cm", "lower_cm",
    "upper_current_cm", "upper_proposed_cm", "status_current", "status_proposed",
    "evidence_source", "stack_root_frame", "fixture_label", "fixture_source", "notes",
]
PATTERNS = {
    SLEEVE: ("patternsleevecapfitoutofrangeexception", "sleeve-cap curve family",
             "sleeve cap curve family", "armhole target"),
    MIXED: ("mixed boundary offset", "mixed-boundary offset", "patternmixedboundaryoffset"),
    BEZIER: ("adjacent bezier curves have additional contact", "additional contact/intersection",
             "bezier contact"),
    AMBIGUOUS: ("ambiguous instead of discrete", "subdivision contact classified as ambiguous"),
    MISSING_EDGE: ("references a missing edge", "missing edge",
                   "subdivision graph references a missing edge"),
}

def fold(value: str) -> str:
    return unicodedata.normalize("NFKD", value or "").encode("ascii", "ignore").decode().lower()

def digest(value: str) -> str:
    normalized = " ".join((value or "").split())[:1000]
    return hashlib.sha256(normalized.encode("utf-8")).hexdigest()[:16]

def attr(element, name):
    value = element.get(name)
    return value.strip() if value and value.strip() else UNKNOWN

def exception_name(type_attr, message, stack):
    if type_attr and type_attr.strip():
        return type_attr.strip()
    match = re.search(r"([A-Za-z_$][\w$]*(?:\.[A-Za-z_$][\w$]*)*(?:Exception|Error|Throwable))",
                      (message or "") + "\n" + (stack or ""))
    return match.group(1) if match else UNKNOWN

def root_frame(stack):
    lines = [line.strip() for line in (stack or "").splitlines() if line.strip()]
    for line in lines:
        if line.startswith("at ") and "ir.tailorpro" in line:
            return line.split("(", 1)[0]
    for line in lines:
        if line.startswith("at "):
            return line.split("(", 1)[0]
    return UNKNOWN

def bucket_for(exception_type, message, stack, test_class):
    # CI XML stores several diagnostic messages in Persian. Match by the
    # failing test family and literal diagnostic; never infer geometry values.
    combined = fold("\\n".join((exception_type, message, stack)))
    if test_class.endswith("PatternMixedBoundaryOffsetTest"):
        return MIXED
    if test_class.endswith("PatternSubdivisionGraphTest"):
        if "دو منحنی Bézier مجاور" in (message or ""):
            return BEZIER
        if "چرخه به یال ناموجود اشاره می‌کند" in (message or ""):
            return MISSING_EDGE
    if test_class.endswith("PatternCurveSamplerTest") and (
        "expected:<DISCRETE> but was:<AMBIGUOUS>" in (message or "")
    ):
        return AMBIGUOUS
    for bucket, phrases in PATTERNS.items():
        if any(phrase in combined for phrase in phrases):
            return bucket
    return OTHER

def sleeve_classification(test_class, stack, bucket):
    if bucket != SLEEVE:
        return NA
    if test_class.endswith("PatternDraftingEngineTest"):
        return DIRECT
    if any(token in fold(stack) for token in ("fitsleevecaphalf", "draftbasicblouse")):
        return FIXTURE
    return UNKNOWN_CLASS

def notes_for(bucket, classification):
    if bucket == SLEEVE:
        if classification == DIRECT:
            return "Direct engine-test candidate; XML-only evidence, no numeric feasibility inferred."
        if classification == FIXTURE:
            return "Fixture-dependent candidate, not proven collateral; rerun after root cause is fixed."
        return "Sleeve-cap candidate with unknown classification; numeric feasibility not inferred."
    return {
        MIXED: "Independent mixed-boundary offset bucket; audit separately.",
        BEZIER: "Independent Bezier contact/intersection bucket; audit separately.",
        AMBIGUOUS: "Subdivision contact classification bucket; audit separately.",
        MISSING_EDGE: "Topology/missing-edge bucket; audit graph construction separately.",
        OTHER: "Unclassified failure; requires independent triage.",
    }[bucket]

def parse_file(path, metadata):
    rows, totals = [], Counter()
    try:
        root = ET.parse(path).getroot()
    except ET.ParseError as exc:
        print(f"WARNING: cannot parse {path}: {exc}", file=sys.stderr)
        return rows, totals, 1
    suites = root.findall("testsuite") if root.tag == "testsuites" else [root]
    for suite in suites:
        for case in suite.findall("testcase"):
            totals["tests"] += 1
            if case.find("skipped") is not None:
                totals["skipped"] += 1
            failure, error = case.find("failure"), case.find("error")
            node = failure if failure is not None else error
            if node is None:
                continue
            totals["failures" if failure is not None else "errors"] += 1
            cls, method = attr(case, "classname"), attr(case, "name")
            message, stack = node.get("message") or "", (node.text or "").strip()
            ex_type = exception_name(node.get("type") or "", message, stack)
            bucket = bucket_for(ex_type, message, stack, cls)
            classification = sleeve_classification(cls, stack, bucket)
            rows.append({
                "run_id": metadata["run_id"], "branch": metadata["branch"],
                "commit_under_test": metadata["commit"], "xml_file": str(path),
                "test_class": cls, "test_method": method, "display_name": cls + "." + method,
                "exception_type": ex_type, "exception_message_hash": digest(message or stack),
                "failure_bucket": bucket, "classification": classification,
                "side": UNKNOWN, "target_cm": UNKNOWN, "lower_cm": UNKNOWN,
                "upper_current_cm": UNKNOWN, "upper_proposed_cm": UNKNOWN,
                "status_current": UNKNOWN, "status_proposed": UNKNOWN,
                "evidence_source": "JUNIT_XML_ONLY", "stack_root_frame": root_frame(stack),
                "fixture_label": UNKNOWN, "fixture_source": UNKNOWN,
                "notes": notes_for(bucket, classification),
            })
    return rows, totals, 0

def write_csv(path, rows):
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("w", newline="", encoding="utf-8") as stream:
        writer = csv.DictWriter(stream, fieldnames=FIELDS)
        writer.writeheader()
        writer.writerows(rows)

def markdown_table(counter, heading):
    lines = [f"| {heading} | Count |", "|---|---:|"]
    lines.extend(f"| {key} | {value} |" for key, value in
                 sorted(counter.items(), key=lambda item: (-item[1], item[0])))
    return "\n".join(lines) if counter else "| NONE | 0 |"

def main():
    parser = argparse.ArgumentParser(description="Generate a structure-only JUnit failure ledger.")
    parser.add_argument("patterns", nargs="+", help="JUnit XML glob patterns.")
    parser.add_argument("--run-id", default=UNKNOWN)
    parser.add_argument("--branch", default=UNKNOWN)
    parser.add_argument("--commit", dest="commit", default=UNKNOWN)
    parser.add_argument("--output-dir", default="build/pattern-failure-ledger-v2")
    args = parser.parse_args()
    files = sorted({Path(p).resolve() for pattern in args.patterns
                    for p in glob.glob(pattern, recursive=True) if Path(p).is_file()})
    if not files:
        print("ERROR: no JUnit XML files matched.", file=sys.stderr)
        return 2
    metadata = {"run_id": args.run_id, "branch": args.branch, "commit": args.commit}
    rows, totals, parse_errors = [], Counter(), 0
    for file in files:
        found, counts, errors = parse_file(file, metadata)
        rows.extend(found)
        totals.update(counts)
        parse_errors += errors
    out = Path(args.output_dir)
    sleeve = [r for r in rows if r["failure_bucket"] == SLEEVE]
    buckets = {
        "all_failures.csv": rows,
        "sleeve_cap_failures.csv": sleeve,
        "sleeve_cap_direct_engine_candidates.csv": [r for r in sleeve if r["classification"] == DIRECT],
        "sleeve_cap_fixture_dependent_candidates.csv": [r for r in sleeve if r["classification"] == FIXTURE],
        "mixed_boundary_offset_failures.csv": [r for r in rows if r["failure_bucket"] == MIXED],
        "bezier_contact_failures.csv": [r for r in rows if r["failure_bucket"] == BEZIER],
        "subdivision_ambiguous_failures.csv": [r for r in rows if r["failure_bucket"] == AMBIGUOUS],
        "topology_missing_edge_failures.csv": [r for r in rows if r["failure_bucket"] == MISSING_EDGE],
        "other_failures.csv": [r for r in rows if r["failure_bucket"] == OTHER],
    }
    for name, selected in buckets.items():
        write_csv(out / name, selected)
    bucket_counts = Counter(r["failure_bucket"] for r in rows)
    class_counts = Counter(r["test_class"] for r in rows)
    class_sleeve = Counter(r["classification"] for r in sleeve)
    summary = [
        "# Failure Ledger v2", "",
        f"- Run ID: {args.run_id}", f"- Branch: {args.branch}",
        f"- Commit under test: {args.commit}", f"- XML files processed: {len(files)}",
        f"- Parse errors: {parse_errors}", "", "## Totals", "",
        f"- Test cases: {totals['tests']}", f"- Failures: {totals['failures']}",
        f"- Errors: {totals['errors']}", f"- Skipped: {totals['skipped']}", "",
        "## Failure buckets", "", markdown_table(bucket_counts, "Bucket"), "",
        "## Test classes", "", markdown_table(class_counts, "Test class"), "",
        "## Sleeve-cap classifications", "", markdown_table(class_sleeve, "Classification"), "",
        "## Numeric feasibility policy", "",
        "- Extracted from JUnit XML only.",
        "- Geometry columns remain UNKNOWN; no numbers are parsed from messages.",
        "- No feasibility status is inferred from exception text.",
        "- Fixture-dependent candidates are not proven collateral until rerun.",
        "- Independent geometry subsystems remain separate from the sleeve-cap solver audit.", "",
        "## Generated files", "",
    ]
    summary.extend("- " + name for name in list(buckets) + ["summary.md"])
    out.mkdir(parents=True, exist_ok=True)
    (out / "summary.md").write_text("\n".join(summary) + "\n", encoding="utf-8")
    print(f"Failure Ledger v2 written to: {out.resolve()}")
    print(f"XML files: {len(files)}; failure/error rows: {len(rows)}; sleeve-cap: {len(sleeve)}; parse errors: {parse_errors}")
    return 1 if parse_errors else 0

if __name__ == "__main__":
    raise SystemExit(main())
