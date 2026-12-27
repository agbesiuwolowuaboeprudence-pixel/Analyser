/*  plunit tests for src/prolog/anomaly.pl (brief D5, E9). */

:- use_module('../../src/prolog/policy').
:- use_module('../../src/prolog/anomaly').

:- begin_tests(anomaly).

load_text(Text) :-
    tmp_file_stream(text, File, S), write(S, Text), close(S),
    load_policy(File), delete_file(File).

messages(Ms) :-
    anomalies(Fs),
    maplist(anomaly_message, Fs, Ms).

test(two_role_cycle_reported_once_with_path) :-
    load_text("user,u\nrole,a\nrole,b\ninherits,a,b\ninherits,b,a\nassign,u,a\n"),
    findall(P, inheritance_cycle(P), Ps),
    assertion(Ps == [[a, b, a]]).

test(three_role_cycle) :-
    load_text("user,u\nrole,a\nrole,b\nrole,c\ninherits,a,b\ninherits,b,c\ninherits,c,a\nassign,u,a\n"),
    findall(P, inheritance_cycle(P), Ps),
    assertion(Ps == [[a, b, c, a]]).

test(self_loop) :-
    load_text("user,u\nrole,a\ninherits,a,a\nassign,u,a\n"),
    findall(P, inheritance_cycle(P), Ps),
    assertion(Ps == [[a, a]]).

test(unused_role_inside_hierarchy) :-
    load_text("user,u\nrole,r\nrole,senior\nrole,junior\ninherits,senior,junior\nassign,u,r\n"),
    findall(R, unused_role(R), Rs),
    assertion(Rs == [senior, junior]).

test(permission_on_unheld_role_granted_to_nobody) :-
    load_text("user,u\nrole,r\nrole,r2\nassign,u,r\npermission,r,read,doc\npermission,r2,write,doc\n"),
    findall(P, granted_to_nobody(P), Ps),
    assertion(Ps == [permission(r2, write, doc, none, none)]).

test(permission_denied_to_every_holder_granted_to_nobody) :-
    load_text("user,u\nrole,r\nassign,u,r\npermission,r,read,doc\ndeny,r,read,*\n"),
    granted_to_nobody(permission(r, read, doc, none, none)).

test(user_above_manager) :-
    load_text("user,boss\nuser,u,boss\nrole,r1\nrole,r2\nassign,u,r1\nassign,boss,r2\n
permission,r1,read,doc\npermission,r2,write,doc\n"),
    above_manager(u, boss, Extra),
    assertion(Extra == ['read(doc)']).

%   u (role e) works for boss (role m).
extra(Text, Extra) :-
    string_concat("user,boss\nuser,u,boss\nrole,m\nrole,e\nassign,boss,m\nassign,u,e\n", Text, All),
    load_text(All),
    policy_valid,
    ( above_manager(u, boss, Extra) -> true ; Extra = [] ).

test(manager_with_a_wider_pattern) :-
    extra("permission,m,read,grades_*\npermission,e,read,grades_csm\n", X),
    assertion(X == []).

test(all_day_exceeds_a_timed_manager) :-
    extra("permission,m,write,doc,8,17\npermission,e,write,doc\n", X),
    assertion(X == ['write(doc)']).

test(two_manager_windows_together_cover) :-
    extra("permission,m,write,doc,8,12\npermission,m,write,doc,12,17\npermission,e,write,doc,9,16\n", X),
    assertion(X == []).

test(partial_deny_on_the_manager_only) :-
    extra("permission,m,read,grades_*\npermission,e,read,grades_*\ndeny,m,read,grades_secret_*\n", X),
    assertion(X == ['read(grades_*)']).

test(partial_deny_on_both) :-
    extra("permission,m,read,grades_*\npermission,e,read,grades_*\ndeny,m,read,grades_secret_*\ndeny,u,read,grades_secret_*\n", X),
    assertion(X == []).

test(scenarios_have_no_anomalies) :-
    load_policy('samples/scenarios.csv'),
    anomalies([]).

test(faculty_findings_match_java) :-
    load_policy('samples/faculty.csv'),
    messages(Ms),
    assertion(Ms == [
        "Role 'guest' is not held by any user.",
        "Permission read(public_*) of role 'guest' is granted to nobody.",
        "User 'efua' has privileges their manager 'dzifa' lacks: read(payments_*)",
        "User 'kekeli' has privileges their manager 'yaw' lacks: manage(accounts_*), read(logs_*)"
    ]).

:- end_tests(anomaly).
