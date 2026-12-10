#!/usr/bin/env python3
"""
convert_nuclei_to_benchmark.py
==============================
Converts a Nuclei JSONL (-jsonl) or JSON export (-json-export) report into the
JSON input format expected by VulnerableApp's POST /VulnerableApp/scanner/benchmark
endpoint.

Usage
-----
    python3 convert_nuclei_to_benchmark.py \\
        --input  benchmarks/Nuclei/.scan/nuclei-raw.jsonl \\
        --output benchmarks/Nuclei/findings/nuclei-findings.json

    # Then POST to VulnerableApp:
    curl -X POST http://localhost/VulnerableApp/scanner/benchmark \\
        -H "Content-Type: application/json" \\
        -d @benchmarks/Nuclei/findings/nuclei-findings.json

Input format (Nuclei JSONL)
---------------------------
Nuclei writes one JSON object per finding line (or a JSON array with -je):

    {
      "template-id": "open-redirect",
      "info": {
        "name": "Open Redirect Detection",
        "severity": "medium",
        "tags": ["redirect", "dast", "vuln"],
        "classification": {
          "cwe-id": ["CWE-601"]
        }
      },
      "type": "http",
      "host": "127.0.0.1",
      "matched-at": "http://127.0.0.1:9090/VulnerableApp/Http3xxStatusCodeBasedInjection/LEVEL_1?returnTo=https://oast.me",
      "request": "GET /VulnerableApp/Http3xxStatusCodeBasedInjection/LEVEL_1?returnTo=https://oast.me HTTP/1.1\\r\\n...",
      "fuzzing_method": "GET"
    }

Output format (VulnerableApp benchmark input)
----------------------------------------------
    {
      "tool": "Nuclei",
      "scanType": "DAST",
      "findings": [
        {
          "url": "http://127.0.0.1:9090/VulnerableApp/Http3xxStatusCodeBasedInjection/LEVEL_1",
          "cwe": "CWE-601",
          "method": "GET"
        }
      ]
    }

Notes
-----
- When info.classification.cwe-id lists multiple CWEs, one finding is emitted per
  CWE ID so every applicable ground-truth row can be scored.
- Many official Nuclei DAST templates (e.g. sqli-error-based, open-redirect,
  reflected-xss) omit info.classification.cwe-id and carry vulnerability-class
  tags instead. When cwe-id is absent, well-known vulnerability tags are mapped
  to their canonical CWE IDs.
- If neither cwe-id nor a known vulnerability tag is present, a prefixed
  non-enum type ("NUCLEI:<template-id>") is emitted so unclassified findings
  still appear in unmatchedItems rather than being silently skipped.
- Query strings, fragments, and trailing slashes are stripped from URLs, and
  duplicate (url, cwe, type, method) tuples are de-duplicated.
"""

import argparse
import json
import re
import sys
from pathlib import Path
from typing import Optional

VALID_HTTP_METHODS = {"GET", "POST", "PUT", "DELETE", "PATCH", "HEAD", "OPTIONS"}

# Fallback CWE mapping for Nuclei DAST templates that omit classification.cwe-id.
TAG_TO_CWE = {
    "sqli": "CWE-89",
    "xss": "CWE-79",
    "rxss": "CWE-79",
    "dom-xss": "CWE-79",
    "redirect": "CWE-601",
    "open-redirect": "CWE-601",
    "lfi": "CWE-22",
    "pathtraversal": "CWE-22",
    "path-traversal": "CWE-22",
    "ssrf": "CWE-918",
    "xxe": "CWE-611",
    "crlf": "CWE-113",
}


def _normalise_id(raw: Optional[str]) -> Optional[str]:
    """Return None for missing/zero IDs, otherwise the stripped string value."""
    if raw is None:
        return None
    stripped = str(raw).strip()
    return None if stripped in ("", "0") else stripped


def _cwe_tag(raw: Optional[str]) -> Optional[str]:
    """Normalise a CWE value to 'CWE-<digits>' when valid, else None."""
    val = _normalise_id(raw)
    if val is None:
        return None
    match = re.search(r"(\d+)", val)
    if not match:
        return None
    digits = str(int(match.group(1)))
    if digits == "0":
        return None
    return f"CWE-{digits}"


def _cwe_tags(raw: object) -> list[str]:
    """Extract all unique valid CWE-XXX values from classification.cwe-id."""
    if raw is None:
        return []
    values = raw if isinstance(raw, (list, tuple)) else [raw]
    tags: list[str] = []
    for item in values:
        tag = _cwe_tag(item)
        if tag and tag not in tags:
            tags.append(tag)
    return tags


def _cwe_tags_from_info_tags(raw_tags: object) -> list[str]:
    """Map Nuclei info.tags to canonical CWE IDs when classification.cwe-id is absent."""
    if not raw_tags:
        return []
    if isinstance(raw_tags, str):
        items = [t.strip().lower() for t in raw_tags.split(",")]
    elif isinstance(raw_tags, (list, tuple)):
        items = [str(t).strip().lower() for t in raw_tags]
    else:
        return []

    cwes: list[str] = []
    for tag in items:
        cwe = TAG_TO_CWE.get(tag)
        if cwe and cwe not in cwes:
            cwes.append(cwe)
    return cwes


def _clean_url(raw_url: str) -> str:
    """Strip leading slashes before http(s)://, query strings, fragments, matrix params, and trailing slashes."""
    if not raw_url:
        return ""
    cleaned = re.sub(r"^/+(?=https?://)", "", raw_url.strip())
    cleaned = re.sub(r";[^/?#]*", "", cleaned)
    cleaned = cleaned.split("?", 1)[0].split("#", 1)[0].strip()
    if len(cleaned) > 1 and cleaned.endswith("/"):
        cleaned = cleaned.rstrip("/")
    return cleaned


def _extract_method(result: dict) -> Optional[str]:
    """Extract uppercase HTTP method from fuzzing_method or raw HTTP request."""
    fuzz_method = str(result.get("fuzzing_method") or "").strip().upper()
    if fuzz_method in VALID_HTTP_METHODS:
        return fuzz_method

    raw_request = result.get("request")
    if isinstance(raw_request, str) and raw_request.strip():
        first_line = raw_request.lstrip().splitlines()[0]
        token = first_line.split(" ", 1)[0].strip().upper()
        if token in VALID_HTTP_METHODS:
            return token
    return None


def _load_results(raw_text: str) -> list[dict]:
    """Load Nuclei results from JSONL, a JSON array, or a single JSON object."""
    stripped = raw_text.strip()
    if not stripped:
        return []

    if stripped.startswith("["):
        parsed = json.loads(stripped)
        return [r for r in parsed if isinstance(r, dict)] if isinstance(parsed, list) else []

    try:
        parsed = json.loads(stripped)
        if isinstance(parsed, dict):
            return [parsed]
        if isinstance(parsed, list):
            return [r for r in parsed if isinstance(r, dict)]
    except json.JSONDecodeError:
        pass

    results: list[dict] = []
    for line in raw_text.splitlines():
        item = line.strip()
        if not item:
            continue
        obj = json.loads(item)
        if isinstance(obj, dict):
            results.append(obj)
    return results


def convert(nuclei_results: list[dict]) -> dict:
    """Convert parsed Nuclei result dicts into VulnerableApp DAST benchmark input."""
    seen: set[tuple] = set()
    findings: list[dict] = []

    for result in nuclei_results:
        if not isinstance(result, dict):
            continue

        raw_url = str(
            result.get("url") or result.get("matched-at") or result.get("host") or ""
        ).strip()
        url = _clean_url(raw_url)
        if not url:
            continue

        info = result.get("info") if isinstance(result.get("info"), dict) else {}
        classification = (
            info.get("classification") if isinstance(info.get("classification"), dict) else {}
        )
        cwes = _cwe_tags(classification.get("cwe-id"))
        if not cwes:
            cwes = _cwe_tags_from_info_tags(info.get("tags"))

        method = _extract_method(result)
        template_id = str(result.get("template-id") or info.get("name") or "").strip()

        if cwes:
            for cwe in cwes:
                key = (url, cwe, None, method)
                if key in seen:
                    continue
                seen.add(key)

                finding: dict = {"url": url, "cwe": cwe}
                if method:
                    finding["method"] = method
                findings.append(finding)
        elif template_id:
            fallback_type = f"NUCLEI:{template_id}"
            key = (url, None, fallback_type, method)
            if key in seen:
                continue
            seen.add(key)

            finding = {"url": url, "type": fallback_type}
            if method:
                finding["method"] = method
            findings.append(finding)

    return {
        "tool": "Nuclei",
        "scanType": "DAST",
        "findings": findings,
    }


def main() -> None:
    parser = argparse.ArgumentParser(
        description="Convert Nuclei JSONL/JSON output to VulnerableApp benchmark input format."
    )
    parser.add_argument(
        "--input",
        "-i",
        required=True,
        help="Path to Nuclei JSONL (-jsonl) or JSON (-json-export) report.",
    )
    parser.add_argument(
        "--output",
        "-o",
        default="benchmarks/Nuclei/findings/nuclei-findings.json",
        help=(
            "Path to write the benchmark input JSON "
            "(default: benchmarks/Nuclei/findings/nuclei-findings.json)."
        ),
    )
    args = parser.parse_args()

    input_path = Path(args.input)
    output_path = Path(args.output)

    if not input_path.exists():
        print(f"ERROR: input file not found: {input_path}", file=sys.stderr)
        sys.exit(1)

    results = _load_results(input_path.read_text(encoding="utf-8"))
    benchmark_input = convert(results)

    output_path.parent.mkdir(parents=True, exist_ok=True)
    with output_path.open("w", encoding="utf-8") as fh:
        json.dump(benchmark_input, fh, indent=2)

    total = len(benchmark_input["findings"])
    print(f"Converted {total} finding(s) -> {output_path}")


if __name__ == "__main__":
    main()
