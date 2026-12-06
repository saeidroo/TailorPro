#!/usr/bin/env python3
"""Generate evidence-only CSV ledgers from Gradle/JUnit XML reports.

This script never changes production code or test outcomes. Geometry bounds are
only recorded when explicitly present in the XML message/trace; absent values
remain blank and feasibility remains UNKNOWN.
"""
from __future__ import annotations
import argparse
import csv
import glob
import os
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

FIELDS = [
    "failure_bucket", "test_class", "test_method", "fixture_label", "garment_id",
    "exception_type", "side", "target_length_cm", "straight_line_lower_bound_cm",
    "current_family_upper_bound_cm", "proposed_family_upper_bound_cm",
    "current_family_status", "proposed_family_status", "is_collateral_candidate",
    "originating_method", "source_location", "error_message", "stack_trace",
]
NUM = r"([-+]?(?:\\d+(?:\\.\\d*)?|\\.\\d+)(?:[eE][-+]?\\d+)?)"
FIXTURE_DEPENDENT_CLASSES = {
    "ir.tailorpro.app.BasicTopPatternDraftingTest",
    "ir.tailorpro.app.CustomerPatternDraftAdapterTest",
    "ir.tailorpro.app.PatternSubdivisionGraphTest",
}

def attr_number(text: str, names: list[str]) -> str:
    for name in names:
        match = re.search(rf"\\b{name}\\s*[=:]\\s*{NUM}", text, re.I)
        if match:
            return match.group(1)
    return ""

def classify(message: str, trace: str) -> str:
    value = (message + "\\n" + trace).lower()
    if "patternsleevecapfitoutofrangeexception" in value or "armhole length cannot be matched by the supported sleeve-cap curve family" in value:
        return "SLEEVE_CAP_FEASIBILITY"
    if "هیچ ترکیب اتصال offset" in value or "mixedboundary" in value or "mixed boundary" in value:
        return "COMPLEX_BOUNDARY_OFFSET"
    if "bezier" in value or "cubic-cubic" in value or "cubic cubic" in value:
        return "BEZIER_INTERSECTION_OR_SAMPLING"
    if "چرخه به یال ناموجود" in value or "subdivisiongraph" in value or "topology" in value:
        return "SUBDIVISION_OR_TOPOLOGY"
    return "OTHER"

def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("inputs", nargs="+", help="JUnit XML files or glob patterns")
    parser.add_argument("--out-dir", default="build/pattern-failure-ledger")
    args = parser.parse_args()

    files: list[str] = []
    for item in args.inputs:
        matches = glob.glob(item, recursive=True)
        if matches:
            files.extend(matches)
        elif os.path.isfile(item):
            files.append(item)
    files = sorted({name for name in files if name.lower().endswith(".xml")})
    if not files:
        parser.error("No JUnit XML files found")

    totals = {"tests": 0, "failures": 0, "errors": 0, "skipped": 0}
    rows: list[dict[str, str]] = []
    for filename in files:
        try:
            root = ET.parse(filename).getroot()
        except ET.ParseError as error:
            print(f"WARN: cannot parse {filename}: {error}", file=sys.stderr)
            continue
        for key in totals:
            totals[key] += int(root.attrib.get(key, 0))
        for case in root.iter("testcase"):
            node = case.find("failure")
            if node is None:
                node = case.find("error")
            if node is None:
                continue
            message = node.attrib.get("message", "")
            trace = node.text or ""
            combined = message + "\\n" + trace
            bucket = classify(message, trace)
            test_class = case.attrib.get("classname", "")
            collateral = "UNKNOWN"
            if bucket == "SLEEVE_CAP_FEASIBILITY":
                collateral = (
                    "CANDIDATE" if test_class in FIXTURE_DEPENDENT_CLASSES
                    else "DIRECT_ENGINE_TEST" if test_class == "ir.tailorpro.app.PatternDraftingEngineTest"
                    else "UNKNOWN"
                )
            rows.append({
                "failure_bucket": bucket,
                "test_class": test_class,
                "test_method": case.attrib.get("name", ""),
                "fixture_label": attr_number(combined, ["fixture", "fixtureLabel"]),
                "garment_id": next(iter(re.findall(r"\\b(w_(?:blouse|shirt|tunic))\\b", combined)), ""),
                "exception_type": message.split(":", 1)[0] if message else node.tag,
                "side": next(iter(re.findall(r"\\b(front|back|left|right)\\b", combined, re.I)), ""),
                "target_length_cm": attr_number(combined, ["targetLengthCm", "target_length_cm", "targetCm"]),
                "straight_line_lower_bound_cm": attr_number(combined, ["straightLineLowerBoundCm", "lowerBoundCm"]),
                "current_family_upper_bound_cm": attr_number(combined, ["currentFamilyUpperBoundCm", "currentUpperBoundCm"]),
                "proposed_family_upper_bound_cm": attr_number(combined, ["proposedFamilyUpperBoundCm", "proposedUpperBoundCm"]),
                "current_family_status": "UNKNOWN",
                "proposed_family_status": "UNKNOWN",
                "is_collateral_candidate": collateral,
                "originating_method": "fitSleeveCapHalf" if "PatternDraftingEngine.fitSleeveCapHalf" in trace else "",
                "source_location": next(iter(re.findall(r"(?:[\\w./-]+\\.kt:\\d+)", trace)), ""),
                "error_message": message.replace("\\n", " "),
                "stack_trace": trace.replace("\\r", ""),
            })

    output = Path(args.out_dir)
    output.mkdir(parents=True, exist_ok=True)

    def write_csv(name: str, selected: list[dict[str, str]]) -> None:
        with (output / name).open("w", newline="", encoding="utf-8-sig") as stream:
            writer = csv.DictWriter(stream, fieldnames=FIELDS)
            writer.writeheader()
            writer.writerows(selected)

    write_csv("all-failures.csv", rows)
    buckets = {
        "sleeve-cap.csv": "SLEEVE_CAP_FEASIBILITY",
        "complex-boundary-offset.csv": "COMPLEX_BOUNDARY_OFFSET",
        "bezier.csv": "BEZIER_INTERSECTION_OR_SAMPLING",
        "topology.csv": "SUBDIVISION_OR_TOPOLOGY",
        "other.csv": "OTHER",
    }
    for filename, bucket in buckets.items():
        write_csv(filename, [row for row in rows if row["failure_bucket"] == bucket])
    sleeve = [row for row in rows if row["failure_bucket"] == "SLEEVE_CAP_FEASIBILITY"]
    write_csv("sleeve-cap-fixture-dependent-candidates.csv", [row for row in sleeve if row["is_collateral_candidate"] == "CANDIDATE"])
    write_csv("sleeve-cap-direct-engine-tests.csv", [row for row in sleeve if row["is_collateral_candidate"] == "DIRECT_ENGINE_TEST"])

    print(f"JUnit XML files: {len(files)}")
    print("Totals: " + ", ".join(f"{key}={value}" for key, value in totals.items()))
    print(f"Failure ledger rows: {len(rows)}")
    for bucket in sorted({row["failure_bucket"] for row in rows}):
        print(f"{bucket}: {sum(row['failure_bucket'] == bucket for row in rows)}")
    print(f"Sleeve fixture-dependent candidates: {sum(row['is_collateral_candidate'] == 'CANDIDATE' for row in sleeve)}")
    print(f"Output directory: {output.resolve()}")

if __name__ == "__main__":
    main()
