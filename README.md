# expense-tracker

A Kotlin command-line expense tracker with categories and monthly totals, built with Gradle.
It records expenses with a date, category, amount and optional note, persists them to a local
CSV file, and reports spending by category and by month.

## Features

- Add an expense with a date, category, amount and note.
- List all recorded expenses, newest first.
- Delete an expense by its identifier.
- Per-category totals for a selected month and the monthly grand total.
- Chronological monthly totals across all recorded expenses.
- Input validation for amounts, dates, categories and ids, with clear error messages and a non-zero exit code.
- File-based persistence (CSV), overridable through the `EXPENSE_FILE` environment variable.

## Requirements

- JDK 21 or later (the build uses the Gradle JVM toolchain set to Java 21). If no JDK 21 is
  installed, Gradle downloads one through the foojay toolchain resolver declared in
  `settings.gradle.kts`; this is how the JDK 23 leg of the CI matrix builds.
- The Gradle Wrapper is committed to the repository, including `gradle-wrapper.jar`; no global
  Gradle installation is required.

## Build, test and run

```bash
# Build the project; this also runs tests, static analysis and generates the coverage reports
./gradlew build

# Run the unit tests only
./gradlew test

# Run the application (pass arguments after --args)
./gradlew run --args="add --date 2026-11-01 --category food --amount 12.50 --note lunch"
./gradlew run --args="list"
./gradlew run --args="delete --id 3"
./gradlew run --args="report --month 2026-11"
./gradlew run --args="help"
```

On Windows use `gradlew.bat` instead of `./gradlew`.

### Distribution

`./gradlew build` also produces a runnable distribution, because `assemble` depends on `distZip`:

```bash
./gradlew build
unzip build/distributions/expense-tracker-1.0.0.zip -d /opt
/opt/expense-tracker-1.0.0/bin/expense-tracker add --date 2026-12-03 --category food --amount 9.80
/opt/expense-tracker-1.0.0/bin/expense-tracker report --month 2026-12
```

On Windows the launcher is `bin\expense-tracker.bat`. The archive holds the compiled jar, the
Kotlin runtime and both launchers, so it needs only a Java 21 runtime and no Gradle. The CI
pipeline unpackages the archive on the runner and runs `help` from it, so a broken distribution
fails the build rather than being discovered after release. Timestamps are dropped and entries
are ordered, so two builds of the same commit on the same machine with the same toolchain produce
identical bytes; that was checked by building twice and comparing SHA-256, not assumed from the
configuration. Byte-identical output across operating systems is not claimed.

### Continuous integration

`.github/workflows/ci.yml` runs on every push to `main` and on every pull request. The build job
is a JDK 21 / JDK 23 matrix: the same `./gradlew build` must pass on both, so a change that only
works on the newest JDK fails visibly instead of being found later. The 21 leg additionally
uploads the Kover and detekt reports and the distribution archive, and both legs unpack the
distribution and run `help` from it.

### Static analysis, formatting and coverage

`./gradlew build` runs detekt and ktlint through `check` and writes both coverage reports, so a
clean clone produces all of the following without extra commands:

- detekt: `build/reports/detekt/detekt.html`
- ktlint: reported inline on failure; run `./gradlew ktlintCheck` to see the findings
- Kover HTML: `build/reports/kover/html/index.html`
- Kover XML: `build/reports/kover/report.xml`

The individual tasks are still available:

```bash
./gradlew detekt
./gradlew ktlintCheck     # add ktlintFormat to apply the fixes it can make itself
./gradlew koverHtmlReport koverXmlReport
```

Formatting is enforced rather than merely recommended: ktlint 12.1.2 checks every `.kt` and
`.kts` file, and `.editorconfig` pins the line width to 120 so that the formatter and detekt's
`MaxLineLength` rule agree. Without that agreement ktlint will happily join a lambda onto one
line that detekt then rejects, which is exactly what happened the first time the two were run
together.

The build also enforces a quality gate: `koverVerify` fails the build when line coverage drops
below 90%, so a change that adds untested code cannot pass a green pipeline.

## Usage

Categories: `food`, `transport`, `entertainment`, `housing`, `shopping`, `health`, `other`.

| Command | Description |
| --- | --- |
| `add --date YYYY-MM-DD --category <category> --amount <number> [--note <text>]` | Record a new expense. |
| `list` | List all expenses, newest date first. |
| `delete --id <id>` | Remove one expense by its identifier (alias `rm`). |
| `update --id <id> [--category <c>] [--amount <n>] [--note <text>]` | Change selected fields of an expense (alias `edit`); omitted fields are left unchanged. |
| `report [--month YYYY-MM]` | Show per-category and total spending for a month (current month if omitted). |
| `help` | Print usage information. |

Options accept both the long form (`--category`) and the short form (`-c`). The default data
file is `~/.expense-tracker/expenses.csv`; set `EXPENSE_FILE` to use a different path, which is
also how the tests keep their data in a temporary directory.

## Architecture

The code is layered so business rules do not depend on the command line or on the storage format:

```mermaid
flowchart TD
    main["Main.kt<br/>argument wiring, exit codes"]
    parser["cli/CommandParser<br/>text → Command"]
    command["cli/Command<br/>sealed interface"]
    runner["cli/CommandRunner<br/>Command → text"]
    service["service/ExpenseService<br/>validation, aggregation"]
    repo["storage/ExpenseRepository<br/>interface"]
    filerepo["storage/FileCsvRepository<br/>RFC 4180 reader/writer"]
    model["model/Expense, model/Categories"]
    file[("expenses.csv<br/>or EXPENSE_FILE")]

    main --> parser
    parser --> command
    command --> runner
    runner --> service
    service --> model
    service --> repo
    repo -.-> filerepo
    filerepo --> file
```

The arrows point the way a call travels: the parser produces a `Command`, the runner executes it
against the service, and the service reaches storage only through `ExpenseRepository`. The
dependencies in the other direction do not exist — `service` imports neither `cli` nor
`java.nio.file`, which is why `ExpenseService` can be tested against any repository and why the
storage format could be replaced without touching a business rule.

- `model/` — `Expense` domain entity and the fixed `Categories` set with validation.
- `storage/` — `ExpenseRepository` persistence boundary and the `FileCsvRepository` CSV implementation.
- `service/` — `ExpenseService`: validation, persistence, deletion and all aggregation logic.
- `cli/` — `Command` model, `CommandParser` argument parsing, and `CommandRunner` output.
- `Main.kt` — thin entry point that wires the components together and maps errors to exit codes.

Non-trivial data structures used for aggregation:

- A `HashMap` accumulates per-key totals while scanning the expenses.
- A `LinkedHashMap` preserves a stable, ordered view when the results are reported
  (chronological months, fixed category order).

## Testing and analysis results

- 77 test cases, 0 failures: 58 domain, storage and application tests (validation, aggregation,
  persistence round-trip including quoting and embedded newlines, ordering, deletion, partial
  update, exit codes, edge dates and amounts) and 19 command-line parsing tests (valid commands,
  short and long options, aliases, missing options, invalid dates, amounts and ids, unknown
  commands).
- Line coverage 95.1% (290/305), branch 84.0%, instruction 93.3%, method 94.4%, class 100%.
- detekt 1.23.8 reports 0 unresolved findings and no suppressions: the CSV parser was split into
  a scanner and a record builder, so the nested state machine no longer needs an exception.
- ktlint 12.1.2 reports 0 findings across the 19 Kotlin source files and the two build scripts.

### Mutation testing

Coverage says which lines ran, not whether a test would notice if a line were wrong. To ask the
second question, `tools/mutation/mutate.py` applies one small change at a time to production code —
a comparison flipped, a `+1` made `+2`, a `trim()` removed — runs the suite, and restores the file.
Mutants that make tests fail are killed; the ones that survive are tests that only look thorough.

The list has 14 mutants; 13 are killed, 1 is equivalent, and the equivalent one is not counted in
the score:

```
python tools/mutation/mutate.py          # run all
python tools/mutation/mutate.py --keep 8 # run one
python tools/mutation/mutate.py --list
```

The first run found two real gaps, both now covered by tests that the run itself motivated: the
monthly totals were never checked for *order* (only for per-month values, so returning a `HashMap`
in hash order passed), and `Categories.isValid` was never called directly, only after the service
had normalised the category, so its own lowercasing was untested. Both mutants are killed now.
The remaining survivor was analysed rather than covered: reading a CRLF as two line ends leaves an
empty record behind, and `findAll` drops records whose fields are all blank, so no test can see a
difference — it is recorded as equivalent, with the reason, instead of being quietly removed.

This is a hand-written mutant list, not a bytecode mutation tool. PIT and its relatives need
Kotlin-specific handling because synthetic null checks and final classes turn many mutants invalid,
and an invalid mutant looks like a bug in the measurement. Fourteen explicit changes take longer
per mutant but leave nothing to interpret.

The pipeline runs the whole build on both JDK 21 and JDK 23 (matrix), so the toolchain pin is
tested rather than assumed: on the JDK 23 leg Gradle itself runs on 23 while the toolchain still
compiles for 21, which is the situation the foojay resolver in `settings.gradle.kts` exists for.

## Branching model and workflow

- `main` always holds a buildable, tested state.
- Changes are made on a short-lived branch cut from `main` and merged back through a pull
  request, with the pull request describing the reason for the change. This holds for every
  change from PR #1 onwards; the seven branches of 27–28 November were merged locally and pushed
  as merge commits before the practice started, so they have no pull request. They are listed in
  `PROJECT_LOG.md` with their merge commits and remain on the remote, so the increments they
  carry can still be read and diffed.
- Branch names are prefixed by intent: `feature/` for behaviour, `fix/` for repairs, `docs/`
  for documentation.
- The build, tests and static analysis run on every pull request and every push to `main`;
  committing build outputs, generated reports or credentials is avoided through `.gitignore`.

Decisions and their reasons, plus the current state of each part of the toolchain, are recorded
in `PROJECT_LOG.md`. That file also states how it was compiled: it was opened on 2 December at
the review stage, so its entries for the two preceding days are marked as reconstructed from the
commits they name rather than presented as notes kept at the time.

## Reflection

Using Gradle changed the workflow from running scripts by hand to declaring repeatable build
tasks: compile, test, static analysis and coverage are one command, and the wrapper pins the
toolchain so a clean clone on another machine reproduces the same build. Separating the service
layer from the CLI and storage made the core rules straightforward to test without launching the
application, and pulling static analysis into the build caught bad smells early instead of
leaving them for review.

Two problems only appeared on a clean machine. The first was a Kotlin/Gradle version pair that
worked from a warm cache but is outside the supported range; the second was the wrapper jar
being excluded by a broad `*.jar` ignore rule, which left a clone with nothing to run. Both are
recorded in `PROJECT_LOG.md`; together they showed that a locally green build is not evidence
that the build reproduces elsewhere, and that the ignore rules and the committed wrapper are part
of the build's correctness rather than incidental housekeeping.

## Use of AI assistance

This project was developed with the help of an AI assistant, used as a coding and writing tool.
It drafted and refactored the Kotlin sources, drafted tests and the mutation list, reviewed the
build and CI configuration, ran the build and the measurements, and drafted this file. It did not
choose the domain, decide the toolchain trade-offs, or accept a change: every change was reviewed
and accepted before it was committed, and the author is responsible for the content of this
repository and for being able to explain it. Generated code is disclosed here rather than
presented as wholly the author's own, in line with section 10 of the brief, which treats
generated code presented without disclosure as a breach of academic integrity. Third-party
documentation and libraries are cited under References below.

## References

- Kotlin Gradle plugin: https://kotlinlang.org/docs/gradle-configure-project.html
- Gradle compatibility matrix: https://docs.gradle.org/current/userguide/compatibility.html
- Gradle Wrapper: https://docs.gradle.org/current/userguide/gradle_wrapper.html
- Kotlin test: https://kotlinlang.org/api/kotlin-test/
- Kover: https://github.com/Kotlin/kotlinx-kover
- detekt: https://detekt.dev/
- JUnit 5: https://junit.org/junit5/
- RFC 4180, Common Format and MIME Type for CSV Files: https://www.rfc-editor.org/rfc/rfc4180
