#!/usr/bin/env python3
"""
build_targets.py
================
Builds a deduplicated target URL list for Nuclei from a VulnerableApp XML sitemap.

Usage
-----
    python3 benchmarks/Nuclei/scripts/build_targets.py \\
        --sitemap benchmarks/Nuclei/.scan/sitemap.xml \\
        --output  benchmarks/Nuclei/.scan/targets.txt
"""

import argparse
import sys
from pathlib import Path
from typing import Optional
from urllib.parse import urlsplit, urlunsplit
import xml.etree.ElementTree as ET

# Seed query parameters so Nuclei DAST fuzzing templates have parameter slots
# to mutate on endpoints discovered from /sitemap.xml (which lists bare paths).
DEFAULT_SEED_QUERY = (
    "id=1&name=1&query=1&url=http://example.com&returnTo=http://example.com&fileName=1"
)


def parse_sitemap(
    sitemap_xml: str,
    seed_query: Optional[str] = DEFAULT_SEED_QUERY,
    replace_host: Optional[str] = None,
) -> list[str]:
    """Extract HTTP(S) target URLs from an XML sitemap, deduplicating in order."""
    root = ET.fromstring(sitemap_xml)
    seen: set[str] = set()
    urls: list[str] = []

    for loc in root.findall(".//{*}url/{*}loc"):
        raw = (loc.text or "").strip()
        if not raw:
            continue
        parsed = urlsplit(raw)
        if parsed.scheme not in ("http", "https") or not parsed.netloc:
            raise ValueError(f"Sitemap entry must be an HTTP(S) URL: {raw}")

        netloc = replace_host.strip() if replace_host else parsed.netloc
        query = parsed.query
        if not query and seed_query:
            query = seed_query

        normalized = urlunsplit((parsed.scheme, netloc, parsed.path, query, ""))
        if normalized not in seen:
            seen.add(normalized)
            urls.append(normalized)

    if not urls:
        raise ValueError("Sitemap contains no target URLs")
    return urls


def main() -> None:
    parser = argparse.ArgumentParser(
        description="Build a Nuclei target URL list from a VulnerableApp sitemap.xml."
    )
    parser.add_argument(
        "--sitemap",
        "-s",
        required=True,
        type=Path,
        help="Path to downloaded sitemap.xml.",
    )
    parser.add_argument(
        "--output",
        "-o",
        required=True,
        type=Path,
        help="Path to write newline-delimited target URLs.",
    )
    parser.add_argument(
        "--seed-query",
        default=DEFAULT_SEED_QUERY,
        help="Query string to append when a sitemap URL has no query.",
    )
    parser.add_argument(
        "--no-seed-query",
        action="store_true",
        help="Do not append any seed query parameters to bare sitemap URLs.",
    )
    parser.add_argument(
        "--replace-host",
        default="",
        help="Optional host[:port] override (e.g. '127.0.0.1:9090').",
    )
    args = parser.parse_args()

    if not args.sitemap.exists():
        print(f"ERROR: sitemap file not found: {args.sitemap}", file=sys.stderr)
        sys.exit(1)

    seed = None if args.no_seed_query else (args.seed_query or None)
    try:
        urls = parse_sitemap(
            args.sitemap.read_text(encoding="utf-8"),
            seed_query=seed,
            replace_host=args.replace_host or None,
        )
    except (ValueError, ET.ParseError, OSError) as exc:
        print(f"ERROR: {exc}", file=sys.stderr)
        sys.exit(1)

    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text("\n".join(urls) + "\n", encoding="utf-8")
    print(f"Wrote {len(urls)} target URL(s) -> {args.output}")


if __name__ == "__main__":
    main()
