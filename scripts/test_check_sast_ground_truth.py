import csv
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest


SCRIPT = Path(__file__).with_name("check_sast_ground_truth.py")
CSV_PATH = "src/main/resources/scanner/sast/expectedIssues.csv"
SOURCE_PATH = "src/main/java/Example.java"
HEADER = ("CWE", "Vulnerability Type", "File", "Line", "Number of Sources")
SOURCE = "start();\nprepare();\nrecord();\nfinish();\n"


class CheckSastGroundTruthTest(unittest.TestCase):
    def setUp(self):
        temporary_directory = tempfile.TemporaryDirectory()
        self.addCleanup(temporary_directory.cleanup)
        self.repo = Path(temporary_directory.name)
        self.git("init", "--quiet", "--template=")
        self.git("config", "user.name", "Fixture")
        self.git("config", "user.email", "fixture@example.test")
        self.git("config", "commit.gpgsign", "false")
        self.write_source(SOURCE)
        self.write_csv(3)
        self.base = self.commit()

    def git(self, *args):
        return subprocess.run(
            ["git", *args], cwd=self.repo, check=True, capture_output=True, text=True
        ).stdout.strip()

    def write_source(self, content):
        path = self.repo / SOURCE_PATH
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")

    def write_csv(self, *lines, with_line_count=False, source_path=SOURCE_PATH, source_count=1):
        path = self.repo / CSV_PATH
        path.parent.mkdir(parents=True, exist_ok=True)
        extra_column = ("LineCount",) if with_line_count else ()
        extra_value = (1,) if with_line_count else ()
        with path.open("w", encoding="utf-8", newline="") as stream:
            writer = csv.writer(stream)
            writer.writerow((*HEADER, *extra_column))
            writer.writerows(
                ("CWE-123", "Example, with comma", source_path, line, source_count, *extra_value)
                for line in lines
            )

    def commit(self):
        self.git("add", "--all")
        self.git("commit", "--quiet", "--allow-empty", "-m", "Fixture revision")
        return self.git("rev-parse", "HEAD")

    def check(self, base=None, head=None):
        return subprocess.run(
            [sys.executable, str(SCRIPT), base or self.base, head or self.commit()],
            cwd=self.repo,
            capture_output=True,
            text=True,
        )

    def test_unaffected_row_passes_when_code_below_it_changes(self):
        self.write_source(SOURCE + "log();\n")
        result = self.check()
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertNotIn("warning", result.stdout)

    def test_local_diff_configuration_does_not_join_source_edits(self):
        self.git("config", "diff.interHunkContext", "3")
        self.write_source("begin();\nprepare();\nrecord();\nclose();\n")
        result = self.check()
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

    def test_csv_line_rejects_python_integer_separators(self):
        self.write_csv("0_3")
        result = self.check()
        self.assertEqual(result.returncode, 1, result.stderr)
        self.assertIn("invalid row", result.stderr)

    def test_corrected_location_rejects_invalid_source_count(self):
        self.write_source("log();\n" + SOURCE)
        for count in ("invalid", "0_1", "2147483648", "", "\u00a01\u00a0", "\U0001d7d9"):
            with self.subTest(count=count):
                self.write_csv(4, source_count=count)
                result = self.check()
                self.assertEqual(result.returncode, 1, result.stdout + result.stderr)
                self.assertIn("Number of Sources", result.stderr)

    def test_corrected_location_accepts_java_decimal_digits(self):
        self.write_source("log();\n" + SOURCE)
        self.write_csv(4, source_count="\t+\u0661 ")
        result = self.check()
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

    def test_insertion_with_stale_csv_reports_both_locations(self):
        self.write_source("log();\n" + SOURCE)
        result = self.check()
        self.assertEqual(result.returncode, 1, result.stderr)
        self.assertIn(f"{SOURCE_PATH}:3", result.stdout)
        self.assertIn("moved to line 4", result.stdout)

    def test_deletion_with_stale_csv_reports_both_locations(self):
        self.write_source("start();\nrecord();\nfinish();\n")
        result = self.check()
        self.assertEqual(result.returncode, 1, result.stderr)
        self.assertIn(f"{SOURCE_PATH}:3", result.stdout)
        self.assertIn("moved to line 2", result.stdout)

    def test_corrected_csv_accepts_insertions_and_deletions(self):
        for source, line in (
            ("log();\n" + SOURCE, 4),
            ("start();\nrecord();\nfinish();\n", 2),
        ):
            with self.subTest(line=line):
                self.git("reset", "--hard", self.base)
                self.write_source(source)
                self.write_csv(line, with_line_count=True)
                result = self.check()
                self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
                self.assertNotIn("warning", result.stdout)

    def test_edited_or_deleted_source_line_requires_manual_verification(self):
        for replacement in ("recordAgain();\n", ""):
            with self.subTest(replacement=replacement):
                self.git("reset", "--hard", self.base)
                self.write_source(SOURCE.replace("record();\n", replacement))
                result = self.check()
                self.assertEqual(result.returncode, 1, result.stderr)
                self.assertIn(f"{SOURCE_PATH}:3", result.stdout)
                self.assertIn("manual verification required", result.stdout)

    def test_repeated_line_at_edit_boundary_requires_manual_verification(self):
        self.write_source(SOURCE.replace("record();\n", "record();\nrecord();\n"))
        result = self.check()
        self.assertEqual(result.returncode, 1, result.stderr)
        self.assertIn("manual verification required", result.stdout)
        self.assertIn("ambiguous", result.stdout)

    def test_repeated_line_across_replaced_code_requires_manual_verification(self):
        self.write_source("start();\nprepare();\nrecord();\nother();\nrecord();\n")
        result = self.check()
        self.assertEqual(result.returncode, 1, result.stderr)
        self.assertIn(f"{SOURCE_PATH}:3", result.stdout)
        self.assertIn("ambiguous", result.stdout)

    def test_csv_matches_one_of_two_equally_short_diffs(self):
        self.write_source("start();\nprepare();\nrecord();\npublish();\nfinish();\n")
        base = self.commit()
        self.write_source("start();\nrecord();\npublish();\nprepare();\nrecord();\nfinish();\n")
        self.write_csv(2)
        result = self.check(base=base)
        self.assertEqual(result.returncode, 1, result.stderr)
        self.assertIn("ambiguous", result.stdout)

    def test_deleting_one_of_two_repeated_lines_has_no_reliable_match(self):
        self.write_source(SOURCE.replace("record();\n", "record();\nrecord();\n"))
        self.write_csv(4)
        base = self.commit()
        self.write_source(SOURCE)
        self.write_csv(3)
        result = self.check(base=base)
        self.assertEqual(result.returncode, 1, result.stderr)
        self.assertIn("manual verification required", result.stdout)
        self.assertRegex(result.stdout, "ambiguous match|no reliable match")

    def test_csv_only_correction_warns_without_failing(self):
        self.write_csv(2)
        result = self.check()
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("warning", result.stdout)
        self.assertIn(f"{SOURCE_PATH}:3", result.stdout)
        self.assertIn("line 2", result.stdout)

    def test_csv_row_removal_requires_manual_verification(self):
        self.write_csv()
        result = self.check()
        self.assertEqual(result.returncode, 1, result.stderr)
        self.assertIn("manual verification required", result.stdout)
        self.assertIn("CSV row removed", result.stdout)

    def test_matches_same_type_rows_by_mapped_location_regardless_of_csv_order(self):
        self.write_csv(2, 3)
        base = self.commit()
        self.write_source("log();\n" + SOURCE)
        self.write_csv(4, 3)
        result = self.check(base=base)
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

    def test_a_correct_row_cannot_also_cover_a_second_row(self):
        self.write_csv(2, 3)
        base = self.commit()
        self.write_source("log();\n" + SOURCE)
        self.write_csv(3)
        result = self.check(base=base)
        self.assertEqual(result.returncode, 1, result.stderr)
        self.assertNotIn(f"{SOURCE_PATH}:2", result.stdout)
        self.assertIn(f"{SOURCE_PATH}:3", result.stdout)

    def test_missing_source_requires_manual_verification(self):
        (self.repo / SOURCE_PATH).unlink()
        result = self.check()
        self.assertEqual(result.returncode, 1, result.stderr)
        self.assertIn(f"{SOURCE_PATH}:3", result.stdout)
        self.assertIn("manual verification required", result.stdout)

    def test_exact_rename_with_updated_csv_passes(self):
        renamed = "src/main/java/Renamed Example.java"
        self.git("mv", SOURCE_PATH, renamed)
        self.write_csv(3, source_path=renamed)
        head = self.commit()
        self.assertIn(f"R100\t{SOURCE_PATH}\t{renamed}", self.git(
            "diff", "--name-status", "--find-renames=100%", self.base, head
        ))
        result = self.check(head=head)
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertNotIn("warning", result.stdout)

    def test_exact_rename_with_wrong_csv_line_reports_expected_location(self):
        renamed = "src/main/java/Renamed.java"
        self.git("mv", SOURCE_PATH, renamed)
        self.write_csv(2, source_path=renamed)
        result = self.check()
        self.assertEqual(result.returncode, 1, result.stderr)
        self.assertIn(f"{renamed}:3", result.stdout)

    def test_ambiguous_exact_rename_requires_manual_verification(self):
        renamed = "src/main/java/Renamed.java"
        self.git("mv", SOURCE_PATH, renamed)
        (self.repo / "src/main/java/Copy.java").write_text(SOURCE, encoding="utf-8")
        self.write_csv(3, source_path=renamed)
        result = self.check()
        self.assertEqual(result.returncode, 1, result.stderr)
        self.assertIn("manual verification required", result.stdout)

    def test_base_branch_advance_does_not_count_as_pr_drift(self):
        self.write_source("log();\n" + SOURCE)
        updated_base = self.commit()
        self.git("checkout", "--quiet", "--detach", self.base)
        result = self.check(base=updated_base)
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)


if __name__ == "__main__":
    unittest.main()
