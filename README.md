# RBAC Policy Analyser (Project 36)

Programming Paradigms module, Project 36. The tool loads a university's users, roles, permissions
and constraints, answers access questions with a justification, and finds policy violations.

- **Main system (logic / declarative):** SWI-Prolog, in `src/prolog/`
- **Comparison component (imperative):** Java 17, in `src/java/rbac/`, standard library only

Both read the same policy file format: [`docs/policy-format.md`](docs/policy-format.md).

## Folder layout

```
docs/          policy format and rules, and the demonstration/rehearsal runbook (demo-script.md)
samples/       scenarios.csv (the brief's two scenarios), faculty.csv (realistic faculty policy),
               invalid.csv (error demo), expected-output.txt
scripts/       rbac.ps1 / rbac.sh: build, run, test and time the Java checker
               package.ps1 / package.sh: check the submission and build the ZIP
screenshots/   annotated captures of the demo runs (C2)
report/        report.pdf (the technical report), report.html and figures/ (source)
src/prolog/    policy.pl, access.pl, sod.pl, anomaly.pl, whatif.pl, main.pl
src/java/      Java access checker (6 files)
tests/prolog/  plunit tests and run_tests.pl
tests/java/    Java tests and benchmark
tests/crosscheck/   50 shared queries both systems must answer the same way
tests/performance/  large-policy generator and Prolog timing
```


## Status

| Requirement | Prolog | Java |
|---|---|---|
| D1 load policy, E4 format, E5 validation | `policy.pl` | `PolicyLoader` |
| D2 `can/3`: inheritance, deny overrides allow, time of day | `access.pl` | `AccessChecker` |
| D3 justification (chain of roles) | `access.pl` | `AccessChecker` |
| D4 separation of duty | `sod.pl` | `Analysis` |
| D5 four anomaly checks | `anomaly.pl` | `Analysis` |
| D6 what-if analysis | `whatif.pl` | not needed |
| D7 sensitive-action report | `whatif.pl` | not needed |
| E3 queries in any argument mode | `can(U, delete, grades_x)`, `can(ama, A, R)` | not needed |
| E8 same answers on 50 queries | 50/50 | 50/50 |
| E9 tests (30+ plunit) | 128 passing | 94 passing |
| E10 5,000 users, 200 roles, every query under 100 ms | access query under 16 ms; who-can 31–47 ms | access query under 9 ms; who-can 12–15 ms |
| H realistic faculty policy | `samples/faculty.csv` | |

The technical report is [`report/report.pdf`](report/report.pdf), the rehearsal runbook is
[`docs/demo-script.md`](docs/demo-script.md), and the 2026-12-30 Linux verification rerun is recorded in
[`tests/TEST_RESULTS.md`](tests/TEST_RESULTS.md). Still to do: rehearse the live demonstration using the runbook,
confirm the StudentID, and build the submission ZIP.

## Prerequisites

- SWI-Prolog 9 or later (`swipl --version`)
- JDK 17 or later (`java -version`, `javac -version`)

## Run the Prolog system

From the repository folder (on Windows, if `swipl` is not found, use the full path, usually
`"C:\Program Files\swipl\bin\swipl.exe"`):

```
swipl src/prolog/main.pl samples/scenarios.csv can ama approve grades_csm281
swipl tests/prolog/run_tests.pl
```

| Command (after the policy file) | What it does |
|---|---|
| `validate` | Check the policy and list problems |
| `can <user> <action> <resource> [hour]` | Answer an access question with a justification |
| `who-can <action> <resource> [hour]` | List every user who can do it |
| `sod` | Separation-of-duty violations |
| `anomalies` | Cycles, unused roles, permissions granted to nobody, users above their manager |
| `whatif add\|remove <user> <role> <action> <resource> [hour]` | Who gains or loses access if an assignment changes |
| `sensitive` | Every user who can perform a sensitive action |

`hour` is 0–23 and defaults to the current hour. Exit codes: 0 ok, 1 bad command line,
2 invalid policy, 3 internal error. Errors are printed as messages, never stack traces.

The brief's two scenarios:

```
$ swipl src/prolog/main.pl samples/scenarios.csv can ama approve grades_csm281
true, via ama -> hod_csm -> lecturer -> approve(grades_*)

$ swipl src/prolog/main.pl samples/scenarios.csv sod
kojo holds exam_officer and student (mutually exclusive)
```

Or interactively: `swipl src/prolog/main.pl`, then for example

```
?- load_policy('samples/faculty.csv').
?- can_at(U, approve, grades_csm281, 10).       % who can approve these grades? (press ; for more)
?- forall(can_at(U, approve, grades_csm281, 10), writeln(U)).   % or list them all
?- decision(ama, approve, grades_x, 10, D), explanation(D, Text).
?- sod_violations(V).
```

## Run the Java checker

| | Windows (PowerShell) | Linux |
|---|---|---|
| Tests | `.\scripts\rbac.ps1 test` | `bash scripts/rbac.sh test` |
| A question | `.\scripts\rbac.ps1 samples\scenarios.csv can ama approve grades_csm281` | `bash scripts/rbac.sh samples/scenarios.csv can ama approve grades_csm281` |

If Windows blocks the script, run `powershell -ExecutionPolicy Bypass -File scripts\rbac.ps1 test`.
The Java checker has the commands `validate`, `can`, `who-can`, `sod` and `anomalies`, with the same
output as the Prolog system.

## Performance test

```
swipl tests/performance/generate.pl samples/large.csv     # 5,000 users, 200 roles (not committed)
swipl tests/performance/timing.pl samples/large.csv       # Prolog timings
bash scripts/rbac.sh bench samples/large.csv              # Java timings (Windows: .\scripts\rbac.ps1 bench ...)
```

Both run the same 200 queries and print how many were allowed, so their answers can be compared.

## Build the submission ZIP

When `report/report.pdf` exists and every row of `DECLARATION.md` names its member:

| Windows (PowerShell) | Linux |
|---|---|
| `.\scripts\package.ps1 <StudentID>` | `bash scripts/package.sh <StudentID>` |

The script writes `git-log.txt`, checks every item brief C2 requires, and builds
`dist/PP2026_<StudentID>_P36.zip` from the files tracked by Git (no build output or generated
test data). If anything is missing it lists it and builds nothing.

## Screenshots

| File | Shows |
|---|---|
| `01-scenario-1-access-with-justification.png` | Brief Scenario 1 (D2, D3) |
| `02-scenario-2-separation-of-duty.png` | Brief Scenario 2 and deny precedence (D4) |
| `03-faculty-anomalies-whatif-sensitive.png` | Anomalies, what-if, sensitive actions (D5–D7) |
| `04-invalid-input-error-handling.png` | Error messages and exit codes (E5) |
| `05-prolog-test-suite.png` | 128 plunit tests (E9) |
| `06-java-same-input-and-tests.png` | Java on the same input, 94 tests (E8) |
| `07-performance-5000-users.png` | Timings on 5,000 users and 200 roles (E10) |

## Team rules

- Work on a branch and open a pull request; never push to `main` directly.
- Commit at least twice a week under your own GitHub account.
- Run both test suites before every pull request.
- Record AI help and borrowed code in [`DECLARATION.md`](DECLARATION.md) the same day.

The earlier Spring Boot and React prototype is kept on the `web-prototype` branch. It is not part of
the submission, because the brief allows standard libraries only.
