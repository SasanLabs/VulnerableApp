import argparse
from bisect import bisect_left
from collections import Counter, defaultdict
import csv
from dataclasses import dataclass
import io
import re
import subprocess
import sys


CSV_PATH = "src/main/resources/scanner/sast/expectedIssues.csv"
HUNK_HEADER = re.compile(rb"^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@")
REGULAR_FILE_MODES = (b"100644", b"100755")
JAVA_TRIM_CHARS = "".join(chr(code_point) for code_point in range(0x21))


@dataclass(frozen=True)
class Edit:
    old_start: int
    old_end: int
    new_start: int
    new_end: int


def git(*args):
    return subprocess.run(
        ["git", "--literal-pathspecs", *args], check=True, capture_output=True
    ).stdout


def csv_integer(value, field):
    match = re.fullmatch(r"([+-]?)(\d+)", value)
    if match:
        sign, digits = match.groups()
        limit = 2_147_483_648 if sign == "-" else 2_147_483_647
        number = 0
        for digit in digits:
            if ord(digit) > 0xFFFF:
                break
            number = number * 10 + int(digit)
            if number > limit:
                break
        else:
            return -number if sign == "-" else number
    raise ValueError(f"{field} must be a 32-bit integer")


def read_rows(revision):
    content = git("show", f"{revision}:{CSV_PATH}").decode("utf-8-sig")
    reader = csv.DictReader(io.StringIO(content, newline=""), strict=True)
    required = ("File", "CWE", "Vulnerability Type", "Line", "Number of Sources")
    if any((reader.fieldnames or []).count(field) != 1 for field in required):
        raise ValueError(f"{revision}:{CSV_PATH} is missing a required header or has a duplicate")

    rows = defaultdict(Counter)
    for row in reader:
        path, cwe, kind, line, sources = (
            (row[field] or "").strip(JAVA_TRIM_CHARS) for field in required
        )
        try:
            line = csv_integer(line, "Line")
            csv_integer(sources, "Number of Sources")
            if not (path and cwe and kind):
                raise ValueError("File, CWE, and Vulnerability Type are required")
            if line < 1:
                raise ValueError("Line must be positive")
        except ValueError as error:
            location = f"{revision}:{CSV_PATH}:{reader.line_num}"
            raise ValueError(f"{location} has an invalid row. {error}.") from None
        rows[path, cwe, kind][line] += 1
    return rows


def source_blob(revision, path):
    entry = git("ls-tree", "-z", "--full-tree", revision, "--", path)
    if not entry:
        return None
    mode, _, oid = entry.split(b"\t", 1)[0].split()
    return oid.decode("ascii") if mode in REGULAR_FILE_MODES else None


def exact_renames(base, head):
    changes = git(
        "diff", "--raw", "-z", "--no-abbrev", "--no-renames", "--no-relative", "--diff-filter=AD",
        base, head, "--",
    )
    deleted = defaultdict(list)
    added = defaultdict(list)
    fields = iter(changes.split(b"\0")[:-1])
    for metadata in fields:
        path = next(fields).decode("utf-8", errors="surrogateescape")
        old_mode, new_mode, old_oid, new_oid, status = metadata[1:].split()
        if status == b"D" and old_mode in REGULAR_FILE_MODES:
            deleted[old_oid].append(path)
        elif status == b"A" and new_mode in REGULAR_FILE_MODES:
            added[new_oid].append(path)
    return {
        paths[0]: added[oid][0]
        for oid, paths in deleted.items()
        if len(paths) == 1 and len(added.get(oid, ())) == 1
    }


def source_edits(old_blob, new_blob):
    diff = git(
        "diff", "--unified=0", "--inter-hunk-context=0", "--text", "--no-color",
        "--no-ext-diff", "--no-textconv", "--diff-algorithm=minimal", "--no-indent-heuristic",
        old_blob, new_blob, "--",
    )
    edits = []
    for line in diff.split(b"\n"):
        match = HUNK_HEADER.match(line)
        if match:
            old_line, old_count, new_line, new_count = match.groups()
            old_count, new_count = int(old_count or 1), int(new_count or 1)
            old_start = int(old_line) - bool(old_count)
            new_start = int(new_line) - bool(new_count)
            edits.append(Edit(old_start, old_start + old_count, new_start, new_start + new_count))
    return edits


def unchanged_lines(old_size, new_size, edits):
    old_start = new_start = 0
    for edit in edits:
        yield from zip(range(old_start, edit.old_start), range(new_start, edit.new_start))
        old_start, new_start = edit.old_end, edit.new_end
    yield from zip(range(old_start, old_size), range(new_start, new_size))


def positions_by_line(source):
    positions = defaultdict(list)
    for index, line in enumerate(source):
        positions[line].append(index)
    return positions


def subsequence_end_positions(source, target_positions):
    # Each slot is the earliest end of a common subsequence of that length.
    ends = []
    for line in source:
        for position in reversed(target_positions.get(line, ())):
            index = bisect_left(ends, position)
            if index == len(ends):
                ends.append(position)
            else:
                ends[index] = position
    return ends


def has_alternative_match(old, index, mapped, positions, reverse_positions, size, matches):
    before = subsequence_end_positions(old[:index], positions)
    after = subsequence_end_positions(reversed(old[index + 1:]), reverse_positions)

    # Another location is possible if it retains as many lines as Git's minimal diff.
    for candidate in positions[old[index]]:
        retained = bisect_left(before, candidate) + 1 + bisect_left(after, size - candidate - 1)
        if candidate != mapped and retained == matches:
            return True

    # A shortest diff can also drop this occurrence and keep a different one.
    for prefix_length in range(len(before) + 1):
        split = before[prefix_length - 1] + 1 if prefix_length else 0
        if prefix_length + bisect_left(after, size - split) == matches:
            return True
    return False


def map_source_lines(base, head, old_path, new_path, lines):
    old_blob = source_blob(base, old_path)
    new_blob = source_blob(head, new_path)
    if old_blob is None or new_blob is None:
        reason = "source file is missing or no longer a regular file"
        return {line: (None, reason) for line in lines}

    old = io.BytesIO(git("cat-file", "blob", old_blob)).readlines()
    matched = {}
    if old_blob != new_blob:
        new = io.BytesIO(git("cat-file", "blob", new_blob)).readlines()
        unchanged = list(unchanged_lines(len(old), len(new), source_edits(old_blob, new_blob)))
        old_counts = Counter(old)
        positions = positions_by_line(new)
        reverse_positions = positions_by_line(reversed(new))
        for old_index, new_index in unchanged:
            if old_index + 1 not in lines:
                continue
            content = old[old_index]
            repeated = old_counts[content] > 1 or len(positions[content]) > 1
            if repeated and has_alternative_match(
                old, old_index, new_index, positions, reverse_positions, len(new), len(unchanged)
            ):
                matched[old_index + 1] = (None, "source line has an ambiguous match in the diff")
            else:
                matched[old_index + 1] = (new_index + 1, "")

    mapped = {}
    for line in lines:
        if line > len(old):
            mapped[line] = (None, "base CSV line is outside the source file")
        elif old_blob == new_blob:
            mapped[line] = (line, "")
        elif line in matched:
            mapped[line] = matched[line]
        elif old[line - 1] in positions:
            mapped[line] = (None, "source line has no reliable match in the diff")
        else:
            mapped[line] = (None, "source line was edited or deleted")
    return mapped


def check(base, head):
    base_rows, head_rows = read_rows(base), read_rows(head)
    renames = exact_renames(base, head)
    source_lines = defaultdict(set)
    for (path, _, _), lines in base_rows.items():
        source_lines[path].update(lines)
    mapped = {
        path: map_source_lines(base, head, path, renames.get(path, path), lines)
        for path, lines in source_lines.items()
    }

    failed = False
    for (path, cwe, kind), old_lines in base_rows.items():
        display_path = path if path.isprintable() else repr(path)
        head_path = renames.get(path, path)
        remaining = head_rows[head_path, cwe, kind]
        unmatched = []
        # Reserve confirmed locations before looking at CSV-only corrections.
        for old_line in old_lines.elements():
            new_line, reason = mapped[path][old_line]
            if new_line is not None and remaining[new_line]:
                remaining[new_line] -= 1
            else:
                unmatched.append((old_line, new_line, reason))

        csv_correction = path == head_path and len(unmatched) == remaining.total() and all(
            old_line == new_line for old_line, new_line, _ in unmatched
        )
        csv_locations = ", ".join(f"line {line}" for line in sorted(+remaining))
        for old_line, new_line, reason in unmatched:
            location = f"{display_path}:{old_line}"
            if csv_correction:
                print(f"warning: {location} CSV location changed. Review {csv_locations} "
                      "in the CSV diff.")
                continue
            failed = True
            if reason:
                print(f"error: {location} manual verification required. {reason}.")
            elif path != head_path:
                destination = head_path if head_path.isprintable() else repr(head_path)
                print(f"error: {location} source file renamed to {destination}:{new_line}. "
                      "Update the CSV location or verify whether the row should be removed.")
            elif new_line == old_line:
                print(f"error: {location} manual verification required. "
                      "CSV row removed or ambiguous.")
            else:
                print(f"error: {location} source moved to line {new_line}. "
                      "Update the CSV location or verify whether the row should be removed.")
    return int(failed)


def main():
    parser = argparse.ArgumentParser(description="Check SAST ground-truth locations in a PR.")
    parser.add_argument("base")
    parser.add_argument("head")
    args = parser.parse_args()
    try:
        base = git("rev-parse", "--verify", "--end-of-options", f"{args.base}^{{commit}}").strip()
        head = git("rev-parse", "--verify", "--end-of-options", f"{args.head}^{{commit}}").strip()
        merge_base = git("merge-base", base.decode("ascii"), head.decode("ascii")).strip()
        return check(merge_base.decode("ascii"), head.decode("ascii"))
    except subprocess.CalledProcessError as error:
        details = error.stderr.decode(errors="replace").strip()
        print(f"error: Git could not compare revisions. {details}", file=sys.stderr)
    except (csv.Error, ValueError) as error:
        print(f"error: {error}", file=sys.stderr)
    return 1


if __name__ == "__main__":
    sys.exit(main())
