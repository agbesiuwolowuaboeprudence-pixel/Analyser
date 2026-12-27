/*  policy.pl -- load and validate an RBAC policy file (Project 36)

    A policy file has one fact per line, e.g. "assign,ama,hod_csm"; the format is
    described in docs/policy-format.md. load_policy/1 turns the valid lines into the
    facts exported below and records every problem as an issue with its line number.
    Requirements covered: D1 (load the policy), E4 (documented format), E5 (validation).

    Loading is done in two passes, so facts may appear in any order:
      1. parse every line into line(Number, Type, Values) or issue(Level, Number, Message);
         this pass is pure and asserts nothing;
      2. check and assert the parsed lines one fact type at a time.
*/

:- module(policy,
          [ load_policy/1,          % +File
            policy_issue/3,         % ?Level, ?Line, ?Message
            policy_valid/0,
            user/1,                 % ?User
            manager/2,              % ?User, ?Manager
            role/1,                 % ?Role
            inherits/2,             % ?SeniorRole, ?JuniorRole
            assign/2,               % ?User, ?Role
            permission/5,           % ?Role, ?Action, ?Resource, ?FromHour, ?ToHour
            deny/3,                 % ?UserOrRole, ?Action, ?Resource
            sod/2,                  % ?RoleA, ?RoleB
            sensitive/2             % ?Action, ?Resource
          ]).

:- use_module(library(csv)).
:- use_module(library(lists)).
:- use_module(library(apply)).

:- dynamic
    user/1, manager/2, role/1, inherits/2, assign/2,
    permission/5, deny/3, sod/2, sensitive/2,
    issue_/3.

%!  fact_values(?Type, ?Min, ?Max) is nondet.
%
%   How many values may follow each fact type on a line, in processing order.

fact_values(user,       1, 2).
fact_values(role,       1, 1).
fact_values(inherits,   2, 2).
fact_values(assign,     2, 2).
fact_values(permission, 3, 5).
fact_values(deny,       3, 3).
fact_values(sod,        2, 2).
fact_values(sensitive,  2, 2).

% ----------------------------------------------------------------- public API

%!  load_policy(+File) is det.
%
%   Removes any policy loaded before, reads File, and asserts its valid facts.
%   Never throws: a missing or unreadable file becomes an error issue on line 0.

load_policy(File) :-
    clear_policy,
    (   catch(read_file_to_string(File, Text, []), _, fail)
    ->  split_string(Text, "\n", "\r", Lines),
        findall(R, (nth1(N, Lines, Line), parse_line(N, Line, R)), Parsed),
        process(Parsed)
    ;   exists_file(File)
    ->  format(string(M), "Cannot read policy file: ~w", [File]),
        add_issue(error, 0, M)
    ;   format(string(M), "Policy file not found: ~w", [File]),
        add_issue(error, 0, M)
    ).

%!  policy_issue(?Level, ?Line, ?Message) is nondet.
%
%   A problem found by the last load_policy/1: Level is error or warning, Line the
%   line number (0 for the whole file), Message a string. Solutions come in line order.

policy_issue(Level, Line, Message) :-
    findall(N-(L-M), issue_(L, N, M), Pairs),
    keysort(Pairs, Sorted),                 % keysort is stable: same-line issues keep their order
    member(Line-(Level-Message), Sorted).

%!  policy_valid is semidet.
%
%   True when the last load_policy/1 found no errors (warnings are allowed).

policy_valid :-
    \+ issue_(error, _, _).

% ---------------------------------------------------------- pass 1: parsing

clear_policy :-
    abolish_all_tables,                     % access.pl tables role closures over these facts
    retractall(user(_)), retractall(manager(_, _)), retractall(role(_)),
    retractall(inherits(_, _)), retractall(assign(_, _)),
    retractall(permission(_, _, _, _, _)), retractall(deny(_, _, _)),
    retractall(sod(_, _)), retractall(sensitive(_, _)),
    retractall(issue_(_, _, _)).

%!  parse_line(+N, +Line, -Result) is semidet.
%
%   Result is line(N, Type, Values) for a well-formed line, or issue(error, N, Message)
%   for a malformed one. Fails for blank lines and # comments, which are skipped.

parse_line(N, Line0, Result) :-
    strip_bom(N, Line0, Line),
    split_string(Line, "", " \t", [Trimmed]),
    Trimmed \== "",
    \+ string_concat("#", _, Trimmed),
    string_codes(Trimmed, Codes),
    (   phrase(csv([Row], [convert(false), strip(true)]), Codes)
    ->  Row =.. [row, TypeIn | Values],
        check_shape(N, TypeIn, Values, Result)
    ;   Result = issue(error, N, "Unclosed quote.")
    ).

strip_bom(1, Line0, Line) :-
    string_concat("\uFEFF", Line, Line0), !.
strip_bom(_, Line, Line).

check_shape(N, TypeIn, Values, Result) :-
    downcase_atom(TypeIn, Type),
    (   fact_values(Type, Min, Max)
    ->  length(Values, Count),
        (   between(Min, Max, Count)
        ->  Result = line(N, Type, Values)
        ;   ( Min =:= Max -> Need = Min ; format(string(Need), "~w to ~w", [Min, Max]) ),
            format(string(M), "'~w' needs ~w values but has ~w.", [Type, Need, Count]),
            Result = issue(error, N, M)
        )
    ;   findall(T, fact_values(T, _, _), Types),
        atomic_list_concat(Types, ', ', TypeList),
        format(string(M), "Unknown fact type '~w'. Expected one of: ~w.", [TypeIn, TypeList]),
        Result = issue(error, N, M)
    ).

% ------------------------------------------------ pass 2: checking and asserting

process(Parsed) :-
    forall(member(issue(L, N, M), Parsed), add_issue(L, N, M)),
    forall(fact_values(Type, _, _), process_type(Type, Parsed)).

%!  process_type(+Type, +Parsed) is det.
%
%   Checks and asserts every parsed line of one fact type, in file order.

process_type(user, Parsed) :- !,
    findall(N-Vs, member(line(N, user, Vs), Parsed), Lines),
    add_users(Lines, WithManager),
    % Managers are checked once every user is known, so line order does not matter.
    forall(member(N-U-M, WithManager), add_manager(N, U, M)).
process_type(Type, Parsed) :-
    forall(member(line(N, Type, Vs), Parsed), add_line(Type, N, Vs)).

add_users([], []).
add_users([N-[U|Rest] | Lines], WithManager) :-
    (   non_empty(N, user, U)
    ->  (   user(U)
        ->  warn_duplicate(N, user(U)), WithManager = More
        ;   assertz(user(U)),
            (   Rest = [M], M \== ''
            ->  WithManager = [N-U-M | More]
            ;   WithManager = More
            )
        )
    ;   WithManager = More
    ),
    add_users(Lines, More).

add_manager(N, U, U) :- !,
    report(N, "User '~w' cannot be their own manager.", [U]).
add_manager(N, U, M) :-
    (   user(M)
    ->  assertz(manager(U, M))
    ;   report(N, "Manager '~w' of user '~w' is not a defined user.", [M, U])
    ).

%!  add_line(+Type, +N, +Values) is det.
%
%   Asserts the fact for one line when it is valid; otherwise the checks in
%   valid_fact/4 have already recorded why. A duplicate is a warning.

add_line(Type, N, Values) :-
    (   valid_fact(Type, N, Values, Fact)
    ->  (   duplicate(Fact)
        ->  warn_duplicate(N, Fact)
        ;   assertz(Fact)
        )
    ;   true
    ).

%!  valid_fact(+Type, +N, +Values, -Fact) is semidet.
%
%   Succeeds with the fact to assert when the line is valid. When it is not, it
%   records one error (two for an assign whose user and role are both undefined) and fails.

valid_fact(role, N, [R], role(R)) :-
    non_empty(N, role, R).
valid_fact(inherits, N, [S, J], inherits(S, J)) :-
    known_role(N, S),
    known_role(N, J).
valid_fact(assign, N, [U, R], assign(U, R)) :-
    non_empty(N, user, U),
    non_empty(N, role, R),
    defined(N, user(U), "Undefined user '~w' in assignment.", [U], UserOk),
    defined(N, role(R), "Undefined role '~w' in assignment of user '~w'.", [R, U], RoleOk),
    UserOk == true,
    RoleOk == true.
valid_fact(permission, N, [R, A, Res | Hours], permission(R, A, Res, From, To)) :-
    known_role(N, R),
    non_empty(N, action, A),
    non_empty(N, resource, Res),
    hours(N, Hours, From, To).
valid_fact(deny, N, [S, A, Res], deny(S, A, Res)) :-
    non_empty(N, subject, S),
    non_empty(N, action, A),
    non_empty(N, resource, Res),
    (   user(S), role(S)
    ->  report(N, "Deny subject '~w' is both a user and a role; rename one of them.", [S]),
        fail
    ;   ( user(S) ; role(S) )
    ->  true
    ;   report(N, "Deny subject '~w' is neither a defined user nor a defined role.", [S]),
        fail
    ).
valid_fact(sod, N, [A, B], sod(A, B)) :-
    known_role(N, A),
    known_role(N, B),
    (   A == B
    ->  report(N, "A role cannot be mutually exclusive with itself ('~w').", [A]),
        fail
    ;   true
    ).
valid_fact(sensitive, N, [A, Res], sensitive(A, Res)) :-
    non_empty(N, action, A),
    non_empty(N, resource, Res).

%!  hours(+N, +HourValues, -From, -To) is semidet.
%
%   No hour values means all day (none, none). Otherwise both hours must be whole
%   numbers in range and different. Both hours are checked, so both can be reported.

hours(_, [], none, none) :- !.
hours(N, [_], _, _) :- !,
    report(N, "Give both from_hour and to_hour, or neither.", []),
    fail.
hours(N, [F0, T0], From, To) :-
    hour(N, from_hour, F0, 23, FromOk, From),
    hour(N, to_hour, T0, 24, ToOk, To),
    FromOk == true,
    ToOk == true,
    (   From =:= To
    ->  report(N, "from_hour and to_hour are both ~w; leave both out for all day.", [From]),
        fail
    ;   true
    ).

hour(N, Name, Value, Max, Ok, Hour) :-
    atom_codes(Value, Codes),
    (   Codes \== [],
        forall(member(C, Codes), code_type(C, digit)),
        number_codes(Hour, Codes),
        Hour =< Max
    ->  Ok = true
    ;   report(N, "The ~w must be a whole hour from 0 to ~w, found '~w'.", [Name, Max, Value]),
        Ok = false
    ).

% -------------------------------------------------------------------- helpers

non_empty(N, What, Value) :-
    (   Value == ''
    ->  report(N, "The ~w is empty.", [What]),
        fail
    ;   true
    ).

known_role(N, R) :-
    non_empty(N, role, R),
    (   role(R)
    ->  true
    ;   report(N, "Undefined role '~w'.", [R]),
        fail
    ).

%   defined(+N, +Goal, +Format, +Args, -Ok): Ok is true when Goal holds; otherwise
%   the error is recorded and Ok is false. Used where two checks must both report.
defined(N, Goal, Format, Args, Ok) :-
    (   call(Goal)
    ->  Ok = true
    ;   report(N, Format, Args),
        Ok = false
    ).

%   A sod pair is the same rule in either order.
duplicate(sod(A, B)) :- !,
    ( sod(A, B) ; sod(B, A) ), !.
duplicate(Fact) :-
    call(Fact), !.

warn_duplicate(N, Fact) :-
    duplicate_text(Fact, Text),
    format(string(M), "Duplicate ~w ignored.", [Text]),
    add_issue(warning, N, M).

duplicate_text(user(U), T)                  :- format(string(T), "user '~w'", [U]).
duplicate_text(role(R), T)                  :- format(string(T), "role '~w'", [R]).
duplicate_text(inherits(S, J), T)           :- format(string(T), "inheritance ~w -> ~w", [S, J]).
duplicate_text(assign(U, R), T)             :- format(string(T), "assignment of '~w' to '~w'", [R, U]).
duplicate_text(permission(R, A, Res, _, _), T) :-
    format(string(T), "permission ~w(~w) for role '~w'", [A, Res, R]).
duplicate_text(deny(S, A, Res), T)          :- format(string(T), "deny(~w, ~w, ~w)", [S, A, Res]).
duplicate_text(sod(A, B), T)                :- format(string(T), "separation-of-duty pair ~w / ~w", [A, B]).
duplicate_text(sensitive(A, Res), T)        :- format(string(T), "sensitive action ~w(~w)", [A, Res]).

report(N, Format, Args) :-
    format(string(M), Format, Args),
    add_issue(error, N, M).

add_issue(Level, N, Message) :-
    assertz(issue_(Level, N, Message)).
