# Test results

Latest run: 2026-12-23. SWI-Prolog 9.0.4, OpenJDK 21, Linux x86-64.

## Prolog (plunit)

Command: `swipl tests/prolog/run_tests.pl`

| Test file | Covers | Passed | Failed |
|---|---|---|---|
| `policy.plt` | D1, E4, E5: loading and validation | 29 | 0 |
| `access.plt` | D2, D3, E1–E3: inheritance, deny precedence, time windows, justification, query modes | 21 | 0 |
| `sod.plt` | D4: separation of duty, brief scenario 2 | 4 | 0 |
| `anomaly.plt` | D5: cycles, unused roles, permissions granted to nobody, users above their manager | 9 | 0 |
| `whatif.plt` | D6, D7: what-if analysis, sensitive-action report | 7 | 0 |
| `crosscheck.plt` | E8: the 50 shared queries | 50 | 0 |
| **Total** | | **120** | **0** |

## Java

Command: `scripts/rbac.sh test` (Linux) or `scripts\rbac.ps1 test` (Windows). Add `-v` to list every test.

| Section | Passed | Failed |
|---|---|---|
| Brief scenarios | 2 | 0 |
| Policy validation | 12 | 0 |
| Inheritance cycles | 4 | 0 |
| Other anomalies | 5 | 0 |
| Access rules | 7 | 0 |
| Command line | 4 | 0 |
| Shared queries (E8) | 50 | 0 |
| **Total** | **84** | **0** |

## Prolog and Java agree (E8)

| Check | Result |
|---|---|
| 50 shared queries on `samples/faculty.csv` (`tests/crosscheck/queries.csv`) | 50/50 identical in both |
| Validation messages on 33 edge-case policy files | identical |
| Justifications for 2,000 queries on the 5,000-user policy | 2,000/2,000 identical |
| Validation, `sod`, `anomalies`, `who-can` on `samples/faculty.csv` | identical output |

## Performance (E10)

Policy: `samples/large.csv` from `tests/performance/generate.pl` (5,000 users, 200 roles, 600
permissions, 100 denies). Same 200 access queries in both systems; both allowed 23 of them.

| | Prolog | Java |
|---|---|---|
| Load and validate | 195 ms | 130–150 ms |
| Access query, median | 0.09 ms | 0.02 ms |
| Access query, slowest | 7.4 ms | 4.8 ms |
| who-can over all 5,000 users | 20 ms | 31–45 ms |
| Every single query under 100 ms | yes | yes |

Timings vary by machine; rerun on the department's reference machine for the report.
