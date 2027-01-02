import json
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "scripts"))

from convert_commix_to_benchmark import convert, convert_report, read_reports

BASE = "http://localhost/VulnerableApp/CommandInjection"


def report(level, status="completed", **fields):
    return {
        "target": "%s/%s?ipaddress=127.0.0.1" % (BASE, level),
        "http_method": "GET",
        "status": status,
        **fields,
    }


def injection(method="GET"):
    return {
        "parameter": "ipaddress",
        "http_method": method,
        "technique": "Results-based",
        "type": "Classic command injection",
        "payload": "127.0.0.1;printf \\\\40%s AEIATD$((67+3))$(printf AEIATD)AEIATD;",
    }


def finding(level, method="GET"):
    return {"url": BASE + "/" + level, "method": method, "type": "COMMAND_INJECTION"}


class ConvertReportTest(unittest.TestCase):
    def test_injection_point_becomes_finding_without_query(self):
        self.assertEqual(convert_report(report("LEVEL_1", findings=[injection()])), [finding("LEVEL_1")])

    def test_target_without_injection_has_no_finding(self):
        self.assertEqual(convert_report(report("LEVEL_7")), [])

    def test_every_injection_point_is_kept(self):
        self.assertEqual(
            convert_report(report("LEVEL_1", findings=[injection(), injection("POST")])),
            [finding("LEVEL_1"), finding("LEVEL_1", "POST")],
        )

    def test_unfinished_scan_fails(self):
        for status in ("failed", "terminated", "running", None):
            with self.subTest(status=status):
                with self.assertRaisesRegex(ValueError, "LEVEL_7"):
                    convert_report(report("LEVEL_7", status=status))


class ConvertTest(unittest.TestCase):
    def test_envelope(self):
        self.assertEqual(
            convert([report("LEVEL_1", findings=[injection()]), report("LEVEL_7")]),
            {"tool": "Commix", "scanType": "DAST", "findings": [finding("LEVEL_1")]},
        )

    def test_one_unfinished_scan_fails_the_conversion(self):
        with self.assertRaises(ValueError):
            convert([report("LEVEL_1", findings=[injection()]), report("LEVEL_2", status="failed")])

    def test_read_reports_from_directory_and_file(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "LEVEL_7.json"
            path.write_text(json.dumps(report("LEVEL_7")))
            self.assertEqual(read_reports(Path(tmp)), [report("LEVEL_7")])
            self.assertEqual(read_reports(path), [report("LEVEL_7")])

    def test_missing_or_empty_reports_fail(self):
        with tempfile.TemporaryDirectory() as tmp:
            with self.assertRaises(FileNotFoundError):
                read_reports(Path(tmp))
            (Path(tmp) / "LEVEL_1.json").touch()
            with self.assertRaises(ValueError):
                read_reports(Path(tmp))


if __name__ == "__main__":
    unittest.main()
