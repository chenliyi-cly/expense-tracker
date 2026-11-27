# expense-tracker

A Kotlin command-line expense tracker with categories and monthly totals, built with Gradle.
It records expenses with a date, category, amount and optional note, persists them to a local
CSV file, and reports spending by category and by month.

## Features

- Add an expense with a date, category, amount and note.
- List all recorded expenses, newest first.
- Per-category totals for a selected month and the monthly grand total.
- Chronological monthly totals across all recorded expenses.
- Input validation for amounts, dates and categories, with clear error messages and a non-zero exit code.
- File-based persistence (CSV), overridable through the `EXPENSE_FILE` environment variable.

## Requirements

- JDK 21 or later (the build uses the Gradle JVM toolchain set to Java 21).
- The Gradle Wrapper is committed to the repository; no global Gradle installation is required.

## Build, test and run

```bash
# Build the project; this also runs tests, static analysis and coverage verification
./gradlew build

# Run the unit tests only
./gradlew test

# Run the application (pass arguments after --args)
./gradlew run --args="add --date 2026-11-01 --category food --amount 12.50 --note lunch"
./gradlew run --args="list"
./gradlew run --args="report --month 2026-11"
./gradlew run --args="help"
```

On Windows use `gradlew.bat` instead of `./gradlew`.

### Static analysis and coverage

```bash
# detekt static analysis (also runs as part of `check`)
./gradlew detekt

# HTML and XML coverage reports
./gradlew koverHtmlReport koverXmlReport
```

Reports are written under `build/reports/`:

- detekt: `build/reports/detekt/detekt.html`
- Kover HTML: `build/reports/kover/html/index.html`
- Kover XML: `build/reports/kover/report.xml`

## Usage

Categories: `food`, `transport`, `entertainment`, `housing`, `shopping`, `health`, `other`.

| Command | Description |
| --- | --- |
| `add --date YYYY-MM-DD --category <category> --amount <number> [--note <text>]` | Record a new expense. |
| `list` | List all expenses, newest date first. |
| `report [--month YYYY-MM]` | Show per-category and total spending for a month (current month if omitted). |
| `help` | Print usage information. |

The default data file is `~/.expense-tracker/expenses.csv`. Set `EXPENSE_FILE` to use a
different path, which also keeps tests isolated through temporary files.

## Architecture

The code is layered so business rules do not depend on the command line or on the storage format:

- `model/` — `Expense` domain entity and the fixed `Categories` set with validation.
- `storage/` — `ExpenseRepository` persistence boundary and the `FileCsvRepository` CSV implementation.
- `service/` — `ExpenseService`: validation, persistence and all aggregation logic.
- `cli/` — `Command` model, `CommandParser` argument parsing, and `CommandRunner` output.
- `Main.kt` — thin entry point that wires the components together and maps errors to exit codes.

Non-trivial data structures used for aggregation:

- A `HashMap` accumulates per-key totals while scanning the expenses.
- A `LinkedHashMap` preserves a stable, ordered view when the results are reported.

## Testing and analysis results

- Unit tests cover both domain logic (validation, aggregation, file round-trip, ordering) and
  command-line parsing (valid commands, missing options, invalid dates and amounts, unknown commands).
- Current results on a clean build: **17 test cases, 0 failures**; **line coverage about 67%**
  (Kover); **detekt reports 0 unresolved issues**.
- The only suppressed detekt finding is `NestedBlockDepth` on the CSV parser, documented inline:
  the RFC 4180 quote/branch state machine is inherently nested and the depth is local to that parser.

## Branching model

- `main` always holds a buildable, tested state.
- Work happens on short-lived feature branches named after the change (for example
  `feature/add-expense`, `feature/report`), which are merged into `main` through pull requests.
- Commit messages describe the increment; the history can be reviewed step by step.

## Reflection

Using Gradle changed the workflow from running scripts by hand to declaring repeatable build
tasks: compile, test, static analysis and coverage are all one command, and the wrapper pins the
toolchain so a clean clone on another machine reproduces the same build. Separating the service
layer from the CLI and storage made the core rules straightforward to test without launching the
application, and pulling static analysis into the build caught bad smells early instead of
leaving them for review. The main trade-off is configuration overhead: plugins, versions and tool
chains must be kept explicit and locked, which pays off most in CI and in team settings.
