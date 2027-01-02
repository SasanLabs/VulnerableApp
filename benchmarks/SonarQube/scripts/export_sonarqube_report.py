#!/usr/bin/env python3
"""
export_sonarqube_report.py
==========================
Saves the raw SonarQube Web API responses that convert_sonarqube_to_benchmark.py
reads. Run it once the analysis has been processed by the server.

Usage
-----
    export SONAR_TOKEN=<user token>
    python3 benchmarks/SonarQube/scripts/export_sonarqube_report.py \\
        --url     http://127.0.0.1:9000 \\
        --project vulnerableapp \\
        --output  benchmarks/SonarQube/.scan/api

Files written
-------------
    issues-N.json     api/issues/search, type VULNERABILITY, one file per page
    hotspots-N.json   api/hotspots/search, one file per page
    rules-N.json      api/rules/search, active rules of the project's profile
    rule-cwe.json     api/rules/search?facets=cwe, one response per rule
    profiles.json     api/qualityprofiles/search
    plugins.json      api/plugins/installed (analyzer versions)

Notes
-----
- The Web API does not return the securityStandards of a rule as a field. The
  "cwe" facet is computed from them, so asking for that facet on one rule at a
  time gives exactly the CWE IDs that the analyzer declares for the rule.
- A response that is not complete (an HTTP error, or fewer items than the
  total) stops the export, so a partial report is never converted.
"""

import argparse
import json
import os
import sys
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path
from typing import Callable

PAGE_SIZE = 500
SECURITY_TYPES = ("VULNERABILITY", "SECURITY_HOTSPOT")
PAGED_FILES = ("issues", "hotspots", "rules")


def api_client(url: str, token: str) -> Callable[[str, dict], dict]:
    """Return a get(path, params) function for the SonarQube server at url."""
    def get(path: str, params: dict) -> dict:
        request = urllib.request.Request(
            f"{url.rstrip('/')}/{path}?{urllib.parse.urlencode(params)}",
            headers={"Authorization": f"Bearer {token}"},
        )
        with urllib.request.urlopen(request, timeout=60) as response:
            return json.load(response)
    return get


def fetch_pages(get: Callable[[str, dict], dict], path: str, key: str, params: dict) -> list[dict]:
    """Return every page of a search, or raise ValueError if items are missing."""
    pages: list[dict] = []
    count = 0
    while True:
        page = get(path, {**params, "ps": PAGE_SIZE, "p": len(pages) + 1})
        pages.append(page)
        count += len(page[key])
        total = page["paging"]["total"]
        if count >= total:
            return pages
        if not page[key]:
            raise ValueError(f"{path} returned {count} of {total} {key}")


def export(get: Callable[[str, dict], dict], project: str, language: str) -> dict[str, dict]:
    """Return the raw responses to save, keyed by file name."""
    files = {"plugins.json": get("api/plugins/installed", {})}

    issues = fetch_pages(get, "api/issues/search", "issues",
                         {"components": project, "types": "VULNERABILITY"})
    hotspots = fetch_pages(get, "api/hotspots/search", "hotspots", {"project": project})

    files["profiles.json"] = get("api/qualityprofiles/search", {"project": project})
    profile = next((p["key"] for p in files["profiles.json"]["profiles"]
                    if p["language"] == language), None)
    if profile is None:
        raise ValueError(f"the project has no {language} quality profile")
    rules = fetch_pages(get, "api/rules/search", "rules",
                        {"qprofile": profile, "activation": "true", "f": "name,severity,sysTags"})

    for name, pages in (("issues", issues), ("hotspots", hotspots), ("rules", rules)):
        for number, page in enumerate(pages, start=1):
            files[f"{name}-{number}.json"] = page

    # Rules of other analyzers (e.g. secrets) can report issues in the same files
    rule_keys = {r["key"] for page in rules for r in page["rules"] if r["type"] in SECURITY_TYPES}
    rule_keys |= {i["rule"] for page in issues for i in page["issues"]}
    files["rule-cwe.json"] = {
        key: get("api/rules/search", {"rule_key": key, "facets": "cwe", "f": "name"})
        for key in sorted(rule_keys)
    }
    return files


def write_files(output: Path, files: dict[str, dict]) -> None:
    """Write the responses, without leaving pages of an earlier, longer export."""
    output.mkdir(parents=True, exist_ok=True)
    for name in PAGED_FILES:
        for old in output.glob(f"{name}-[0-9]*.json"):
            old.unlink()
    for name, content in files.items():
        (output / name).write_text(json.dumps(content, indent=2), encoding="utf-8")


def main() -> None:
    parser = argparse.ArgumentParser(
        description="Save the SonarQube Web API responses of an analysed project."
    )
    parser.add_argument("--url", default="http://127.0.0.1:9000", help="SonarQube server URL.")
    parser.add_argument("--project", default="vulnerableapp", help="SonarQube project key.")
    parser.add_argument("--language", default="java", help="Language whose active rules are saved.")
    parser.add_argument("--output", "-o", default="benchmarks/SonarQube/.scan/api",
                        help="Directory to write the responses to.")
    args = parser.parse_args()

    token = os.environ.get("SONAR_TOKEN")
    if not token:
        print("ERROR: SONAR_TOKEN is not set", file=sys.stderr)
        sys.exit(1)

    try:
        files = export(api_client(args.url, token), args.project, args.language)
    except urllib.error.HTTPError as error:
        body = error.read().decode("utf-8", "replace")
        print(f"ERROR: {error} for {error.url}: {body}", file=sys.stderr)
        sys.exit(1)
    except KeyError as error:
        print(f"ERROR: unexpected SonarQube response, {error} is missing", file=sys.stderr)
        sys.exit(1)
    except (OSError, ValueError) as error:
        print(f"ERROR: {error}", file=sys.stderr)
        sys.exit(1)

    output = Path(args.output)
    write_files(output, files)
    print(f"Saved {len(files)} file(s) -> {output}")


if __name__ == "__main__":
    main()
