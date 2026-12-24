"""
test_convert_sonarqube_to_benchmark.py
======================================
Unit tests for the SonarQube export and conversion scripts.

Run:
    python3 -m pytest benchmarks/SonarQube/scripts/ -v
"""

import io
import json
import os
import sys
import urllib.error

import pytest

sys.path.insert(0, os.path.dirname(__file__))

import convert_sonarqube_to_benchmark as converter
import export_sonarqube_report as exporter
from convert_sonarqube_to_benchmark import convert, convert_hotspots, relative_path, rule_cwes
from export_sonarqube_report import export, fetch_pages, write_files

PATH = "src/main/java/org/sasanlabs/service/vulnerability/authentication/AuthLoginService.java"


def _facet(*values) -> dict:
    return {"facets": [{"property": "cwe", "values": [{"val": v, "count": 1} for v in values]}]}


RULES = {
    "java:S2077": _facet("943", "89"),
    "java:S5659": _facet("347"),
    "java:S9345": _facet("unknown"),
}


def _issue(rule="java:S5659", line=56, path=PATH, issue_type="VULNERABILITY") -> dict:
    issue = {"rule": rule, "component": f"vulnerableapp:{path}", "project": "vulnerableapp",
             "type": issue_type}
    if line is not None:
        issue["line"] = line
    return issue


def _hotspot() -> dict:
    return {"ruleKey": "java:S4790", "component": f"vulnerableapp:{PATH}", "project": "vulnerableapp",
            "line": 114, "status": "TO_REVIEW", "message": "Make sure this weak hash is safe here."}


def _page(key, items, total=None) -> dict:
    return {"paging": {"pageIndex": 1, "pageSize": 500,
                       "total": len(items) if total is None else total}, key: items}


# --- component path ---------------------------------------------------------

def test_relative_path_strips_the_project_key():
    assert relative_path(f"vulnerableapp:{PATH}", "vulnerableapp") == PATH


def test_relative_path_supports_a_project_key_with_a_colon():
    assert relative_path(f"org.sasanlabs:app:{PATH}", "org.sasanlabs:app") == PATH


def test_relative_path_is_none_for_the_project_itself_or_another_project():
    assert relative_path("vulnerableapp", "vulnerableapp") is None
    assert relative_path(f"other:{PATH}", "vulnerableapp") is None


# --- rule metadata ----------------------------------------------------------

def test_rule_cwes_are_sorted_and_prefixed():
    assert rule_cwes(RULES["java:S2077"]) == ["CWE-89", "CWE-943"]


def test_rule_cwes_are_empty_without_a_cwe():
    assert rule_cwes(RULES["java:S9345"]) == []
    assert rule_cwes(None) == []
    assert rule_cwes({"facets": [{"property": "cwe", "values": [{"val": "89", "count": 0}]}]}) == []


# --- conversion -------------------------------------------------------------

def test_convert_maps_an_issue_to_a_sast_finding():
    assert convert([_page("issues", [_issue()])], RULES) == {
        "tool": "SonarQube Community Build",
        "scanType": "SAST",
        "findings": [{"filePath": PATH, "line": 56, "cwe": "CWE-347"}],
    }


def test_convert_emits_one_finding_per_cwe():
    findings = convert([_page("issues", [_issue("java:S2077")])], RULES)["findings"]
    assert [f["cwe"] for f in findings] == ["CWE-89", "CWE-943"]


def test_convert_keeps_the_exact_reported_line():
    issue = _issue(line=57)
    issue["textRange"] = {"startLine": 55, "endLine": 57}
    assert convert([_page("issues", [issue])], RULES)["findings"][0]["line"] == 57


def test_convert_keeps_findings_on_different_lines():
    pages = [_page("issues", [_issue(line=56), _issue(line=57)])]
    assert [f["line"] for f in convert(pages, RULES)["findings"]] == [56, 57]


def test_convert_output_does_not_depend_on_the_api_order():
    issues = [_issue("java:S2077", line=9), _issue(line=100), _issue(line=20)]
    expected = convert([_page("issues", issues)], RULES)
    assert convert([_page("issues", issues[::-1])], RULES) == expected


def test_convert_deduplicates_identical_findings():
    assert len(convert([_page("issues", [_issue(), _issue()])], RULES)["findings"]) == 1


@pytest.mark.parametrize("issue, reason", [
    (_issue("java:S9345"), "the rule has no CWE"),
    (_issue("java:S0000"), "the rule has no CWE"),
    (_issue(line=None), "no file or line"),
    (_issue(issue_type="CODE_SMELL"), "CODE_SMELL is not a vulnerability"),
])
def test_convert_skips_issues_that_cannot_be_scored(issue, reason, capsys):
    assert convert([_page("issues", [issue])], RULES)["findings"] == []
    assert reason in capsys.readouterr().err


def test_convert_accepts_an_empty_result():
    assert convert([_page("issues", [])], RULES)["findings"] == []


# --- pagination and errors --------------------------------------------------

def test_convert_joins_every_page():
    pages = [_page("issues", [_issue(line=1)], total=2), _page("issues", [_issue(line=2)], total=2)]
    assert [f["line"] for f in convert(pages, RULES)["findings"]] == [1, 2]


@pytest.mark.parametrize("pages", [
    [],
    [{"errors": [{"msg": "Insufficient privileges"}]}],
    [_page("issues", [_issue()], total=2)],
])
def test_convert_refuses_an_error_or_incomplete_export(pages):
    with pytest.raises(ValueError):
        convert(pages, RULES)


def test_fetch_pages_requests_pages_until_the_total():
    requested = []

    def get(path, params):
        requested.append(params["p"])
        return _page("issues", [_issue(line=params["p"])], total=3)

    assert len(fetch_pages(get, "api/issues/search", "issues", {})) == 3
    assert requested == [1, 2, 3]


def test_fetch_pages_refuses_a_search_that_stops_early():
    def get(path, params):
        return _page("issues", [_issue()] if params["p"] == 1 else [], total=3)

    with pytest.raises(ValueError, match="1 of 3"):
        fetch_pages(get, "api/issues/search", "issues", {})


def test_export_saves_the_cwe_of_active_and_reported_security_rules():
    def get(path, params):
        if path == "api/issues/search":
            return _page("issues", [_issue("secrets:S6290")])
        if path == "api/hotspots/search":
            return _page("hotspots", [])
        if path == "api/qualityprofiles/search":
            return {"profiles": [{"key": "css-key", "language": "css"}, {"key": "java-key", "language": "java"}]}
        if path == "api/rules/search" and "rule_key" in params:
            return _facet("798")
        if path == "api/rules/search":
            assert params["qprofile"] == "java-key"
            return _page("rules", [{"key": "java:S2077", "type": "VULNERABILITY"},
                                   {"key": "java:S100", "type": "CODE_SMELL"}])
        return {}

    files = export(get, "vulnerableapp", "java")
    assert sorted(files["rule-cwe.json"]) == ["java:S2077", "secrets:S6290"]
    assert {"issues-1.json", "hotspots-1.json", "rules-1.json", "profiles.json", "plugins.json"} <= set(files)


def test_write_files_only_replaces_its_own_pages(tmp_path):
    for name in ("issues-1.json", "issues-2.json", "package.json", "issues-notes.json"):
        (tmp_path / name).write_text("{}", encoding="utf-8")
    write_files(tmp_path, {"issues-1.json": {"new": True}})
    assert sorted(p.name for p in tmp_path.iterdir()) == ["issues-1.json", "issues-notes.json", "package.json"]
    assert json.loads((tmp_path / "issues-1.json").read_text()) == {"new": True}


@pytest.mark.parametrize("failure, message", [
    (urllib.error.HTTPError("http://sonar/api", 403, "Forbidden", {},
                            io.BytesIO(b'{"errors":[{"msg":"Insufficient privileges"}]}')),
     "Insufficient privileges"),
    (KeyError("paging"), "'paging' is missing"),
])
def test_export_main_reports_the_reason_of_a_failure(monkeypatch, tmp_path, capsys, failure, message):
    def get(path, params):
        raise failure

    monkeypatch.setenv("SONAR_TOKEN", "unused")
    monkeypatch.setattr(exporter, "api_client", lambda url, token: get)
    monkeypatch.setattr(sys, "argv", ["export", "--output", str(tmp_path)])
    with pytest.raises(SystemExit) as exit_info:
        exporter.main()
    assert exit_info.value.code == 1
    assert message in capsys.readouterr().err


# --- hotspots ---------------------------------------------------------------

def _run_main(monkeypatch, tmp_path, issue_pages, hotspot_pages):
    api = tmp_path / "api"
    api.mkdir(exist_ok=True)
    for name, pages in (("issues", issue_pages), ("hotspots", hotspot_pages)):
        for number, page in enumerate(pages, start=1):
            (api / f"{name}-{number}.json").write_text(json.dumps(page), encoding="utf-8")
    (api / "rule-cwe.json").write_text(json.dumps(RULES), encoding="utf-8")
    findings, hotspots = tmp_path / "findings.json", tmp_path / "hotspots.json"
    monkeypatch.setattr(sys, "argv", ["convert", "--input", str(api), "--output", str(findings),
                                      "--hotspots", str(hotspots)])
    converter.main()
    return json.loads(findings.read_text()), json.loads(hotspots.read_text())


def test_convert_hotspots_lists_them_for_review():
    assert convert_hotspots([_page("hotspots", [_hotspot()])]) == [
        {"rule": "java:S4790", "filePath": PATH, "line": 114, "status": "TO_REVIEW",
         "message": "Make sure this weak hash is safe here."}
    ]


def test_main_writes_hotspots_apart_from_the_findings(monkeypatch, tmp_path):
    findings, hotspots = _run_main(monkeypatch, tmp_path, [_page("issues", [_issue()])],
                                   [_page("hotspots", [_hotspot()])])
    assert [f["line"] for f in findings["findings"]] == [56]
    assert [h["line"] for h in hotspots] == [114]


def test_main_fails_on_an_error_response(monkeypatch, tmp_path, capsys):
    with pytest.raises(SystemExit) as exit_info:
        _run_main(monkeypatch, tmp_path, [{"errors": [{"msg": "Insufficient privileges"}]}],
                  [_page("hotspots", [])])
    assert exit_info.value.code == 1
    assert "Insufficient privileges" in capsys.readouterr().err


def test_main_reports_a_missing_field(monkeypatch, tmp_path, capsys):
    issue = _issue()
    del issue["component"]
    with pytest.raises(SystemExit) as exit_info:
        _run_main(monkeypatch, tmp_path, [_page("issues", [issue])], [_page("hotspots", [])])
    assert exit_info.value.code == 1
    assert "'component' is missing" in capsys.readouterr().err


def test_main_ignores_files_that_are_not_numbered_pages(monkeypatch, tmp_path):
    # The exporter keeps other files in its output directory, such as issues-notes.json
    (tmp_path / "api").mkdir()
    (tmp_path / "api" / "issues-notes.json").write_text("{}", encoding="utf-8")
    (tmp_path / "api" / "hotspots-old.json").write_text("{}", encoding="utf-8")
    findings, hotspots = _run_main(monkeypatch, tmp_path, [_page("issues", [_issue()])],
                                   [_page("hotspots", [_hotspot()])])
    assert [f["line"] for f in findings["findings"]] == [56]
    assert [h["line"] for h in hotspots] == [114]
