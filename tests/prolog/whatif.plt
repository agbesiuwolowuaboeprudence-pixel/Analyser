/*  plunit tests for src/prolog/whatif.pl (brief D6, D7, E9). */

:- use_module('../../src/prolog/policy').
:- use_module('../../src/prolog/access').
:- use_module('../../src/prolog/whatif').

:- begin_tests(whatif).

test(removing_an_assignment_loses_access) :-
    load_policy('samples/scenarios.csv'),
    whatif(remove(ama, hod_csm), approve, grades_x, 10, Gained, Lost),
    assertion(Gained == []),
    assertion(Lost == [ama]).

test(adding_an_assignment_gains_access) :-
    load_policy('samples/scenarios.csv'),
    whatif(add(efua, dean), read, grades_x, 10, Gained, Lost),
    assertion(Gained == [efua]),
    assertion(Lost == []).

test(deny_still_wins_after_adding) :-
    load_policy('samples/scenarios.csv'),
    whatif(add(efua, lecturer), approve, grades_x, 10, Gained, _),
    assertion(Gained == []).

test(policy_is_restored_afterwards) :-
    load_policy('samples/scenarios.csv'),
    whatif(remove(ama, hod_csm), approve, grades_x, 10, _, _),
    assign(ama, hod_csm),
    can_at(ama, approve, grades_x, 10),
    whatif(add(efua, dean), read, grades_x, 10, _, _),
    \+ assign(efua, dean),
    \+ can_at(efua, read, grades_x, 10).

test(impossible_changes_are_explained) :-
    load_policy('samples/scenarios.csv'),
    whatif_check(add(nobody, dean), P1),
    assertion(P1 == "Unknown user 'nobody'."),
    whatif_check(remove(efua, dean), P2),
    assertion(P2 == "User 'efua' does not have role 'dean' directly."),
    \+ whatif(add(ama, hod_csm), approve, grades_x, 10, _, _).

test(sensitive_report_scenarios) :-
    load_policy('samples/scenarios.csv'),
    sensitive_report(Rows),
    assertion(Rows == [sensitive(approve, 'grades_*', [ama, dean])]).

test(sensitive_report_faculty) :-
    load_policy('samples/faculty.csv'),
    sensitive_report(Rows),
    assertion(Rows == [
        sensitive(approve, 'grades_*', [abena, akosua, akua, ama, efo, esi, kofi, kwame, nana, yaw]),
        sensitive(publish, 'results_*', [adjoa]),
        sensitive(approve, 'payments_*', [dzifa, efua]),
        sensitive(manage, 'accounts_*', [kekeli])
    ]).

:- end_tests(whatif).
