/*  plunit tests for src/prolog/sod.pl (brief D4, E9). */

:- use_module('../../src/prolog/policy').
:- use_module('../../src/prolog/sod').

:- begin_tests(sod).

load_text(Text) :-
    tmp_file_stream(text, File, S), write(S, Text), close(S),
    load_policy(File), delete_file(File).

test(scenario_2_kojo) :-
    load_policy('samples/scenarios.csv'),
    sod_violations(Vs),
    assertion(Vs == [violation(kojo, exam_officer, student)]),
    Vs = [V], sod_message(V, M),
    assertion(M == "kojo holds exam_officer and student (mutually exclusive)").

test(violation_through_inheritance) :-
    load_text("user,u\nrole,boss\nrole,payer\nrole,approver\ninherits,boss,approver\n
assign,u,boss\nassign,u,payer\nsod,payer,approver\n"),
    sod_violation(u, payer, approver).

test(no_violation) :-
    load_text("user,u\nrole,payer\nrole,approver\nassign,u,payer\nsod,payer,approver\n"),
    sod_violations([]).

test(faculty_policy) :-
    load_policy('samples/faculty.csv'),
    sod_violations(Vs),
    assertion(Vs == [violation(efua, finance_officer, auditor)]).

:- end_tests(sod).
