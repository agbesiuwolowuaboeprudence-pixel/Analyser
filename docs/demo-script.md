# Demonstration runbook and rehearsal script

Project 36 — RBAC Policy Analyser. This is the practical script for the live demonstration
(about 10 minutes) and the checklist for rehearsing it. The technical detail behind each segment is in
[`report/report.pdf`](../report/report.pdf).

Nothing in the demo needs the internet: the policy files, generator, tests and both implementations are in the
repository. The annotated screenshots in [`screenshots/`](../screenshots) are the backup if a tool is missing on
the presentation machine.

## Roles for the session

Suggested hand-out; fill in names before rehearsal and make sure every member can run at least one segment and
answer questions about it.

| Segment | Suggested speaker | Backup speaker |
|---|---|---|
| Setup, Scenario 1, Scenario 2 (0:00–3:00) | Presenter A: | |
| Faculty analysis, validation, interactive Prolog (3:00–7:00) | Presenter B: | |
| Java parity, test suites, performance, close (7:00–10:00) | Presenter C: | |

Whoever is driving the keyboard should keep the terminal font large enough for the back of the room (about 16–18 pt)
and close notifications before starting.

## Before the session (T-1 day and T-10 minutes)

Environment: SWI-Prolog 9 or later and JDK 17 or later. On Windows, if `swipl` is not on `PATH`, use the full path,
usually `"C:\Program Files\swipl\bin\swipl.exe"`.

Run from the repository root:

```bash
# 1. Confirm tools
swipl --version
java -version
javac -version

# 2. Both suites must pass (do this the day before and again just before)
swipl tests/prolog/run_tests.pl
bash scripts/rbac.sh test              # Windows: .\scripts\rbac.ps1 test

# 3. Create the performance policy in advance (not committed; fixed seed 42)
swipl tests/performance/generate.pl samples/large.csv

# 4. Smoke-test the exact demo commands
swipl src/prolog/main.pl samples/scenarios.csv can ama approve grades_csm281 10
bash scripts/rbac.sh samples/scenarios.csv can ama approve grades_csm281 10
```

Checklist before you start:

- [ ] Both test suites pass: Prolog 128 tests, Java 94 tests.
- [ ] `samples/large.csv` exists and is the generated 5,000-user policy (16,186 lines).
- [ ] Terminal is opened in the repository root, font enlarged, scrollback cleared, notifications off.
- [ ] Screenshots 01–07 are open in a second window or tab as fallback.
- [ ] The interactive session works: `swipl src/prolog/main.pl` with no arguments enters the SWI-Prolog prompt
      (`?-`), and `load_policy('samples/faculty.csv').` returns `true.` (press `;` for more answers in list queries).
- [ ] One timed rehearsal has been completed; each speaker knows their hand-over line.
- [ ] Every member can point to `DECLARATION.md` if asked about AI assistance.

## Timed run sheet

### 0:00–0:30 — Setup and framing

Say what the tool does and which paradigm is which:

- **SWI-Prolog** is the main logic/declarative system: it loads one CSV policy, answers access questions with
  a shortest-chain justification, checks separation of duty and four anomalies, and runs what-if and
  sensitive-action analyses.
- **Java 17** is the independent imperative comparison checker for the shared commands
  (`validate`, `can`, `who-can`, `sod`, `anomalies`), standard library only.
- Both read the same format documented in `docs/policy-format.md`; the three sample policies are
  `samples/scenarios.csv`, `samples/faculty.csv` and `samples/invalid.csv`.
- Evidence to mention: 128 Prolog tests, 94 Java tests, 50 shared queries answered identically, and every query
  under the 100 ms limit on 5,000 users / 200 roles.

### 0:30–2:00 — Brief Scenario 1: access decision and justification (D2, D3)

```bash
swipl src/prolog/main.pl samples/scenarios.csv validate
swipl src/prolog/main.pl samples/scenarios.csv can ama approve grades_csm281 10
```

Expected:

```text
Policy is valid (0 warning(s)).
true, via ama -> hod_csm -> lecturer -> approve(grades_*)
```

Explain the chain: `ama` has `hod_csm`, which inherits `lecturer`, whose `approve(grades_*)` matches
`grades_csm281` at hour 10. Show deny precedence and the time window in the same policy:

```bash
swipl src/prolog/main.pl samples/scenarios.csv can kojo approve grades_csm281 10
swipl src/prolog/main.pl samples/scenarios.csv can kojo publish timetable_l100 9
swipl src/prolog/main.pl samples/scenarios.csv can kojo publish timetable_l100 20
```

Expected:

```text
false, denied via kojo -> student -> deny(student, approve, grades_*)
true, via kojo -> exam_officer -> publish(timetable_*)
false, no permission of kojo allows publish on timetable_l100 at hour 20
```

Point out that the student deny beats the lecturer permission even though `kojo` also holds
`exam_officer`, and that the publish permission is only 08:00–17:00. Backup: screenshot 01.

### 2:00–3:00 — Brief Scenario 2: separation of duty (D4)

```bash
swipl src/prolog/main.pl samples/scenarios.csv sod
```

Expected:

```text
kojo holds exam_officer and student (mutually exclusive)
```

Explain that SoD is checked statically and through inheritance, and that the engine reports one line per user
per conflicting pair. Mention the same decision in Java:

```bash
bash scripts/rbac.sh samples/scenarios.csv sod
```

Backup: screenshot 02.

### 3:00–5:00 — Faculty policy: anomalies, what-if and sensitive actions (D5–D7, H)

```bash
swipl src/prolog/main.pl samples/faculty.csv anomalies
swipl src/prolog/main.pl samples/faculty.csv sod
swipl src/prolog/main.pl samples/faculty.csv whatif remove ama hod approve grades_csm281 10
swipl src/prolog/main.pl samples/faculty.csv sensitive
```

Expected `anomalies`:

```text
Role 'guest' is not held by any user.
Permission read(public_*) of role 'guest' is granted to nobody.
User 'efua' has privileges their manager 'dzifa' lacks: read(payments_*)
User 'kekeli' has privileges their manager 'yaw' lacks: manage(accounts_*), read(logs_*)
```

Expected `sod`:

```text
efua holds finance_officer and auditor (mutually exclusive)
```

Expected `whatif`:

```text
Removing role 'hod' for 'ama' changes who can approve grades_csm281 at hour 10:
  gain access: nobody
  lose access: ama
```

Expected `sensitive`:

```text
approve(grades_*): abena, akosua, akua, ama, efo, esi, kofi, kwame, nana, yaw
publish(results_*): adjoa
approve(payments_*): dzifa, efua
manage(accounts_*): kekeli
```

Explain the four anomaly families present in the realistic 40-user, 15-role policy: unused role, permission
granted to nobody, and the two above-manager findings (the manager check understands wider patterns, missing
hours and partial denies, not just matching labels). The what-if run changes one assignment in memory, compares
who can act before and after, and restores the policy; there is no disk write. The sensitive report lists every
user who receives an overlapping permission at any hour. Backup: screenshot 03.

### 5:00–6:00 — Invalid input and error handling (E5)

```bash
swipl src/prolog/main.pl samples/invalid.csv validate; echo "exit code: $?"
swipl src/prolog/main.pl samples/no_such_file.csv sod; echo "exit code: $?"
```

Expected highlights from `validate`:

```text
ERROR line 5: Manager 'boss' of user 'kojo' is not a defined user.
WARNING line 6: Duplicate user 'dean' ignored.
ERROR line 13: Undefined role 'exam_offcer' in assignment of user 'kojo'.
ERROR line 14: Unknown fact type 'asign'. Expected one of: user, role, inherits, assign, permission, deny, sod, sensitive.
ERROR line 16: The from_hour must be a whole hour from 0 to 23, found 'eight'.
ERROR line 17: 'permission' needs 3 to 5 values but has 2.
ERROR line 18: A role cannot be mutually exclusive with itself ('student').
Policy has 6 error(s).
exit code: 2
```

The missing file prints `ERROR: Policy file not found: samples/no_such_file.csv`, says
`The policy has errors; fix them before running queries.` and exits with code 2. No stack trace is ever shown.
Exit codes are 0 ok, 1 bad command line, 2 invalid policy, 3 internal error. Run the same command through Java
to show identical output if useful. Backup: screenshot 04.

### 6:00–7:00 — Interactive Prolog and query modes (E1–E3)

```bash
swipl src/prolog/main.pl
```

At the `?-` prompt:

```prolog
?- load_policy('samples/faculty.csv').
true.

?- forall(can_at(U, approve, grades_csm281, 10), writeln(U)).
kwame
ama
yaw
kofi
akosua
akua
esi
abena
nana
efo
true.

?- decision(ama, approve, grades_x, 10, D), explanation(D, Text).
D = allow([ama, hod, senior_lecturer, lecturer], permission(lecturer, approve, 'grades_*', none, none)),
Text = "true, via ama -> hod -> senior_lecturer -> lecturer -> approve(grades_*)".

?- sod_violations(V).
V = [violation(efua, finance_officer, auditor)].

?- halt.
```

Emphasise that the same relation answers in different argument modes: a yes/no question, a “who can?” query
with `U` unbound, and a what-can-this-user-do query with action/resource unbound. `explanation/2` unpacks the
proof term into the brief's text justification. If a query returns a list shown with `|...`, press `w` (write)
or use the `forall(..., writeln(...))` form above. Backup: screenshots 01 and 03.

### 7:00–8:30 — Java parity and test suites (E8, E9)

```bash
bash scripts/rbac.sh samples/scenarios.csv can ama approve grades_csm281 10
bash scripts/rbac.sh samples/faculty.csv anomalies
bash scripts/rbac.sh test
```

Expected: identical allow line and identical four anomaly lines as the Prolog system; then:

```text
Java checker tests
------------------------------------------
  Brief scenarios (Section F) ..  2/2  ok
  Policy validation ........... 15/15 ok
  Inheritance cycles ..........  4/4  ok
  Other anomalies ............. 10/10 ok
  Access rules ................  9/9  ok
  Command line ................  4/4  ok
  Shared queries (E8) ......... 50/50 ok
------------------------------------------
  Total: 94 passed, 0 failed
```

Run the Prolog suite too (or show screenshot 05):

```bash
swipl tests/prolog/run_tests.pl
```

Expected ending: `% All 79 (+49 sub-tests) tests passed` — 79 top-level and 49 sub-tests, 128 total. Explain that
the 50 shared rows are the same file (`tests/crosscheck/queries.csv`) read by both test suites, and that the
verification log records 2,000 matching large-policy justifications and 315/315 random-policy checks against a
brute-force oracle. Backup: screenshots 05 and 06.

### 8:30–10:00 — Performance (E10) and close

```bash
swipl tests/performance/timing.pl samples/large.csv
bash scripts/rbac.sh bench samples/large.csv
```

Expected shape (numbers vary by machine; both print the same allowed count 23 and PASS):

```text
Loaded 5000 users and 200 roles in 381 ms
200 access queries: median 0.15 ms, slowest 12.52 ms, allowed 23
who-can read res_5_x (all 5000 users): 34.63 ms, 933 users
PASS: every single query took under 100 ms

Loaded 5000 users and 200 roles in 208 ms
200 access queries: median 0.04 ms, slowest 0.50 ms, allowed 23
who-can read res_5_x (all 5000 users): 14.79 ms, 933 users
PASS: every single query took under 100 ms
```

Explain that the policy has 5,000 users, 200 roles, 600 permissions, 10,061 assignments and 100 denies; the
requirement is every query under 100 ms, and both systems have large headroom. Java is faster because it
caches role closures and user permissions imperatively; Prolog stays concise and declarative, and its whole-policy
`anomalies` command is the slowest operation (seconds, not milliseconds). Close with the limitations (static
single policy, hourly windows, one change per what-if) and the deliverables status; mention the submission ZIP is
built with `scripts/package.sh <StudentID>` / `package.ps1` once the StudentID is confirmed. Backup: screenshot 07.

## If something fails live

1. Do not debug in front of the audience; switch to the matching screenshot in `screenshots/` and keep the
   explanation going.
2. If `swipl` is missing on the presentation machine, show screenshots 01–07 and run the Java equivalents with
   `bash scripts/rbac.sh ...` (or PowerShell); the Java checker covers `validate`, `can`, `who-can`, `sod` and
   `anomalies`.
3. If `samples/large.csv` is missing, do not generate it during the demo unless there is time; show screenshot 07
   and quote the recorded timings from `tests/TEST_RESULTS.md`.
4. If a script reports `build` permission or classpath trouble on Windows, run
   `powershell -ExecutionPolicy Bypass -File scripts\rbac.ps1 test`; on Git Bash the script already switches the
   classpath separator.
5. If a query shows `|...` in an answer list, press `w` at the prompt to write the full list, or use the
   `forall(..., writeln(...))` form in the interactive script.

## Rehearsal record

Fill this in during the practice run so the team knows what has been verified.

| Date | Who ran it | Duration | Segments rehearsed | Problems found / fixed | Next action |
|---|---|---|---|---|---|
| | | | All / list: | | |
| | | | All / list: | | |
| | | | All / list: | | |

## Likely examiner questions (short answers)

- **Why Prolog for the main system?** Policy rules are facts and implications; tabled recursion gives
  terminating role closure, proof terms carry justifications, negation as failure expresses absence checks, and
  one relation answers in several argument modes (E1–E3).
- **Why is the justification the shortest chain?** It is concise and unambiguous; ties go to the alphabetically
  first chain and then the earliest fact in the file, so both Java and Prolog produce byte-identical text.
- **How does deny precedence work?** Both implementations check every applicable deny first and choose the
  shortest deny chain; only if none applies do they look for an allowing permission.
- **How do you know the two implementations agree?** The same 50 queries are asserted in both test suites;
  validation on 33 edge-case files, 2,000 large-policy justifications, 315/315 random-policy checks and the
  4,918-line large-policy anomaly report also match.
- **How does the manager comparison avoid simplistic label matching?** It checks resource pattern coverage,
  every hour of the permission's time window, and partial denies on the manager but not the user.
- **Does what-if modify the policy file?** No. It temporarily asserts/retracts one assignment in memory,
  recomputes `who-can`, and restores the original state with `setup_call_cleanup`; a test asserts restoration.
- **What happens on invalid input?** Each bad line is reported with its line number and left out; warnings for
  duplicates are ignored; queries refuse to run on a policy with errors and return exit code 2; no stack traces.
- **Why does Java not implement what-if/sensitive?** The brief marks D6/D7 as “not needed” for the comparison
  component; the Prolog system owns them. Java implements every shared command with identical output.
- **What are the limitations?** Static RBAC only, hourly time windows, one assignment change per what-if,
  single-file policies, no dynamic/attribute constraints; the old web prototype is excluded from the submission
  because the brief permits standard libraries only.
