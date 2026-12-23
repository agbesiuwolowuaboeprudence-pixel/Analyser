# RBAC Policy Analyser (Project 36)

Programming Paradigms module, Project 36. The tool loads a university's users, roles, permissions
and constraints, answers access questions with a justification, and finds policy violations.

- **Main system (logic / declarative):** SWI-Prolog, in `src/prolog/` (not written yet)
- **Comparison component (imperative):** Java 17, in `src/java/rbac/`, standard library only

Both read the same policy file format: [`docs/policy-format.md`](docs/policy-format.md).

## Folder layout

```
docs/      policy format guide (later: design note, diagrams)
samples/   scenarios.csv (the brief's two scenarios), invalid.csv (error demo), expected-output.txt
scripts/   rbac.ps1 (Windows) and rbac.sh (Linux): build, run and test
src/java/  Java access checker (6 files)
tests/     Java tests and TEST_RESULTS.md
```

Folders still to come: `src/prolog/`, `tests/prolog/`, `report/`, `screenshots/`.

## Status

| Part | Status |
|---|---|
| Java access checker | Done: validation, `can`, `who-can`, separation of duty, four anomaly checks |
| Java tests | 34 passing |
| Prolog modules: `policy.pl`, `access.pl`, `sod.pl`, `anomaly.pl`, `whatif.pl` | To do |
| plunit tests (30+), 50-query cross-check, faculty policy, performance test | To do |

## Run it

Needs JDK 17 or later. From the repository folder:

| | Windows (PowerShell) | Linux |
|---|---|---|
| Run the tests | `.\scripts\rbac.ps1 test` | `./scripts/rbac.sh test` |
| Ask a question | `.\scripts\rbac.ps1 samples\scenarios.csv can ama approve grades_csm281` | `./scripts/rbac.sh samples/scenarios.csv can ama approve grades_csm281` |

If Windows blocks the script, run `powershell -ExecutionPolicy Bypass -File scripts\rbac.ps1 test` instead.
Add `-v` after `test` to list every test.

Commands, after the policy file:

| Command | What it does |
|---|---|
| `validate` | Check the policy and list problems |
| `can <user> <action> <resource> [hour]` | Answer an access question with a justification |
| `who-can <action> <resource> [hour]` | List every user who can do it |
| `sod` | Separation-of-duty violations |
| `anomalies` | Cycles, unused roles, permissions granted to nobody, users above their manager |

`hour` is 0–23 and defaults to the current hour. Errors are printed as messages, never stack traces.

The brief's two scenarios:

```
$ rbac samples/scenarios.csv can ama approve grades_csm281
true, via ama -> hod_csm -> lecturer -> approve(grades_*)

$ rbac samples/scenarios.csv sod
kojo holds exam_officer and student (mutually exclusive)
```

## Team rules

- Work on a branch and open a pull request; never push to `main` directly.
- Commit at least twice a week under your own GitHub account.
- Run the tests before every pull request.
- Record AI help and borrowed code in [`DECLARATION.md`](DECLARATION.md) the same day.

The earlier Spring Boot and React prototype is kept on the `web-prototype` branch. It is not part of
the submission, because the brief allows standard libraries only.
