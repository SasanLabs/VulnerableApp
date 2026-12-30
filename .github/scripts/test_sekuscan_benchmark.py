import json
import tempfile
import unittest
from pathlib import Path

import sekuscan_benchmark as sb


class RedactionTests(unittest.TestCase):
    def test_redacts_api_key(self):
        text = "request used key SECRET-KEY-123 for auth"
        self.assertEqual(
            sb.redact_text(text, "SECRET-KEY-123"),
            "request used key [REDACTED] for auth",
        )

    def test_redacts_bearer_token_and_jwt(self):
        text = "header Bearer abc.def-ghi JWT eyJhbGci.eyJzdWI.signature here"
        result = sb.redact_text(text)
        self.assertNotIn("abc.def-ghi", result)
        self.assertNotIn("eyJhbGci", result)
        self.assertIn("Bearer [REDACTED]", result)
        self.assertEqual(
            sb.redact_text("Authorization: Bearer abc.def-ghi"),
            "Authorization: [REDACTED]",
        )

    def test_redacts_every_cookie_pair(self):
        text = "GET / HTTP/1.1\r\nCookie: theme=light; token_level1=opaque\r\n"
        result = sb.redact_text(text)
        self.assertNotIn("theme=light", result)
        self.assertNotIn("token_level1=opaque", result)
        self.assertIn("Cookie: [REDACTED]", result)

    def test_redacts_sensitive_query_parameters(self):
        text = (
            "http://127.0.0.1/VulnerableApp/ResetPassword/LEVEL_1"
            "?action=submit&token=reset-abc123&password=hunter2"
        )
        result = sb.redact_text(text)
        self.assertNotIn("reset-abc123", result)
        self.assertNotIn("hunter2", result)
        self.assertIn("action=submit", result)

    def test_redacts_json_pairs_in_truncated_output(self):
        text = (
            '{"token":"truncated-credential-value", "session": "sess-xyz", '
            '"api_key": "KEY123", "url": "http://127.0.0.1/VulnerableApp/",'
        )
        result = sb.redact_text(text, "KEY123")
        self.assertNotIn("truncated-credential-value", result)
        self.assertNotIn("sess-xyz", result)
        self.assertNotIn("KEY123", result)
        self.assertIn('"url": "http://127.0.0.1/VulnerableApp/"', result)

    def test_redacts_sensitive_json_keys(self):
        data = {"apiKey": "abc", "nested": [{"cookie": "a=1", "url": "http://x"}]}
        result = sb.redact_json(data, "abc")
        self.assertEqual(result["apiKey"], "[REDACTED]")
        self.assertEqual(result["nested"][0]["cookie"], "[REDACTED]")
        self.assertEqual(result["nested"][0]["url"], "http://x")

    def test_sanitize_reports(self):
        with tempfile.TemporaryDirectory() as tmp:
            report_dir = Path(tmp)
            (report_dir / "report.json").write_text(
                json.dumps({"api_key": "KEY123", "url": "http://localhost/KEY123"}),
                encoding="utf-8",
            )
            (report_dir / "agent.log").write_text(
                "Cookie: theme=light; token_level1=opaque\n", encoding="utf-8"
            )
            (report_dir / "broken.json").write_text(
                '{"broken": "GET /\nCookie: a=1; b=2\n', encoding="utf-8"
            )
            names = sb.sanitize_reports(report_dir, "KEY123")
            self.assertIn("report.json", names)
            self.assertIn("broken.json.txt", names)

            report = json.loads(
                (report_dir / "sanitized" / "report.json").read_text(encoding="utf-8")
            )
            self.assertEqual(report["api_key"], "[REDACTED]")
            self.assertNotIn("KEY123", report["url"])

            log = (report_dir / "sanitized" / "agent.log").read_text(encoding="utf-8")
            self.assertNotIn("theme=light", log)
            self.assertNotIn("token_level1=opaque", log)

            broken = (report_dir / "sanitized" / "broken.json.txt").read_text(
                encoding="utf-8"
            )
            self.assertNotIn("a=1", broken)
            self.assertNotIn("b=2", broken)


    def test_sanitize_file_in_place(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "findings.json"
            path.write_text(
                json.dumps(
                    {
                        "tool": "sekuscan",
                        "findings": [
                            {
                                "url": "http://127.0.0.1/VulnerableApp/IDORVulnerability/LEVEL_1"
                                "?token=secret-token",
                                "cwe": "CWE-639",
                                "evidence": "Cookie: theme=light; token_level1=opaque",
                            }
                        ],
                    }
                ),
                encoding="utf-8",
            )
            self.assertTrue(sb.sanitize_file(path, "API-KEY-123"))
            data = json.loads(path.read_text(encoding="utf-8"))
            self.assertEqual(data["tool"], "sekuscan")
            self.assertEqual(data["findings"][0]["cwe"], "CWE-639")
            self.assertNotIn("secret-token", data["findings"][0]["url"])
            self.assertNotIn("theme=light", data["findings"][0]["evidence"])
            self.assertNotIn("token_level1=opaque", data["findings"][0]["evidence"])
            self.assertFalse(sb.sanitize_file(Path(tmp) / "missing.json"))

            truncated = Path(tmp) / "truncated.json"
            truncated.write_text(
                '{"token":"truncated-credential-value", "url": "http://x",',
                encoding="utf-8",
            )
            self.assertTrue(sb.sanitize_file(truncated))
            cleaned = truncated.read_text(encoding="utf-8")
            self.assertNotIn("truncated-credential-value", cleaned)
            self.assertIn('"url": "http://x"', cleaned)


class FormatTests(unittest.TestCase):
    def test_validate_findings(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "findings.json"
            path.write_text(
                json.dumps({"tool": "sekuscan", "scanType": "DAST", "findings": []}),
                encoding="utf-8",
            )
            self.assertEqual(sb.validate_findings(path)["tool"], "sekuscan")
            path.write_text(json.dumps({"tool": "other"}), encoding="utf-8")
            with self.assertRaises(ValueError):
                sb.validate_findings(path)

    def test_summarize_results(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "results.json"
            path.write_text(
                json.dumps({"tool": "sekuscan", "coverage": 50.0, "detected": 1,
                            "totalExpected": 2, "missed": 1, "unmatched": 0}),
                encoding="utf-8",
            )
            self.assertEqual(sb.summarize_results(path)["coverage"], 50.0)


if __name__ == "__main__":
    unittest.main()
