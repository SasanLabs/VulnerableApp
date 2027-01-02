#!/usr/bin/env python3
"""
convert_commix_to_benchmark.py
==============================
Converts Commix's JSON reports (--report-json) into the JSON input format expected
by VulnerableApp's POST /VulnerableApp/scanner/benchmark endpoint.

Usage
-----
    python3 convert_commix_to_benchmark.py \
        --input  benchmarks/commix/artifacts/commix-reports \
        --output benchmarks/commix/findings/commix-findings.json

``--input`` is either a single report or a directory of ``*.json`` reports, one
per scanned target.

Input format (Commix --report-json, trimmed)
--------------------------------------------
    {
      "target": "http://localhost/VulnerableApp/CommandInjection/LEVEL_1?ipaddress=127.0.0.1",
      "status": "completed",
      "findings": [
        {
          "parameter": "ipaddress",
          "http_method": "GET",
          "technique": "Results-based",
          "type": "Classic command injection"
        }
      ]
    }

A target without an injection has no ``findings``. A scan that did not finish has
a ``status`` other than ``completed``.

Output format (VulnerableApp benchmark input)
----------------------------------------------
    {
      "tool": "Commix",
      "scanType": "DAST",
      "findings": [
        {
          "url": "http://localhost/VulnerableApp/CommandInjection/LEVEL_1",
          "method": "GET",
          "type": "COMMAND_INJECTION"
        }
      ]
    }

Notes
-----
- Every injection point Commix reports becomes a finding. Matching against the
  ground truth, including the method and de-duplication, is done by the
  benchmark endpoint.
- URLs are cleaned to remove query parameters and fragments.
- ``COMMAND_INJECTION`` is the canonical vulnerability type (CWE-77, WASC-31).
"""

import argparse
import json
import sys
from pathlib import Path
from urllib.parse import urlsplit, urlunsplit

VULNERABILITY_TYPE = "COMMAND_INJECTION"


def clean_url(url):
    parts = urlsplit(url)
    return urlunsplit((parts.scheme, parts.netloc, parts.path.rstrip("/") or "/", "", ""))


def convert_report(report):
    """Return the benchmark findings for one Commix JSON report."""
    if report.get("status") != "completed":
        raise ValueError(
            "Commix did not finish scanning %s (status: %s)" % (report.get("target"), report.get("status"))
        )
    url = clean_url(report["target"])
    return [
        {"url": url, "method": finding["http_method"], "type": VULNERABILITY_TYPE}
        for finding in report.get("findings", [])
    ]


def convert(reports):
    return {"tool": "Commix", "scanType": "DAST", "findings": [f for report in reports for f in convert_report(report)]}


def read_reports(path):
    files = [path] if path.is_file() else sorted(path.glob("*.json"))
    if not files:
        raise FileNotFoundError("No Commix JSON report found in " + str(path))
    return [json.loads(file.read_text(encoding="utf-8")) for file in files]


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--input", required=True, type=Path, help="JSON report or the directory holding the reports")
    parser.add_argument("--output", required=True, type=Path)
    args = parser.parse_args()
    try:
        result = convert(read_reports(args.input))
    except (OSError, ValueError) as error:
        sys.exit(str(error))
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(result, indent=2) + "\n")
    print("Converted %d finding(s)" % len(result["findings"]))


if __name__ == "__main__":
    main()
