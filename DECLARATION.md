# Declaration of external code, tools and AI assistance

Required by Section C3 of the brief. Add an entry the same day you use any external code
(over 5 lines), documentation you adapted, or an AI tool. Undeclared AI-generated code is
treated as plagiarism.

## AI assistance

| Date | Tool | Purpose | Files or functions affected | Member |
|---|---|---|---|---|
| 2026-12-23 | Claude (Anthropic) | Reviewed the first prototype, then generated the restructured repository: the plain-Java access checker, its tests, the run scripts, sample policies, README and policy-format guide | `src/java/rbac/*.java`, `tests/java/rbac/JavaTests.java`, `scripts/*`, `samples/*`, `README.md`, `docs/policy-format.md`, `tests/TEST_RESULTS.md`, `.gitignore`, `.gitattributes` | (fill in) |
| 2026-12-23 | Claude (Anthropic) | Generated the Prolog policy loader and its plunit tests, following the module guide | `src/prolog/policy.pl`, `tests/prolog/policy.plt` | (fill in) |
| 2026-12-23 | Claude (Anthropic) | Generated the remaining Prolog modules, their tests, the faculty sample policy, the 50 shared queries, the performance generator and timing programs, and the Java benchmark; changed the Java checker to break ties alphabetically and to speed up who-can | `src/prolog/access.pl`, `sod.pl`, `anomaly.pl`, `whatif.pl`, `main.pl`; `tests/prolog/*`; `samples/faculty.csv`; `tests/crosscheck/queries.csv`; `tests/performance/*`; `tests/java/rbac/Benchmark.java`; `src/java/rbac/RoleGraph.java`, `AccessChecker.java`, `Main.java`; `scripts/*`; `README.md`; `docs/policy-format.md`; `tests/TEST_RESULTS.md` | (fill in) |

## External code and documentation

| Date | Source | What was used | Where | Member |
|---|---|---|---|---|
| | | | | |

## Tools

| Tool | Version | Use |
|---|---|---|
| JDK | 17+ | Java comparison checker |
| SWI-Prolog (with plunit) | | Main system and tests |
| Git / GitHub | | Version control |
