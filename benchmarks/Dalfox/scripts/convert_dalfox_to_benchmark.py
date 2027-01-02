#!/usr/bin/env python3
"""
convert_dalfox_to_benchmark.py
==============================
Converts Dalfox's native JSON report (``dalfox scan --format json``) into the
JSON input format expected by VulnerableApp's POST
/VulnerableApp/scanner/benchmark endpoint.

Usage
-----
    python3 convert_dalfox_to_benchmark.py \
        --input  benchmarks/Dalfox/artifacts/dalfox-report.json \
        --output benchmarks/Dalfox/artifacts/dalfox-findings.json

Input format (Dalfox JSON report, shortened)
--------------------------------------------
Each finding's ``data`` is the proof-of-concept URL, with the payload in the
tested parameter:

    {
      "findings": [
        {
          "type": "V",
          "cwe": "CWE-79",
          "method": "GET",
          "param": "src",
          "data": "http://127.0.0.1/VulnerableApp/XSSInImgTagAttribute/LEVEL_1?src=x%20onmouseover%3Dalert%281%29"
        }
      ],
      "meta": {"dalfox_version": "3.3.0", "target_summary": [...]}
    }

Output format (VulnerableApp benchmark input)
----------------------------------------------
    {
      "tool": "Dalfox",
      "scanType": "DAST",
      "findings": [
        {
          "url": "http://127.0.0.1/VulnerableApp/XSSInImgTagAttribute/LEVEL_1",
          "method": "GET",
          "cwe": "CWE-79"
        }
      ]
    }

Notes
-----
- Every finding in the report becomes a benchmark finding with Dalfox's own
  method and CWE. The workflow runs Dalfox with ``--only-poc v`` so the report
  only holds verified XSS. Matching against the ground truth, including the
  method, is done by the benchmark endpoint.
- URLs are cleaned to remove query parameters and fragments.
- Findings are sorted by URL, method and CWE, and identical ones are written once.
  Dalfox reports every payload that worked, and neither their number nor their
  order is stable, so this way the committed findings and results only change
  when the detections do.
"""

import argparse
import json
import sys
from pathlib import Path
from urllib.parse import urlsplit, urlunsplit


def clean_url(url):
    parts = urlsplit(url)
    return urlunsplit((parts.scheme, parts.netloc, parts.path, "", ""))


def convert_finding(finding):
    try:
        return {"url": clean_url(finding["data"]), "method": finding["method"], "cwe": finding["cwe"]}
    except (KeyError, TypeError, AttributeError) as error:
        raise ValueError("Unexpected Dalfox finding: %r" % (finding,)) from error


def convert(report):
    findings = report.get("findings") if isinstance(report, dict) else None
    if not isinstance(findings, list):
        raise ValueError("Not a Dalfox JSON report, it has no findings list")
    converted = {(f["url"], f["method"], f["cwe"]): f for f in map(convert_finding, findings)}
    return {"tool": "Dalfox", "scanType": "DAST", "findings": [converted[key] for key in sorted(converted)]}


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--input", required=True, type=Path, help="Dalfox JSON report")
    parser.add_argument("--output", required=True, type=Path)
    args = parser.parse_args()
    try:
        result = convert(json.loads(args.input.read_text()))
    except (OSError, ValueError) as error:
        sys.exit(str(error))
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(result, indent=2) + "\n")
    print("Converted %d finding(s)" % len(result["findings"]))


if __name__ == "__main__":
    main()
