/*  plunit tests for src/prolog/access.pl: inheritance, deny precedence, time of day,
    justification and multi-mode queries (brief E9). */

:- use_module('../../src/prolog/policy').
:- use_module('../../src/prolog/access').

:- begin_tests(access).

scenarios :- load_policy('samples/scenarios.csv').

load_text(Text) :-
    tmp_file_stream(text, File, S), write(S, Text), close(S),
    load_policy(File), delete_file(File).

explain(U, A, R, H, Text) :-
    decision(U, A, R, H, D),
    explanation(D, Text).

% ------------------------------------------------------- brief scenario 1

test(scenario_1_ama_approves_grades_with_justification) :-
    scenarios,
    explain(ama, approve, grades_csm281, 10, T),
    assertion(T == "true, via ama -> hod_csm -> lecturer -> approve(grades_*)").

test(scenario_1_as_a_query) :-
    scenarios,
    can_at(ama, approve, grades_csm281, 10).

% ------------------------------------------------------------ inheritance

test(inherited_two_levels) :-
    scenarios,
    holds(dean, lecturer).

test(no_inheritance_upwards) :-
    scenarios,
    \+ holds(ama, dean).

test(closure_terminates_on_a_cycle) :-
    load_text("user,u\nrole,a\nrole,b\ninherits,a,b\ninherits,b,a\nassign,u,a\npermission,b,read,doc\n"),
    can_at(u, read, doc, 10),
    holds(u, a), holds(u, b).

test(shortest_chain_is_used) :-
    load_text("user,u\nrole,top\nrole,mid\nrole,low\ninherits,top,mid\ninherits,mid,low\ninherits,top,low\n
assign,u,top\npermission,low,read,doc\n"),
    explain(u, read, doc, 10, T),
    assertion(T == "true, via u -> top -> low -> read(doc)").

test(equal_chains_go_to_the_alphabetically_first) :-
    load_text("user,u\nrole,b\nrole,a\nrole,x\ninherits,b,x\ninherits,a,x\nassign,u,b\nassign,u,a\npermission,x,read,doc\n"),
    explain(u, read, doc, 10, T),
    assertion(T == "true, via u -> a -> x -> read(doc)").

test(chain_keeps_a_role_named_like_the_user) :-
    scenarios,
    explain(dean, approve, grades_csm281, 10, T),
    assertion(T == "true, via dean -> dean -> hod_csm -> lecturer -> approve(grades_*)").

% -------------------------------------------------------- deny precedence

test(deny_on_role_beats_allow) :-
    scenarios,
    explain(kojo, approve, grades_csm281, 10, T),
    assertion(T == "false, denied via kojo -> student -> deny(student, approve, grades_*)").

test(deny_on_user_beats_allow) :-
    load_text("user,u\nrole,r\nassign,u,r\npermission,r,read,doc\ndeny,u,read,doc\n"),
    \+ can_at(u, read, doc, 10),
    explain(u, read, doc, 10, T),
    assertion(T == "false, denied via u -> deny(u, read, doc)").

test(deny_on_inherited_role_beats_allow_on_senior_role) :-
    load_text("user,u\nrole,senior\nrole,junior\ninherits,senior,junior\nassign,u,senior\n
permission,senior,read,doc\ndeny,junior,read,doc\n"),
    \+ can_at(u, read, doc, 10).

test(deny_with_wildcard_only_covers_its_prefix) :-
    load_text("user,u\nrole,r\nassign,u,r\npermission,r,read,*\ndeny,r,read,secret_*\n"),
    can_at(u, read, public_page, 10),
    \+ can_at(u, read, secret_plan, 10).

% ------------------------------------------------------------ time of day

test(inside_window) :-
    scenarios,
    can_at(kojo, publish, timetable_l100, 8).

test(end_hour_is_exclusive) :-
    scenarios,
    \+ can_at(kojo, publish, timetable_l100, 17).

test(window_crossing_midnight) :-
    load_text("user,u\nrole,r\nassign,u,r\npermission,r,read,doc,22,6\n"),
    can_at(u, read, doc, 23),
    can_at(u, read, doc, 3),
    \+ can_at(u, read, doc, 12).

% ------------------------------------------------------------ patterns

test(wildcard_matches_prefix_only) :-
    scenarios,
    can_at(ama, read, grades_x, 10),
    \+ can_at(ama, read, exam_grades, 10).

test(no_permission_gives_none) :-
    scenarios,
    decision(efua, approve, grades_x, 10, D),
    assertion(D == deny([efua, student], deny(student, approve, 'grades_*'))),
    decision(dean, fly, kite, 10, D2),
    assertion(D2 == none).

% ------------------------------------------------------------- query modes

test(who_can_approve_grades) :-
    scenarios,
    findall(U, can_at(U, approve, grades_csm281, 10), Us0), sort(Us0, Us),
    assertion(Us == [ama, dean]).

test(what_can_ama_do) :-
    scenarios,
    findall(A-R, can_at(ama, A, R, 10), Pairs0), sort(Pairs0, Pairs),
    assertion(Pairs == [approve-'grades_*', read-'grades_*']).

test(which_actions_on_a_resource) :-
    scenarios,
    findall(A, can_at(ama, A, grades_csm281, 10), As0), sort(As0, As),
    assertion(As == [approve, read]).

test(who_can_is_sorted) :-
    scenarios,
    who_can(approve, grades_csm281, 10, Us),
    assertion(Us == [ama, dean]).

test(unknown_user_cannot) :-
    scenarios,
    \+ can_at(nobody, read, grades_x, 10).

:- end_tests(access).
