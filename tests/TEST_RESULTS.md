# Test results

Latest team run: 2026-12-27. SWI-Prolog 11.0.4, Java 25.0.1, Windows 11 x64.
Linux verification rerun: 2026-12-30. SWI-Prolog 9.2.9, OpenJDK 21.0.9-ea, Kali Linux 6.16.8+kali-amd64
(AMD Ryzen 5 PRO 3500U, 8 logical cores, 13 GiB RAM).

## Prolog (plunit)

Command: `swipl tests/prolog/run_tests.pl`

| Test file | Covers | Passed | Failed |
|---|---|---|---|
| `policy.plt` | D1, E4, E5: loading and validation | 31 | 0 |
| `access.plt` | D2, D3, E1–E3: inheritance, deny precedence, time windows, justification, query modes | 22 | 0 |
| `sod.plt` | D4: separation of duty, brief scenario 2 | 4 | 0 |
| `anomaly.plt` | D5: cycles, unused roles, permissions granted to nobody, users above their manager | 14 | 0 |
| `whatif.plt` | D6, D7: what-if analysis, sensitive-action report | 7 | 0 |
| `crosscheck.plt` | E8: the 50 shared queries | 50 | 0 |
| **Total** | | **128** | **0** |

## Java

Command: `scripts/rbac.sh test` (Linux) or `scripts\rbac.ps1 test` (Windows). Add `-v` to list every test.

| Section | Passed | Failed |
|---|---|---|
| Brief scenarios | 2 | 0 |
| Policy validation | 15 | 0 |
| Inheritance cycles | 4 | 0 |
| Other anomalies | 10 | 0 |
| Access rules | 9 | 0 |
| Command line | 4 | 0 |
| Shared queries (E8) | 50 | 0 |
| **Total** | **94** | **0** |

## Prolog and Java agree (E8)

| Check | Result |
|---|---|
| 50 shared queries on `samples/faculty.csv` (`tests/crosscheck/queries.csv`) | 50/50 identical in both |
| Validation messages on 33 edge-case policy files (2026-12-23, not rerun) | identical |
| Justifications for 2,000 queries on the 5,000-user policy (2026-12-23, not rerun) | 2,000/2,000 identical |
| `anomalies`, `who-can` and `can` on 105 small random policies, also against a brute-force check (2026-12-27; script not committed) | 315/315 agree |
| `anomalies` on the 5,000-user policy (2026-12-27) | identical output |
| Validation, `sod`, `anomalies`, `who-can` on `samples/faculty.csv` | identical output |

## Performance (E10)

Policy: `samples/large.csv` from `tests/performance/generate.pl` (5,000 users, 200 roles, 600
permissions, 100 denies). Same 200 access queries in both systems; both allowed 23 of them.

| | Prolog | Java |
|---|---|---|
| Load and validate | 609–766 ms | 380–417 ms |
| Access query, median | below timer resolution (about 16 ms) | 0.12 ms |
| Access query, slowest | 15.6 ms | 4.6–8.3 ms |
| who-can over all 5,000 users | 31–47 ms | 12–15 ms |
| `anomalies`, whole policy, including start-up | 10.7 s | 2.6–2.9 s |
| Every single query under 100 ms | yes | yes |

Timings vary by machine; rerun on the department's reference machine for the report.

## Linux verification rerun (2026-12-30)

Environment: Kali Linux (kernel 6.16.8+kali-amd64), AMD Ryzen 5 PRO 3500U (8 logical cores), 13 GiB RAM,
SWI-Prolog 9.2.9, OpenJDK 21.0.9-ea.

| Check | Result |
|---|---|
| `swipl tests/prolog/run_tests.pl` | 79 top-level + 49 sub-tests = **128 passed, 0 failed** (0.11–0.13 s CPU) |
| `bash scripts/rbac.sh test` | **94 passed, 0 failed** |
| CLI output and exit codes for `validate`, `can`, `who-can`, `sod`, `anomalies` on `scenarios.csv`, `faculty.csv` and `invalid.csv` | identical in Prolog and Java (diff checked) |
| `anomalies` on generated `samples/large.csv` | 4,918 lines, identical in both (both report the same duplicate-permission warning on line 15725) |
| Interactive `swipl src/prolog/main.pl` | enters the SWI-Prolog prompt; README queries (`load_policy`, `can_at`, `decision`/`explanation`, `sod_violations`) verified |
| Benchmark answers | both allow 23 of the 200 queries; `who-can read res_5_x 10` returns the same 933 users |

Performance rerun on the same generated 5,000-user / 200-role policy (ranges over three warm runs;
`anomalies` is one run each):

| Operation | Prolog (Linux) | Java (Linux) |
|---|---|---|
| Load and validate | 381–404 ms | 208–212 ms |
| 200 access queries: median | 0.15–0.17 ms | 0.04–0.05 ms |
| 200 access queries: slowest | 11.68–12.87 ms | 0.54–0.70 ms |
| `who-can` over all 5,000 users | 33.25–38.66 ms | 6.72–14.90 ms |
| `anomalies`, whole policy, including startup | 6,456 ms | 1,188 ms |
| Every single query under 100 ms | yes | yes |

The first Linux run immediately after generating the file was colder (Prolog load 741 ms, slowest query
27.69 ms, `who-can` 82.69 ms); the table reports steady-state runs. The detailed report is
`report/report.pdf` (Section 5) with source in `report/report.html` and figures in `report/figures/`.
