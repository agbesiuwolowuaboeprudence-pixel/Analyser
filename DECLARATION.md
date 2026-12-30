# Declaration of external code, tools and AI assistance

Required by Section C3 of the brief. Add an entry the same day you use any external code
(over 5 lines), documentation you adapted, or an AI tool. Undeclared AI-generated code is
treated as plagiarism.

## AI assistance

| Date | Tool | Purpose | Files or functions affected | Member |
|---|---|---|---|---|
| 2026-12-23 | Claude (Anthropic) | Reviewed the first prototype, then generated the restructured repository: the plain-Java access checker, its tests, the run scripts, sample policies, README and policy-format guide | `src/java/rbac/*.java`, `tests/java/rbac/JavaTests.java`, `scripts/*`, `samples/*`, `README.md`, `docs/policy-format.md`, `tests/TEST_RESULTS.md`, `.gitignore`, `.gitattributes` | Reginald Selasi Alifui |
| 2026-12-23 | Claude (Anthropic) | Generated the Prolog policy loader and its plunit tests, following the module guide | `src/prolog/policy.pl`, `tests/prolog/policy.plt` | Reginald Selasi Alifui |
| 2026-12-23 | Claude (Anthropic) | Generated the remaining Prolog modules, their tests, the faculty sample policy, the 50 shared queries, the performance generator and timing programs, and the Java benchmark; changed the Java checker to break ties alphabetically and to speed up who-can | `src/prolog/access.pl`, `sod.pl`, `anomaly.pl`, `whatif.pl`, `main.pl`; `tests/prolog/*`; `samples/faculty.csv`; `tests/crosscheck/queries.csv`; `tests/performance/*`; `tests/java/rbac/Benchmark.java`; `src/java/rbac/RoleGraph.java`, `AccessChecker.java`, `Main.java`; `scripts/*`; `README.md`; `docs/policy-format.md`; `tests/TEST_RESULTS.md` | Reginald Selasi Alifui |
| 2026-12-27 | Claude (Anthropic) | Reviewed the repository, then wrote these fixes and their tests: the manager comparison now considers wider patterns, hours and partial denies; the Java chain keeps a role named like the user; signed hours, ambiguous deny subjects and invalid file names are reported; faster Java who-can; run scripts fixed for Git Bash and PowerShell | `src/java/rbac/AccessChecker.java`, `Analysis.java`, `Main.java`, `PolicyLoader.java`, `RoleGraph.java`; `src/prolog/access.pl`, `anomaly.pl`, `policy.pl`; `tests/java/rbac/JavaTests.java`; `tests/prolog/access.plt`, `anomaly.plt`, `policy.plt`; `scripts/*`; `docs/policy-format.md`; `README.md`; `tests/TEST_RESULTS.md` | Samuel Danyo |
| 2026-12-29 | Claude (Anthropic) | Captured and annotated the demo screenshots from real runs; wrote the submission packaging scripts; README updates; Linux script permissions | `screenshots/*.png`, `scripts/package.sh`, `scripts/package.ps1`, `scripts/rbac.sh`, `README.md`, `.gitignore` | Reginald Selasi Alifui |
| 2026-12-30 | OpenCode (DeepSeek V4.1 Flash) | Wrote the technical report and figures, created the demonstration/rehearsal runbook, completed the Member column from commit and PR authorship, fixed no-argument `main.pl` so the README interactive queries work, reran both test suites and CLI parity checks on Linux, and updated README and test results | `report/report.html`, `report/report.pdf`, `report/figures/*`, `docs/demo-script.md`, `src/prolog/main.pl`, `README.md`, `tests/TEST_RESULTS.md`, `DECLARATION.md` | Azumah Manasseh Asiwomeh |

## External code and documentation

| Date | Source | What was used | Where | Member |
|---|---|---|---|---|
| | | | | |

## Tools

| Tool | Version | Use |
|---|---|---|
| JDK | 17+ | Java comparison checker |
| SWI-Prolog (with plunit) | 9+ (verified 9.2.9 and 11.0.4) | Main system and tests |
| Git / GitHub | | Version control |
| WeasyPrint | 62.3 | Rendering the technical report HTML to PDF |
| Python / Matplotlib | 3.14 / 3.10 | Regenerating the report performance figure |
