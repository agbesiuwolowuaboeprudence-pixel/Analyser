/*  plunit tests for src/prolog/policy.pl
    Run from the repository folder:
        swipl -g run_tests -t halt tests/prolog/policy.plt
*/

:- use_module('../../src/prolog/policy').

:- begin_tests(policy).

% ------------------------------------------------------------------ helpers

%   A minimal valid policy: one user with one role that can read one document.
base("user,u1\nrole,r1\nassign,u1,r1\npermission,r1,read,doc\n").

%   load_text(+Text): writes Text to a temporary file and loads it.
load_text(Text) :-
    tmp_file_stream(text, File, Stream),
    write(Stream, Text),
    close(Stream),
    load_policy(File),
    delete_file(File).

%   load_extra(+Extra): loads the base policy followed by Extra (its lines start at 5).
load_extra(Extra) :-
    base(Base),
    string_concat(Base, Extra, Text),
    load_text(Text).

issues(Issues) :-
    findall(L-N-M, policy_issue(L, N, M), Issues).

count(Goal, Count) :-
    aggregate_all(count, Goal, Count).

% ------------------------------------------------------------ sample files

test(scenarios_load_without_issues) :-
    load_policy('samples/scenarios.csv'),
    policy_valid,
    issues([]).

test(scenarios_fact_counts) :-
    load_policy('samples/scenarios.csv'),
    count(user(_), 4), count(role(_), 5), count(inherits(_, _), 2),
    count(assign(_, _), 5), count(permission(_, _, _, _, _), 5),
    count(deny(_, _, _), 1), count(sod(_, _), 1), count(sensitive(_, _), 1).

test(invalid_sample_gives_the_eight_documented_issues) :-
    load_policy('samples/invalid.csv'),
    \+ policy_valid,
    issues(Issues),
    assertion(Issues == [
        error-5-"Manager 'boss' of user 'kojo' is not a defined user.",
        warning-6-"Duplicate user 'dean' ignored.",
        warning-10-"Duplicate role 'lecturer' ignored.",
        error-13-"Undefined role 'exam_offcer' in assignment of user 'kojo'.",
        error-14-"Unknown fact type 'asign'. Expected one of: user, role, inherits, assign, permission, deny, sod, sensitive.",
        error-16-"The from_hour must be a whole hour from 0 to 23, found 'eight'.",
        error-17-"'permission' needs 3 to 5 values but has 2.",
        error-18-"A role cannot be mutually exclusive with itself ('student')."
    ]).

test(user_with_rejected_manager_is_still_a_user) :-
    load_policy('samples/invalid.csv'),
    user(kojo),
    \+ manager(kojo, _).

% ------------------------------------------------------------ stored facts

test(timed_and_all_day_permissions) :-
    load_policy('samples/scenarios.csv'),
    permission(exam_officer, publish, 'timetable_*', 8, 17),
    permission(lecturer, approve, 'grades_*', none, none).

test(managers) :-
    load_policy('samples/scenarios.csv'),
    findall(U-M, manager(U, M), Pairs),
    assertion(Pairs == [ama-dean]).

test(facts_in_any_order) :-
    load_text("assign,u1,r1\npermission,r1,read,doc\nrole,r1\nuser,u1\n"),
    policy_valid,
    assign(u1, r1).

test(comments_blank_lines_and_windows_line_endings) :-
    load_text("# a comment\r\n\r\nuser,u1\r\n   # indented comment\r\nrole,r1\r\nassign,u1,r1\r\n"),
    policy_valid,
    assign(u1, r1).

test(quoted_values_and_spaces) :-
    load_text("user, u1 \nrole,\"r1\"\nassign,u1,r1\n"),
    policy_valid,
    assign(u1, r1).

test(loading_twice_keeps_one_copy) :-
    load_policy('samples/scenarios.csv'),
    load_policy('samples/scenarios.csv'),
    count(user(_), 4),
    issues([]).

% ------------------------------------------------------------------ errors

test(missing_file_is_an_issue_not_an_exception) :-
    load_policy('no/such/file.csv'),
    \+ policy_valid,
    issues([error-0-"Policy file not found: no/such/file.csv"]).

test(unknown_fact_type) :-
    load_extra("asign,u1,r1\n"),
    policy_issue(error, 5, M),
    sub_string(M, 0, _, _, "Unknown fact type 'asign'").

test(wrong_number_of_values) :-
    load_extra("assign,u1,r1,extra\n"),
    issues([error-5-"'assign' needs 2 values but has 3."]).

test(empty_value) :-
    load_extra("assign,,r1\n"),
    issues([error-5-"The user is empty."]).

test(undefined_role_in_assignment_is_not_asserted) :-
    load_extra("assign,u1,ghost\n"),
    issues([error-5-"Undefined role 'ghost' in assignment of user 'u1'."]),
    \+ assign(u1, ghost).

test(undefined_user_and_role_in_one_assignment_gives_two_errors) :-
    load_extra("assign,nobody,ghost\n"),
    issues([error-5-"Undefined user 'nobody' in assignment.",
            error-5-"Undefined role 'ghost' in assignment of user 'nobody'."]).

test(own_manager) :-
    load_extra("user,u2,u2\n"),
    issues([error-5-"User 'u2' cannot be their own manager."]).

test(manager_defined_on_a_later_line) :-
    load_text("user,u1,boss\nuser,boss\n"),
    policy_valid,
    manager(u1, boss).

test(bad_hours) :-
    load_extra("permission,r1,write,doc,25,x\n"),
    issues([error-5-"The from_hour must be a whole hour from 0 to 23, found '25'.",
            error-5-"The to_hour must be a whole hour from 0 to 24, found 'x'."]).

test(only_one_hour) :-
    load_extra("permission,r1,write,doc,8\n"),
    issues([error-5-"Give both from_hour and to_hour, or neither."]).

test(equal_hours) :-
    load_extra("permission,r1,write,doc,8,8\n"),
    issues([error-5-"from_hour and to_hour are both 8; leave both out for all day."]).

test(midnight_window_is_allowed) :-
    load_extra("permission,r1,write,doc,22,6\n"),
    policy_valid,
    permission(r1, write, doc, 22, 6).

test(deny_subject_must_be_user_or_role) :-
    load_extra("deny,ghost,read,doc\n"),
    issues([error-5-"Deny subject 'ghost' is neither a defined user nor a defined role."]).

test(deny_subject_that_is_both_user_and_role) :-
    load_extra("role,u1\ndeny,u1,read,doc\n"),
    issues([error-6-"Deny subject 'u1' is both a user and a role; rename one of them."]).

test(signed_hour) :-
    load_extra("permission,r1,write,doc,+8,17\n"),
    issues([error-5-"The from_hour must be a whole hour from 0 to 23, found '+8'."]).

test(sod_with_undefined_role) :-
    load_extra("sod,r1,ghost\n"),
    issues([error-5-"Undefined role 'ghost'."]).

test(unclosed_quote) :-
    load_extra("role,\"r2\n"),
    issues([error-5-"Unclosed quote."]).

% -------------------------------------------------------------- duplicates

test(duplicate_role_is_a_warning_and_kept_once) :-
    load_extra("role,r1\n"),
    policy_valid,
    issues([warning-5-"Duplicate role 'r1' ignored."]),
    count(role(r1), 1).

test(duplicate_assignment) :-
    load_extra("assign,u1,r1\n"),
    issues([warning-5-"Duplicate assignment of 'r1' to 'u1' ignored."]).

test(sod_in_both_orders_is_one_fact) :-
    load_extra("role,r2\nsod,r1,r2\nsod,r2,r1\n"),
    issues([warning-7-"Duplicate separation-of-duty pair r2 / r1 ignored."]),
    count(sod(_, _), 1).

test(same_permission_with_different_hours_is_not_a_duplicate) :-
    load_extra("permission,r1,read,doc,8,17\n"),
    policy_valid,
    count(permission(r1, read, doc, _, _), 2).

:- end_tests(policy).
