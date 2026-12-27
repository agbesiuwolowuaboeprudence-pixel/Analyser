# Test results

Latest run: 2026-12-27. SWI-Prolog 11.0.4, Java 25.0.1, Windows 11 x64.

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
