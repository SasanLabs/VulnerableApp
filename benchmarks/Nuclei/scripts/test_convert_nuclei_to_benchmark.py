"""
test_convert_nuclei_to_benchmark.py
===================================
Unit tests for the Nuclei -> benchmark conversion and target-building scripts.

Run:
    python3 -m pytest benchmarks/Nuclei/scripts/ -v
"""

import json
import os
from pathlib import Path
import sys
from urllib.parse import parse_qsl, urlsplit
import pytest

sys.path.insert(0, os.path.dirname(__file__))

from build_targets import parse_sitemap
from convert_nuclei_to_benchmark import (
    _clean_url,
    _cwe_tag,
    _cwe_tags,
    _extract_method,
    _load_results,
    convert,
)


def _record(
    template_id="sqli-error-based",
    matched_at="http://127.0.0.1:9090/VulnerableApp/ErrorBasedSQLInjectionVulnerability/LEVEL_1?id=1'",
    cwe_ids=None,
    tags=None,
    method="GET",
    request=None,
    fuzzing_method=None,
    url=None,
) -> dict:
    info: dict = {"name": "Sample Finding", "severity": "high"}
    if tags is not None:
        info["tags"] = tags
    if cwe_ids is not None:
        info["classification"] = {"cwe-id": cwe_ids}
    rec: dict = {
        "template-id": template_id,
        "info": info,
        "type": "http",
        "host": "127.0.0.1",
        "matched-at": matched_at,
    }
    if request is not None:
        rec["request"] = request
    elif method:
        rec["request"] = f"{method} /VulnerableApp/test HTTP/1.1\r\nHost: 127.0.0.1:9090\r\n\r\n"
    if fuzzing_method is not None:
        rec["fuzzing_method"] = fuzzing_method
    if url is not None:
        rec["url"] = url
    return rec


# ---------------------------------------------------------------------------
# _cwe_tag / _cwe_tags
# ---------------------------------------------------------------------------


def test_cwe_tag_normalises_lowercase_and_digits():
    assert _cwe_tag("cwe-693") == "CWE-693"
    assert _cwe_tag("89") == "CWE-89"
    assert _cwe_tag("CWE-089") == "CWE-89"


def test_cwe_tag_rejects_zero_and_empty():
    assert _cwe_tag("0") is None
    assert _cwe_tag("CWE-0") is None
    assert _cwe_tag("") is None
    assert _cwe_tag(None) is None


def test_cwe_tags_deduplicates_list():
    assert _cwe_tags(["cwe-89", "CWE-89", "79", "0"]) == ["CWE-89", "CWE-79"]


# ---------------------------------------------------------------------------
# _extract_method / _clean_url
# ---------------------------------------------------------------------------


def test_extract_method_prefers_fuzzing_method():
    rec = _record(fuzzing_method="post", request="GET /foo HTTP/1.1\r\n")
    assert _extract_method(rec) == "POST"


def test_extract_method_from_request_line():
    rec = _record(method="POST")
    assert _extract_method(rec) == "POST"


def test_extract_method_returns_none_when_missing_or_invalid():
    rec = _record(method="")
    assert _extract_method(rec) is None
    rec2 = _record(method="", request="FOOBAR /x HTTP/1.1")
    assert _extract_method(rec2) is None


def test_clean_url_strips_query_fragment_and_trailing_slash():
    assert (
        _clean_url("http://127.0.0.1:9090/VulnerableApp/PathTraversal/LEVEL_1/?id=1#frag")
        == "http://127.0.0.1:9090/VulnerableApp/PathTraversal/LEVEL_1"
    )
    assert (
        _clean_url("/http://VulnerableApp-facade/VulnerableApp/CommandInjection/LEVEL_1?ipaddress=127.0.0.1")
        == "http://VulnerableApp-facade/VulnerableApp/CommandInjection/LEVEL_1"
    )
    assert _clean_url("/SQLInjection/LEVEL_1/") == "/SQLInjection/LEVEL_1"


# ---------------------------------------------------------------------------
# _load_results
# ---------------------------------------------------------------------------


def test_load_results_supports_jsonl_array_object_and_empty():
    assert _load_results("") == []
    assert _load_results('{"template-id": "a"}\n\n{"template-id": "b"}\n') == [
        {"template-id": "a"},
        {"template-id": "b"},
    ]
    assert _load_results('[{"template-id": "a"}, {"template-id": "b"}]') == [
        {"template-id": "a"},
        {"template-id": "b"},
    ]
    assert _load_results('{"template-id": "single"}') == [{"template-id": "single"}]


# ---------------------------------------------------------------------------
# convert
# ---------------------------------------------------------------------------


def test_convert_envelope_and_cwe_fields():
    result = convert([_record(cwe_ids=["cwe-89"], method="GET")])
    assert result["tool"] == "Nuclei"
    assert result["scanType"] == "DAST"
    assert result["findings"] == [
        {
            "url": "http://127.0.0.1:9090/VulnerableApp/ErrorBasedSQLInjectionVulnerability/LEVEL_1",
            "cwe": "CWE-89",
            "method": "GET",
        }
    ]


def test_convert_emits_one_finding_per_cwe():
    result = convert([_record(cwe_ids=["CWE-89", "CWE-564"], method="POST")])
    assert len(result["findings"]) == 2
    assert {f["cwe"] for f in result["findings"]} == {"CWE-89", "CWE-564"}


def test_convert_uses_tag_cwe_fallback_when_classification_missing():
    result = convert(
        [
            _record(
                template_id="open-redirect",
                matched_at="http://127.0.0.1:9090/VulnerableApp/Http3xxStatusCodeBasedInjection/LEVEL_1?returnTo=https://oast.me",
                cwe_ids=None,
                tags=["redirect", "dast", "vuln"],
                fuzzing_method="GET",
            )
        ]
    )
    assert result["findings"] == [
        {
            "url": "http://127.0.0.1:9090/VulnerableApp/Http3xxStatusCodeBasedInjection/LEVEL_1",
            "cwe": "CWE-601",
            "method": "GET",
        }
    ]


def test_convert_emits_prefixed_type_for_unclassified_finding():
    result = convert(
        [
            _record(
                template_id="tech-detect",
                matched_at="http://127.0.0.1:9090/VulnerableApp/",
                cwe_ids=None,
                tags=["tech"],
                method="",
            )
        ]
    )
    assert result["findings"] == [
        {
            "url": "http://127.0.0.1:9090/VulnerableApp",
            "type": "NUCLEI:tech-detect",
        }
    ]


def test_convert_deduplicates_across_matchers_and_templates():
    r1 = _record(template_id="http-missing-security-headers", cwe_ids=["cwe-693"], method="GET")
    r2 = _record(template_id="http-missing-security-headers", cwe_ids=["CWE-693"], method="GET")
    result = convert([r1, r2])
    assert len(result["findings"]) == 1


def test_convert_sample_fixture():
    fixture = Path(__file__).resolve().parent.parent / "fixtures" / "sample-nuclei.jsonl"
    records = _load_results(fixture.read_text(encoding="utf-8"))
    result = convert(records)
    assert result["tool"] == "Nuclei"
    assert result["scanType"] == "DAST"
    assert len(result["findings"]) == 3
    cwes = {f["cwe"] for f in result["findings"]}
    assert cwes == {"CWE-693", "CWE-601", "CWE-89"}


# ---------------------------------------------------------------------------
# build_targets
# ---------------------------------------------------------------------------


def test_parse_sitemap_seeds_query_and_deduplicates():
    xml = """<?xml version="1.0" encoding="UTF-8"?>
    <urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">
      <url><loc>http://localhost:9090/VulnerableApp/ErrorBasedSQLInjectionVulnerability/LEVEL_1</loc></url>
      <url><loc>http://localhost:9090/VulnerableApp/ErrorBasedSQLInjectionVulnerability/LEVEL_1</loc></url>
      <url><loc>http://localhost:9090/VulnerableApp/Http3xxStatusCodeBasedInjection/LEVEL_1?returnTo=1</loc></url>
    </urlset>"""
    urls = parse_sitemap(xml, seed_query="id=1", replace_host="127.0.0.1:9090")
    assert urls == [
        "http://127.0.0.1:9090/VulnerableApp/ErrorBasedSQLInjectionVulnerability/LEVEL_1?id=1",
        "http://127.0.0.1:9090/VulnerableApp/Http3xxStatusCodeBasedInjection/LEVEL_1?returnTo=1",
    ]


def test_parse_sitemap_without_seed_query_preserves_bare_urls():
    xml = """<?xml version="1.0" encoding="UTF-8"?>
    <urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">
      <url><loc>http://localhost:9090/VulnerableApp/ErrorBasedSQLInjectionVulnerability/LEVEL_1</loc></url>
    </urlset>"""
    assert parse_sitemap(xml, seed_query=None, replace_host="127.0.0.1:9090") == [
        "http://127.0.0.1:9090/VulnerableApp/ErrorBasedSQLInjectionVulnerability/LEVEL_1"
    ]


def test_parse_sitemap_rejects_empty_or_invalid_scheme():
    empty_xml = '<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9"></urlset>'
    with pytest.raises(ValueError):
        parse_sitemap(empty_xml)

    bad_xml = '<urlset><url><loc>ftp://example.com/a</loc></url></urlset>'
    with pytest.raises(ValueError):
        parse_sitemap(bad_xml)


def test_parse_sitemap_default_seed_query_includes_required_params():
    xml = """<?xml version="1.0" encoding="UTF-8"?>
    <urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">
      <url><loc>http://localhost:9090/VulnerableApp/PathTraversal/LEVEL_1</loc></url>
    </urlset>"""
    urls = parse_sitemap(xml)
    assert len(urls) == 1
    params = dict(parse_qsl(urlsplit(urls[0]).query))
    assert set(params.keys()) == {"fileName"}
    assert params["fileName"]


@pytest.mark.parametrize(
    ("path", "expected_keys"),
    [
        ("/VulnerableApp/CommandInjection/LEVEL_1", {"ipaddress"}),
        ("/VulnerableApp/SSRFVulnerability/LEVEL_1", {"fileurl"}),
        ("/VulnerableApp/XSSInImgTagAttribute/LEVEL_1", {"src"}),
        ("/VulnerableApp/LDAPInjectionVulnerability/LEVEL_1", {"username"}),
        ("/VulnerableApp/LDAPInjectionVulnerability/LEVEL_3", {"username", "password"}),
        ("/VulnerableApp/AuthenticationVulnerability/LEVEL_1", {"username", "password"}),
        ("/VulnerableApp/CachePoisoning/LEVEL_1", {"banner", "browserCache"}),
        ("/VulnerableApp/CachePoisoning/LEVEL_4", {"browserCache"}),
        ("/VulnerableApp/CachePoisoning/LEVEL_5", {"banner"}),
        ("/VulnerableApp/CryptographicFailures/LEVEL_1", {"password"}),
        ("/VulnerableApp/ErrorBasedSQLInjectionVulnerability/LEVEL_1", {"id"}),
        ("/VulnerableApp/BlindSQLInjectionVulnerability/LEVEL_1", {"id"}),
        ("/VulnerableApp/UnionBasedSQLInjectionVulnerability/LEVEL_1", {"id"}),
        ("/VulnerableApp/Http3xxStatusCodeBasedInjection/LEVEL_1", {"returnTo"}),
        ("/VulnerableApp/IDORVulnerability/LEVEL_1", {"id"}),
        ("/VulnerableApp/JWTVulnerability/LEVEL_1", {"JWT"}),
        ("/VulnerableApp/JWTVulnerability/LEVEL_2", {"fetch"}),
        ("/VulnerableApp/OTPVulnerability/LEVEL_1", {"email"}),
        ("/VulnerableApp/PersistentXSSInHTMLTagVulnerability/LEVEL_1", {"comment"}),
        ("/VulnerableApp/SessionManagementVulnerability/LEVEL_6", {"action"}),
        ("/VulnerableApp/XSSWithHtmlTagInjection/LEVEL_1", {"query"}),
    ],
)
def test_parse_sitemap_seeds_endpoint_specific_params_only(path, expected_keys):
    xml = f"""<?xml version="1.0" encoding="UTF-8"?>
    <urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">
      <url><loc>http://localhost:9090{path}</loc></url>
    </urlset>"""
    urls = parse_sitemap(xml)
    assert len(urls) == 1
    params = dict(parse_qsl(urlsplit(urls[0]).query))
    assert set(params.keys()) == expected_keys
    assert all(params.values())


@pytest.mark.parametrize(
    "path",
    [
        "/VulnerableApp/ClickjackingVulnerability/LEVEL_1",
        "/VulnerableApp/IDORVulnerability/LEVEL_2",
        "/VulnerableApp/InsecureDeserialization/LEVEL_1",
        "/VulnerableApp/PasswordResetVulnerability/LEVEL_1",
        "/VulnerableApp/SessionManagementVulnerability/LEVEL_1",
        "/VulnerableApp/UnrestrictedFileUpload/LEVEL_1",
        "/VulnerableApp/XXEVulnerability/LEVEL_1",
    ],
)
def test_parse_sitemap_omits_query_params_for_non_query_endpoints(path):
    xml = f"""<?xml version="1.0" encoding="UTF-8"?>
    <urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">
      <url><loc>http://localhost:9090{path}</loc></url>
    </urlset>"""
    urls = parse_sitemap(xml)
    assert urls == [f"http://localhost:9090{path}"]


def test_parse_sitemap_falls_back_to_generic_seed_for_unmapped_endpoints():
    xml = """<?xml version="1.0" encoding="UTF-8"?>
    <urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">
      <url><loc>http://localhost/VulnerableApp-jsp/LEVEL_1</loc></url>
    </urlset>"""
    urls = parse_sitemap(xml)
    params = dict(parse_qsl(urlsplit(urls[0]).query))
    assert set(params.keys()) == {"id", "name", "query", "url", "returnTo"}


@pytest.mark.parametrize(
    "path",
    [
        "/VulnerableApp/PathTraversal/LEVEL_1",
        "/lab/PathTraversal/LEVEL_1",
        "/PathTraversal/LEVEL_1",
    ],
)
def test_parse_sitemap_resolves_controller_and_level_independent_of_context_prefix(path):
    xml = f"""<?xml version="1.0" encoding="UTF-8"?>
    <urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">
      <url><loc>http://localhost:9090{path}</loc></url>
    </urlset>"""
    urls = parse_sitemap(xml)
    assert len(urls) == 1
    params = dict(parse_qsl(urlsplit(urls[0]).query))
    assert set(params.keys()) == {"fileName"}
    assert params["fileName"]


def test_convert_prefers_url_over_matched_at_for_path_fuzzing():
    record = _record(
        template_id="lfi-path-fuzz",
        url="http://127.0.0.1:9090/VulnerableApp/PathTraversal/LEVEL_1?fileName=1",
        matched_at="http://127.0.0.1:9090/VulnerableApp/PathTraversal/LEVEL_1/../../../../etc/passwd",
        cwe_ids=["CWE-22"],
        method="GET",
    )
    result = convert([record])
    assert result["findings"] == [
        {
            "url": "http://127.0.0.1:9090/VulnerableApp/PathTraversal/LEVEL_1",
            "cwe": "CWE-22",
            "method": "GET",
        }
    ]


def test_convert_falls_back_to_matched_at_and_host_when_url_absent():
    with_matched_at = _record(
        template_id="open-redirect",
        matched_at="http://127.0.0.1:9090/VulnerableApp/Http3xxStatusCodeBasedInjection/LEVEL_1?returnTo=https://oast.me",
        cwe_ids=["CWE-601"],
        method="GET",
    )
    with_matched_at.pop("url", None)

    with_host_only = {
        "template-id": "http-missing-security-headers",
        "info": {"name": "Headers", "classification": {"cwe-id": ["CWE-693"]}},
        "host": "http://127.0.0.1:9090",
    }

    result = convert([with_matched_at, with_host_only])
    assert result["findings"] == [
        {
            "url": "http://127.0.0.1:9090/VulnerableApp/Http3xxStatusCodeBasedInjection/LEVEL_1",
            "cwe": "CWE-601",
            "method": "GET",
        },
        {
            "url": "http://127.0.0.1:9090",
            "cwe": "CWE-693",
        },
    ]
