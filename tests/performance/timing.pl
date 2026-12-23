/*  Times the Prolog system on the large policy (brief E10: any single query under 100 ms).
    From the repository folder, after generating the policy:
        swipl tests/performance/timing.pl samples/large.csv
    The 200 queries are the same as in the Java benchmark (rbac.Benchmark), and both print
    how many were allowed, so the two systems can be compared at scale too. */

:- use_module('../../src/prolog/policy').
:- use_module('../../src/prolog/access').
:- use_module(library(lists)).
:- use_module(library(apply)).

:- initialization(main, main).

actions([read, write, approve, delete, publish]).

%   query(+I, -User, -Action, -Resource, -Hour): query I of 200, the same formula as in Java.
query(I, U, A, R, H) :-
    actions(As),
    UI is (I * 37) mod 5000 + 1, format(atom(U), "u~w", [UI]),
    AI is I mod 5, nth0(AI, As, A),
    RI is (I * 13) mod 30, format(atom(R), "res_~w_x", [RI]),
    H is (I * 7) mod 24.

main :-
    current_prolog_flag(argv, Argv),
    ( Argv = [File | _] -> true ; File = 'samples/large.csv' ),
    statistics(cputime, T0),
    load_policy(File),
    statistics(cputime, T1),
    (   policy_valid -> true ; format("The policy has errors.~n"), halt(2) ),
    aggregate_all(count, user(_), NU), aggregate_all(count, role(_), NR),
    Load is round((T1 - T0) * 1000),
    format("Loaded ~w users and ~w roles in ~w ms~n", [NU, NR, Load]),
    findall(Ms-Allowed,
            ( between(1, 200, I),
              query(I, U, A, R, H),
              statistics(cputime, S0),
              decision(U, A, R, H, D),
              statistics(cputime, S1),
              Ms is (S1 - S0) * 1000,
              ( D = allow(_, _) -> Allowed = 1 ; Allowed = 0 ) ),
            Results),
    pairs_keys_values(Results, Times, Flags),
    sum_list(Flags, NAllowed),
    msort(Times, Sorted),
    nth1(100, Sorted, Median),
    last(Sorted, Max),
    format("200 access queries: median ~2f ms, slowest ~2f ms, allowed ~w~n", [Median, Max, NAllowed]),
    statistics(cputime, W0),
    who_can(read, res_5_x, 10, Who),
    statistics(cputime, W1),
    length(Who, NW),
    WMs is (W1 - W0) * 1000,
    format("who-can read res_5_x (all ~w users): ~2f ms, ~w users~n", [NU, WMs, NW]),
    (   Max < 100
    ->  format("PASS: every single query took under 100 ms~n"), halt(0)
    ;   format("FAIL: a query took ~2f ms~n", [Max]), halt(1)
    ).
