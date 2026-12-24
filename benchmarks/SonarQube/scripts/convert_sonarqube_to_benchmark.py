#!/usr/bin/env python3
"""
convert_sonarqube_to_benchmark.py
=================================
Converts the SonarQube Web API responses saved by export_sonarqube_report.py
into the JSON input format expected by VulnerableApp's POST /scanner/benchmark
endpoint (SAST mode).

Usage
-----
    python3 benchmarks/SonarQube/scripts/convert_sonarqube_to_benchmark.py \\
        --input    benchmarks/SonarQube/.scan/api \\
        --output   benchmarks/SonarQube/findings/sonarqube-findings.json \\
        --hotspots benchmarks/SonarQube/.scan/sonarqube-hotspots.json

    # Then POST to VulnerableApp:
    curl -X POST http://localhost:9090/VulnerableApp/scanner/benchmark \\
        -H "Content-Type: application/json" \\
        -d @benchmarks/SonarQube/findings/sonarqube-findings.json

Input format (api/issues/search, one file per page)
---------------------------------------------------
    {
      "paging": { "pageIndex": 1, "pageSize": 500, "total": 38 },
      "issues": [{
        "rule": "java:S2077",
        "component": "vulnerableapp:src/main/java/.../AuthLoginService.java",
        "project": "vulnerableapp",
        "line": 56,
        "type": "VULNERABILITY"
      }]
    }

and rule-cwe.json holds, for each rule, the "cwe" facet of api/rules/search:

    { "java:S2077": { "facets": [{ "property": "cwe", "values": [{ "val": "89", "count": 1 }] }] } }

Output format (VulnerableApp benchmark input)
---------------------------------------------
    {
      "tool": "SonarQube Community Build",
      "scanType": "SAST",
      "findings": [
        { "filePath": "src/main/java/.../AuthLoginService.java", "line": 56, "cwe": "CWE-89" },
        ...
      ]
    }

Notes
-----
- filePath is the component key without its "<project key>:" prefix.
- line is the line SonarQube reports. It is never moved to an expected line.
- cwe only comes from the security standards of the rule. A rule that lists
  several CWEs gives one finding per CWE. No "type" is emitted, because
  SonarQube does not report a vulnerability category.
- An issue without a line, or whose rule has no CWE, is skipped with a warning,
  because the SAST matcher cannot score it.
- Security hotspots need a manual review, so they are written to their own file
  and are never part of the findings.
- Duplicate (filePath, line, cwe) tuples are de-duplicated.
- An error response or a missing page is refused, so a partial export never
  produces a misleading benchmark.
"""

import argparse
import json
import re
import sys
from pathlib import Path
from typing import Optional


def _warn(message: str) -> None:
    print(f"WARNING: {message}", file=sys.stderr)


def merge_pages(pages: list[dict], key: str) -> list[dict]:
    """Join the items of every page, or raise ValueError if some are missing."""
    if not pages:
        raise ValueError(f"no {key} response found")
    items: list[dict] = []
    for page in pages:
        if "errors" in page or key not in page or "paging" not in page:
            raise ValueError(f"not a valid {key} response: {page.get('errors', 'unexpected content')}")
        items.extend(page[key])
    total = pages[0]["paging"]["total"]
    if len(items) != total:
        raise ValueError(f"incomplete {key} export: {len(items)} of {total}")
    return items


def relative_path(component: str, project: str) -> Optional[str]:
    """'vulnerableapp:src/main/java/Foo.java' -> 'src/main/java/Foo.java'."""
    prefix = f"{project}:"
    return component[len(prefix):] or None if component.startswith(prefix) else None


def rule_cwes(response: Optional[dict]) -> list[str]:
    """
    Extract the CWE IDs of a rule from its "cwe" facet, in numeric order.
    SonarQube puts a rule without any CWE under the value "unknown".
    """
    numbers = {
        int(value["val"])
        for facet in (response or {}).get("facets", []) if facet["property"] == "cwe"
        for value in facet["values"] if value["count"] and value["val"].isdigit()
    }
    return [f"CWE-{number}" for number in sorted(numbers)]


def convert(issue_pages: list[dict], cwe_by_rule: dict[str, dict]) -> dict:
    """Convert the issue pages into a benchmark input dict."""
    seen: set[tuple] = set()
    findings: list[dict] = []

    for issue in merge_pages(issue_pages, "issues"):
        rule = issue["rule"]
        if issue["type"] != "VULNERABILITY":
            _warn(f"skipped {rule} at {issue['component']}: {issue['type']} is not a vulnerability")
            continue

        path = relative_path(issue["component"], issue["project"])
        line = issue.get("line")
        if not path or not line:
            _warn(f"skipped {rule} at {issue['component']}: no file or line, "
                  "so the SAST matcher cannot score it")
            continue

        cwes = rule_cwes(cwe_by_rule.get(rule))
        if not cwes:
            _warn(f"skipped {rule} at {path}:{line}: the rule has no CWE, "
                  "so the SAST matcher cannot score it")
            continue

        for cwe in cwes:
            key = (path, line, cwe)
            if key not in seen:
                seen.add(key)
                findings.append({"filePath": path, "line": line, "cwe": cwe})

    # The API order changes between runs, which would give a new diff every day
    findings.sort(key=lambda f: (f["filePath"], f["line"], int(f["cwe"][len("CWE-"):])))

    return {
        "tool": "SonarQube Community Build",
        "scanType": "SAST",
        "findings": findings,
    }


def convert_hotspots(hotspot_pages: list[dict]) -> list[dict]:
    """List the security hotspots for review. They are not benchmark findings."""
    return [
        {
            "rule": hotspot["ruleKey"],
            "filePath": relative_path(hotspot["component"], hotspot["project"]),
            "line": hotspot.get("line"),
            "status": hotspot["status"],
            "message": hotspot["message"],
        }
        for hotspot in merge_pages(hotspot_pages, "hotspots")
    ]


def _read_pages(directory: Path, name: str) -> list[dict]:
    # Only numbered pages: other files, such as issues-notes.json, are not part of the export
    pages = {}
    for path in directory.glob(f"{name}-*.json"):
        match = re.fullmatch(rf"{name}-(\d+)\.json", path.name)
        if match:
            pages[int(match.group(1))] = path
    return [json.loads(pages[number].read_text(encoding="utf-8")) for number in sorted(pages)]


def _write_json(path: Path, content) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(content, indent=2), encoding="utf-8")


def main() -> None:
    parser = argparse.ArgumentParser(
        description="Convert SonarQube Web API responses to VulnerableApp benchmark input format."
    )
    parser.add_argument(
        "--input", "-i",
        required=True,
        help="Directory written by export_sonarqube_report.py.",
    )
    parser.add_argument(
        "--output", "-o",
        default="benchmarks/SonarQube/findings/sonarqube-findings.json",
        help="Path to write the benchmark input JSON (default: %(default)s).",
    )
    parser.add_argument(
        "--hotspots",
        default="benchmarks/SonarQube/.scan/sonarqube-hotspots.json",
        help="Path to write the security hotspots, which are not scored (default: %(default)s).",
    )
    args = parser.parse_args()

    directory = Path(args.input)
    try:
        cwe_by_rule = json.loads((directory / "rule-cwe.json").read_text(encoding="utf-8"))
        benchmark_input = convert(_read_pages(directory, "issues"), cwe_by_rule)
        hotspots = convert_hotspots(_read_pages(directory, "hotspots"))
    except KeyError as error:
        print(f"ERROR: unexpected SonarQube response, {error} is missing", file=sys.stderr)
        sys.exit(1)
    except (OSError, ValueError) as error:
        print(f"ERROR: {error}", file=sys.stderr)
        sys.exit(1)

    _write_json(Path(args.output), benchmark_input)
    _write_json(Path(args.hotspots), hotspots)
    print(f"Converted {len(benchmark_input['findings'])} finding(s) -> {args.output}")
    print(f"Kept {len(hotspots)} hotspot(s) apart, not scored -> {args.hotspots}")


if __name__ == "__main__":
    main()
