"""A small, explicit mutation-testing harness.

Each mutant is a single textual change to one production source file. The harness applies it,
runs the test suite, and restores the file, so the question it answers is narrow and honest:
does any test fail when this specific decision is changed?

It deliberately does not use a bytecode mutation framework. PIT and its relatives mutate .class
files, and Kotlin's null checks and synthetic members make many of the resulting mutants either
invalid or equivalent, which turns a measurement into an argument. A hand-written mutant list is
smaller, slower per mutant, and leaves no doubt about what was changed.

Usage:
    python tools/mutation/mutate.py            # run every mutant
    python tools/mutation/mutate.py --keep 3   # run only mutant 3
    python tools/mutation/mutate.py --list
"""

from __future__ import annotations

import argparse
import os
import shutil
import subprocess
import sys
import time
from dataclasses import dataclass
from pathlib import Path

REPO = Path(__file__).resolve().parents[2]
SERVICE = "src/main/kotlin/com/chenliyi/expense/service/ExpenseService.kt"
REPOSITORY = "src/main/kotlin/com/chenliyi/expense/storage/FileCsvRepository.kt"
CATEGORIES = "src/main/kotlin/com/chenliyi/expense/model/Categories.kt"
PARSER = "src/main/kotlin/com/chenliyi/expense/cli/CommandParser.kt"
MAIN = "src/main/kotlin/com/chenliyi/expense/Main.kt"

GRADLE = "gradlew.bat" if os.name == "nt" else "./gradlew"


def find_git() -> str:
    found = shutil.which("git")
    if found:
        return found
    for candidate in (r"C:\Program Files\Git\cmd\git.exe", "/usr/bin/git"):
        if Path(candidate).exists():
            return candidate
    raise SystemExit("git not found; install it or add it to PATH.")


GIT = find_git()


@dataclass(frozen=True)
class Mutant:
    number: int
    path: str
    change: str
    original: str
    replacement: str
    equivalent: str = ""
    """Why no test can observe this mutant. Non-empty means it is excluded from the score."""


MUTANTS: tuple[Mutant, ...] = (
    Mutant(
        1,
        SERVICE,
        "accepts a zero amount",
        "require(amount.signum() > 0)",
        "require(amount.signum() >= 0)",
    ),
    Mutant(
        2,
        SERVICE,
        "keeps the untrimmed note on add",
        "val trimmedNote = note.trim()",
        "val trimmedNote = note",
    ),
    Mutant(
        3,
        SERVICE,
        "keeps the untrimmed note on update",
        "note = note?.trim() ?: current.note",
        "note = note ?: current.note",
    ),
    Mutant(
        4,
        SERVICE,
        "breaks the same-day ordering of listAll",
        ".sortedWith(compareByDescending<Expense> { it.date }.thenByDescending { it.id })",
        ".sortedWith(compareByDescending<Expense> { it.date }.thenBy { it.id })",
    ),
    Mutant(
        5,
        SERVICE,
        "keeps the untrimmed category on add",
        "val normalizedCategory = Categories.normalize(category)",
        "val normalizedCategory = category",
    ),
    Mutant(
        6,
        SERVICE,
        "reports the wrong month in categoryTotals",
        "if (YearMonth.from(expense.date) == month) {",
        "if (YearMonth.from(expense.date) != month) {",
    ),
    Mutant(
        7,
        SERVICE,
        "deletes the oldest expense whatever the id",
        "expenses.firstOrNull { it.id == id }",
        "expenses.firstOrNull()",
    ),
    Mutant(
        8,
        SERVICE,
        "leaves monthlyTotals in hash order",
        "byMonth.toSortedMap().forEach { (month, total) -> ordered[month] = total }",
        "byMonth.forEach { (month, total) -> ordered[month] = total }",
    ),
    Mutant(
        9,
        CATEGORIES,
        "stops lowercasing the category",
        "fun isValid(category: String): Boolean = category.trim().lowercase() in ALL",
        "fun isValid(category: String): Boolean = category.trim() in ALL",
    ),
    Mutant(
        10,
        REPOSITORY,
        "forgets to double quotes when writing",
        'field.replace("\\"", "\\"\\"")',
        "field",
    ),
    Mutant(
        11,
        REPOSITORY,
        "treats a CRLF pair as two line ends",
        "if (text[index] == '\\r' && index + 1 < text.length && text[index + 1] == '\\n') 2 else 1",
        "1",
        equivalent=(
            "one line end instead of two leaves an empty record behind, and findAll drops every "
            "record whose fields are all blank, so no test can see the difference"
        ),
    ),
    Mutant(
        12,
        REPOSITORY,
        "values the escaped quote as one character",
        "current.append('\"')\n                    2",
        "current.append('\"')\n                    1",
    ),
    Mutant(
        13,
        REPOSITORY,
        "skips two ids instead of one",
        "findAll().maxOfOrNull { it.id }?.plus(1) ?: 1L",
        "findAll().maxOfOrNull { it.id }?.plus(2) ?: 1L",
    ),
    Mutant(
        14,
        REPOSITORY,
        "does not quote a field that contains a newline",
        "val needsQuote = field.any { it == ',' || it == '\"' || it == '\\n' || it == '\\r' }",
        "val needsQuote = field.any { it == ',' || it == '\"' }",
    ),
)


def gradle_env() -> dict[str, str]:
    env = os.environ.copy()
    for candidate in (
        r"C:\Users\50512\.jdks\jdk-21.0.13.1+2",
        "/usr/lib/jvm/temurin-21-jdk-amd64",
    ):
        if Path(candidate).exists():
            env["JAVA_HOME"] = candidate
            break
    return env


def run_tests() -> tuple[int, str]:
    result = subprocess.run(
        [str(REPO / GRADLE), "test", "--console=plain"],
        cwd=REPO,
        env=gradle_env(),
        capture_output=True,
        text=True,
        timeout=900,
    )
    return result.returncode, result.stdout + result.stderr


def git_restore(path: str) -> None:
    subprocess.run([GIT, "checkout", "--", path], cwd=REPO, check=True,
                   capture_output=True, text=True)


def apply_mutant(mutant: Mutant) -> None:
    file = REPO / mutant.path
    text = file.read_text(encoding="utf-8")
    count = text.count(mutant.original)
    if count != 1:
        raise SystemExit(
            f"mutant {mutant.number}: expected exactly one occurrence of the original text in "
            f"{mutant.path}, found {count}. The source moved; update the mutant instead of "
            f"letting it mutate the wrong thing."
        )
    file.write_text(text.replace(mutant.original, mutant.replacement), encoding="utf-8")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--keep", type=int, action="append", default=[],
                        help="run only the given mutant number (repeatable)")
    parser.add_argument("--list", action="store_true", help="list the mutants and exit")
    args = parser.parse_args()

    selected = [m for m in MUTANTS if not args.keep or m.number in args.keep]
    if args.list:
        for mutant in selected:
            print(f"{mutant.number:>2}  {mutant.path}: {mutant.change}")
        return 0

    if subprocess.run([GIT, "status", "--porcelain", "--untracked-files=no"], cwd=REPO,
                      capture_output=True, text=True).stdout.strip():
        print("Working tree has uncommitted changes; commit or stash first.", file=sys.stderr)
        return 1

    results: list[tuple[Mutant, str]] = []
    for mutant in selected:
        started = time.monotonic()
        try:
            apply_mutant(mutant)
            code, output = run_tests()
            if code != 0 and "Compilation error" in output:
                verdict = "invalid (did not compile)"
            elif code != 0:
                verdict = "killed"
            else:
                verdict = "SURVIVED"
        finally:
            git_restore(mutant.path)
        elapsed = time.monotonic() - started
        results.append((mutant, verdict))
        print(f"{mutant.number:>2}  {verdict:<26} {elapsed:5.1f}s  {mutant.change}")

    killed = sum(1 for _, v in results if v == "killed")
    survived = sum(1 for m, v in results if v == "SURVIVED" and not m.equivalent)
    equivalent = sum(1 for m, _ in results if m.equivalent)
    invalid = sum(1 for _, v in results if v.startswith("invalid"))
    score = killed / (killed + survived) if killed + survived else 0.0

    report = REPO / "build" / "reports" / "mutation" / "mutation.md"
    report.parent.mkdir(parents=True, exist_ok=True)
    lines = [
        "# Mutation testing",
        "",
        f"Mutants: {len(results)}, killed: {killed}, survived: {survived}, "
        f"equivalent: {equivalent}, invalid: {invalid}, score: {score:.1%}",
        "",
        "| # | File | Change | Result |",
        "| --- | --- | --- | --- |",
    ]
    for mutant, verdict in results:
        shown = "equivalent (excluded)" if mutant.equivalent else verdict
        lines.append(f"| {mutant.number} | `{Path(mutant.path).name}` | {mutant.change} | {shown} |")
    equivalents = [(m, v) for m, v in results if m.equivalent]
    if equivalents:
        lines += ["", "## Equivalent mutants", ""]
        lines += [f"- {m.number}: {m.equivalent}" for m, _ in equivalents]
    report.write_text("\n".join(lines) + "\n", encoding="utf-8")

    print(f"\nkilled {killed}, survived {survived}, equivalent {equivalent}, "
          f"invalid {invalid}, score {score:.1%}")
    print(f"report: {report}")
    return 0 if survived == 0 and invalid == 0 else 2


if __name__ == "__main__":
    raise SystemExit(main())
