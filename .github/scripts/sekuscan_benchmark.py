#!/usr/bin/env python3
"""Helpers for .github/workflows/sekuscan-benchmark.yml.

Uses only the Python standard library. Commands:
    validate-findings <file>   check the converted SekuScan findings format
    summarize-results <file>   print the benchmark endpoint's coverage summary
    sanitize <report-dir>      redact secrets and tokens from scan artifacts

The sanitize command reads SEKUSCAN_API_KEY from the environment and writes
redacted copies into <report-dir>/sanitized/ so raw reports are never uploaded.
"""
import argparse
import json
import os
import re
import sys
from pathlib import Path

SENSITIVE_KEYS = (
    "password",
    "token",
    "secret",
    "cookie",
    "authorization",
    "apikey",
    "api_key",
    "session",
    "credential",
)

BEARER_RE = re.compile(r"(?i)(bearer\s+)[A-Za-z0-9._~+/=-]+")
JWT_RE = re.compile(r"\beyJ[A-Za-z0-9_-]*\.eyJ[A-Za-z0-9_-]*\.[A-Za-z0-9_-]*\b")
# Redact the full header value through the line ending so every cookie pair in
# a Cookie header is removed, not just the first one before ';'.
HEADER_RE = re.compile(
    r"(?i)((?:set-cookie|cookie|authorization)(\s*[:=]\s*))[^\r\n\"']+"
)


def redact_text(text, secret=""):
    """Remove the API key, bearer tokens, JWTs and cookie/authorization headers."""
    if secret:
        text = text.replace(secret, "[REDACTED]")
    text = BEARER_RE.sub(r"\1[REDACTED]", text)
    text = JWT_RE.sub("[REDACTED]", text)
    text = HEADER_RE.sub(r"\1[REDACTED]", text)
    return text


def redact_json(value, secret=""):
    """Recursively redact sensitive keys and text values in a JSON structure."""
    if isinstance(value, dict):
        return {
            key: (
                "[REDACTED]"
                if any(s in key.lower() for s in SENSITIVE_KEYS)
                else redact_json(item, secret)
            )
            for key, item in value.items()
        }
    if isinstance(value, list):
        return [redact_json(item, secret) for item in value]
    if isinstance(value, str):
        return redact_text(value, secret)
    return value


def sanitize_reports(report_dir, secret=""):
    """Write redacted copies of every file in report_dir to report_dir/sanitized."""
    report_dir = Path(report_dir)
    out_dir = report_dir / "sanitized"
    out_dir.mkdir(parents=True, exist_ok=True)

    for source in sorted(report_dir.iterdir()):
        if not source.is_file():
            continue
        dest = out_dir / source.name
        content = source.read_text(encoding="utf-8", errors="replace")
        if source.suffix == ".json":
            try:
                data = json.loads(content)
            except json.JSONDecodeError:
                dest = out_dir / (source.name + ".txt")
                dest.write_text(redact_text(content, secret), encoding="utf-8")
                continue
            dest.write_text(
                json.dumps(redact_json(data, secret), indent=2), encoding="utf-8"
            )
        else:
            dest.write_text(redact_text(content, secret), encoding="utf-8")

    return ", ".join(p.name for p in sorted(out_dir.iterdir()))


def validate_findings(path):
    """Check that converted findings have the expected tool and findings list."""
    with open(path, encoding="utf-8") as handle:
        data = json.load(handle)
    if data.get("tool") != "sekuscan" or not isinstance(data.get("findings"), list):
        raise ValueError("Unexpected SekuScan findings format")
    return data


def summarize_results(path):
    """Return the coverage summary from the /scanner/benchmark response."""
    with open(path, encoding="utf-8") as handle:
        data = json.load(handle)
    return data


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)

    validate = commands.add_parser("validate-findings")
    validate.add_argument("path", type=Path)

    summary = commands.add_parser("summarize-results")
    summary.add_argument("path", type=Path)

    sanitize = commands.add_parser("sanitize")
    sanitize.add_argument("report_dir", type=Path)

    args = parser.parse_args(argv)
    if args.command == "validate-findings":
        data = validate_findings(args.path)
        print(
            "Tool:",
            data["tool"],
            "Scan type:",
            data.get("scanType"),
            "Total findings:",
            len(data["findings"]),
        )
    elif args.command == "summarize-results":
        data = summarize_results(args.path)
        print(f'  Tool: {data.get("tool")}  Coverage: {data.get("coverage", 0):.2f}%')
        print(
            f'  Detected: {data.get("detected")}/{data.get("totalExpected")}'
            f'  Missed: {data.get("missed")}  Unmatched: {data.get("unmatched")}'
        )
    elif args.command == "sanitize":
        names = sanitize_reports(args.report_dir, os.environ.get("SEKUSCAN_API_KEY", ""))
        print("Sanitised reports:", names)
    return 0


if __name__ == "__main__":
    sys.exit(main())
