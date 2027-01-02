import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest

SCRIPTS = Path(__file__).resolve().parents[1] / "scripts"
sys.path.insert(0, str(SCRIPTS))

from convert_dalfox_to_benchmark import convert

FIXTURES = Path(__file__).resolve().parent / "fixtures"
BASE = "http://127.0.0.1:19090/VulnerableApp"


def report(name):
    """A real Dalfox 3.3.0 JSON report captured from a local scan."""
    return json.loads((FIXTURES / (name + ".json")).read_text())


class ConvertTest(unittest.TestCase):
    def test_verified_findings_become_findings_without_the_payload_query(self):
        self.assertEqual(
            convert(report("positive")),
            {
                "tool": "Dalfox",
                "scanType": "DAST",
                "findings": [
                    {"url": BASE + "/XSSInImgTagAttribute/LEVEL_1", "method": "GET", "cwe": "CWE-79"},
                    {"url": BASE + "/XSSWithHtmlTagInjection/LEVEL_1", "method": "GET", "cwe": "CWE-79"},
                ],
            },
        )

    def test_clean_report_has_no_findings(self):
        self.assertEqual(convert(report("negative"))["findings"], [])

    def test_method_and_cwe_are_left_to_the_benchmark(self):
        raw = report("positive")
        raw["findings"][1].update(method="POST", cwe="CWE-83")
        self.assertEqual(
            [(f["method"], f["cwe"]) for f in convert(raw)["findings"]],
            [("POST", "CWE-83"), ("GET", "CWE-79")],
        )

    def test_payloads_that_give_the_same_finding_are_written_once(self):
        raw = report("positive")
        first = raw["findings"][0]
        raw["findings"] += [
            dict(first, data=first["data"] + "%20other"),
            dict(first, method="POST"),
            dict(first, cwe="CWE-83"),
        ]
        url = BASE + "/XSSWithHtmlTagInjection/LEVEL_1"
        self.assertEqual(
            [(f["method"], f["cwe"]) for f in convert(raw)["findings"] if f["url"] == url],
            [("GET", "CWE-79"), ("GET", "CWE-83"), ("POST", "CWE-79")],
        )

    def test_findings_are_sorted_so_dalfox_order_does_not_change_the_output(self):
        raw = report("positive")
        raw["findings"].insert(0, dict(raw["findings"][1], method="POST"))
        expected = [
            (BASE + "/XSSInImgTagAttribute/LEVEL_1", "GET"),
            (BASE + "/XSSInImgTagAttribute/LEVEL_1", "POST"),
            (BASE + "/XSSWithHtmlTagInjection/LEVEL_1", "GET"),
        ]
        for reverse in [False, True]:
            findings = raw["findings"][::-1] if reverse else raw["findings"]
            with self.subTest(reverse=reverse):
                converted = convert(dict(raw, findings=findings))["findings"]
                self.assertEqual([(f["url"], f["method"]) for f in converted], expected)

    def test_fragment_is_dropped_from_the_finding_url(self):
        raw = report("positive")
        raw["findings"][0]["data"] = BASE + "/XSSWithHtmlTagInjection/LEVEL_1?any=x#part"
        self.assertEqual(
            [f["url"] for f in convert(raw)["findings"]],
            [BASE + "/XSSInImgTagAttribute/LEVEL_1", BASE + "/XSSWithHtmlTagInjection/LEVEL_1"],
        )

    def test_input_that_is_not_a_dalfox_report_fails(self):
        for raw in [None, [], {}, {"findings": None}, {"meta": report("negative")["meta"]}]:
            with self.subTest(raw=raw), self.assertRaises(ValueError):
                convert(raw)

    def test_finding_without_url_method_or_cwe_fails(self):
        for field in ["data", "method", "cwe"]:
            raw = report("positive")
            del raw["findings"][0][field]
            with self.subTest(field=field), self.assertRaises(ValueError):
                convert(raw)

    def test_cli_writes_findings_and_fails_without_output_on_error(self):
        with tempfile.TemporaryDirectory() as directory:
            source, output = Path(directory) / "report.json", Path(directory) / "findings.json"
            command = [sys.executable, str(SCRIPTS / "convert_dalfox_to_benchmark.py"),
                       "--input", str(source), "--output", str(output)]
            source.write_text(json.dumps(report("positive")))
            result = subprocess.run(command, capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stderr)
            self.assertEqual(json.loads(output.read_text()), convert(report("positive")))
            output.unlink()
            source.write_text("{}")
            result = subprocess.run(command, capture_output=True, text=True)
            self.assertNotEqual(result.returncode, 0)
            self.assertFalse(output.exists())


if __name__ == "__main__":
    unittest.main()
