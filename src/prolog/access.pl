/*  access.pl -- access decisions with justification (Project 36)

    Requirements covered: D2 (can/3 with inherited roles, deny overrides allow, time of day),
    D3 (justification: the chain of assignments and inheritance used), E1 (recursive rules,
    negation as failure, proof terms), E2 (transitive closure with tabling), E3 (queries in
    any argument mode, e.g. "who can delete grades?").

    Rules, shared with the Java checker (docs/policy-format.md):
      - a user holds every role assigned to them plus every role those roles inherit;
      - a deny on the user, or on any role they hold, beats every allow;
      - a timed permission applies from FromHour (inclusive) to ToHour (exclusive);
      - the justification is the shortest chain of roles; ties go to the alphabetically
        first chain, and then to the first matching fact in the file.
*/

:- module(access,
          [ can/3,                  % ?User, ?Action, ?Resource          (current hour)
            can_at/4,               % ?User, ?Action, ?Resource, +Hour
            decision/5,             % +User, +Action, +Resource, +Hour, -Decision
            explanation/2,          % +Decision, -String
            holds/2,                % ?User, ?Role
            reaches/2,              % ?SeniorRole, ?JuniorRole
            role_chain/3,           % +User, +Role, -Chain
            who_can/4,              % +Action, +Resource, +Hour, -Users
            receives/2,             % +User, ?PermissionFact
            privileges/2,           % +User, -Labels
            exceeds/3,              % +User, +PermissionFact, +OtherUser
            matches/2,              % +Pattern, +Resource
            covers/2,               % +OuterPattern, +InnerPattern
            overlaps/2,             % +Pattern1, +Pattern2
            in_window/3,            % +FromHour, +ToHour, +Hour
            current_hour/1          % -Hour
          ]).

:- use_module(policy).
:- use_module(library(lists)).
:- use_module(library(apply)).
:- use_module(library(ordsets)).
:- use_module(library(solution_sequences)).

% ------------------------------------------------------------ role closure

%!  reaches(?Senior, ?Junior) is nondet.
%
%   Junior is below Senior in the hierarchy (transitive closure of inherits/2).
%   Tabling makes this terminate on cyclic hierarchies and computes each closure once.

:- table reaches/2.

reaches(S, J) :- inherits(S, J).
reaches(S, J) :- inherits(S, X), reaches(X, J).

%!  holds(?User, ?Role) is nondet.
%
%   User holds Role directly or through inheritance. Tabled, so each answer comes once.

:- table holds/2.

holds(U, R) :- assign(U, R).
holds(U, R) :- assign(U, R0), reaches(R0, R).

%!  role_chain(+User, +Role, -Chain) is semidet.
%
%   Chain is the shortest chain from User to Role, e.g. [ama, hod_csm, lecturer]; ties go
%   to the alphabetically first chain. Breadth-first search with children taken in
%   alphabetical order gives exactly that chain, and it matches the Java RoleGraph.

role_chain(U, Role, [U | Path]) :-
    holds(U, Role), !,
    findall(R, assign(U, R), Rs0),
    sort(Rs0, Rs),
    findall(R-[R], member(R, Rs), Queue),
    bfs(Queue, Rs, Role, Path).

bfs([Node-Rev | _], _, Node, Path) :- !,
    reverse(Rev, Path).
bfs([Node-Rev | Queue], Seen, Target, Path) :-
    findall(J, inherits(Node, J), Js0),
    sort(Js0, Js),
    ord_subtract(Js, Seen, New),
    ord_union(Seen, New, Seen1),
    findall(J-[J | Rev], member(J, New), Next),
    append(Queue, Next, Queue1),
    bfs(Queue1, Seen1, Target, Path).

% --------------------------------------------------------- resource patterns

%!  matches(+Pattern, +Resource) is semidet.
%
%   'grades_*' matches grades_csm281; '*' matches everything; otherwise equal.

matches(Pattern, Resource) :-
    (   atom_concat(Prefix, '*', Pattern)
    ->  atom_concat(Prefix, _, Resource)
    ;   Pattern == Resource
    ).

%!  covers(+Outer, +Inner) is semidet.
%
%   Every resource Inner can match is also matched by Outer.

covers(Outer, Inner) :-
    (   atom_concat(Prefix, '*', Outer)
    ->  ( atom_concat(Fixed, '*', Inner) -> true ; Fixed = Inner ),
        atom_concat(Prefix, _, Fixed)
    ;   Outer == Inner
    ).

%!  overlaps(+P1, +P2) is semidet.
%
%   Some resource is matched by both patterns.

overlaps(P1, P2) :-
    (   atom_concat(A, '*', P1), atom_concat(B, '*', P2)
    ->  ( atom_concat(A, _, B) -> true ; atom_concat(B, _, A) )
    ;   atom_concat(_, '*', P1)
    ->  matches(P1, P2)
    ;   atom_concat(_, '*', P2)
    ->  matches(P2, P1)
    ;   P1 == P2
    ).

%!  in_window(+From, +To, +Hour) is semidet.
%
%   none, none means all day; a window such as 22 to 6 crosses midnight.

in_window(none, none, _) :- !.
in_window(From, To, Hour) :-
    (   From < To
    ->  Hour >= From, Hour < To
    ;   ( Hour >= From ; Hour < To )
    ), !.

current_hour(Hour) :-
    get_time(Now),
    stamp_date_time(Now, date(_, _, _, Hour, _, _, _, _, _), local).

% ----------------------------------------------------------------- decisions

%!  decision(+User, +Action, +Resource, +Hour, -Decision) is det.
%
%   Decision is a proof term:
%     deny(Chain, deny(S, A, P))                 a deny applies (it beats every allow)
%     allow(Chain, permission(R, A, P, F, T))    a permission applies
%     none                                       nothing applies
%   Among several candidates the shortest chain wins, then the first fact in the file.

decision(U, A, Res, Hour, Decision) :-
    findall(Len-deny(Chain, deny(S, A, P)),
            ( deny(S, A, P), matches(P, Res),
              deny_chain(U, S, Chain), length(Chain, Len) ),
            Denies),
    (   Denies \== []
    ->  keysort(Denies, [_-Decision | _])
    ;   findall(Len-allow(Chain, permission(R, A, P, F, T)),
                ( permission(R, A, P, F, T), matches(P, Res), in_window(F, T, Hour),
                  role_chain(U, R, Chain), length(Chain, Len) ),
                Allows),
        (   Allows \== []
        ->  keysort(Allows, [_-Decision | _])    % keysort is stable: ties keep file order
        ;   Decision = none
        )
    ).

deny_chain(U, U, [U]) :- !.
deny_chain(U, Role, Chain) :-
    role_chain(U, Role, Chain).

%!  explanation(+Decision, -Text) is det.
%
%   The justification in the brief's format, e.g.
%   "true, via ama -> hod_csm -> lecturer -> approve(grades_*)".

explanation(allow(Chain, permission(_, A, P, _, _)), Text) :-
    via(Chain, A, P, Via),
    format(string(Text), "true, via ~w", [Via]).
explanation(deny(Chain, deny(S, A, P)), Text) :-
    atomic_list_concat(Chain, ' -> ', C),
    format(string(Text), "false, denied via ~w -> deny(~w, ~w, ~w)", [C, S, A, P]).
explanation(none, "false, no permission applies").

via(Chain, A, P, Via) :-
    atomic_list_concat(Chain, ' -> ', C),
    format(string(Via), "~w -> ~w(~w)", [C, A, P]).

% ------------------------------------------------------ can/3 in any mode

%!  can(?User, ?Action, ?Resource) is nondet.
%
%   Access at the current hour. Works in every argument mode:
%     can(ama, approve, grades_csm281)   yes/no
%     can(U, delete, grades_csm281)      who can delete these grades?
%     can(ama, A, R)                     what can ama do? (R is then a resource pattern)

can(U, A, Res) :-
    current_hour(Hour),
    can_at(U, A, Res, Hour).

%!  can_at(?User, ?Action, ?Resource, +Hour) is nondet.
%
%   As can/3 at a given hour (0-23). With Resource unbound, the answers are the
%   permission patterns the user receives, less those a deny fully covers.

can_at(U, A, Res, Hour) :-
    (   nonvar(Res)
    ->  distinct(U-A, ( user(U),
                        action_for(A, Res),
                        decision(U, A, Res, Hour, allow(_, _)) ))
    ;   distinct(U-A-Res, ( user(U),
                            holds(U, R),
                            permission(R, A, Res, F, T),
                            in_window(F, T, Hour),
                            \+ denied_pattern(U, A, Res) ))
    ).

action_for(A, Res) :-
    (   nonvar(A)
    ->  true
    ;   distinct(A, ( permission(_, A, P, _, _), matches(P, Res) ))
    ).

denied_pattern(U, A, P) :-
    deny(S, A, DP),
    covers(DP, P),
    ( S == U ; holds(U, S) ), !.

%!  who_can(+Action, +Resource, +Hour, -Users) is det.
%
%   Every user allowed Action on Resource at Hour, sorted. Instead of deciding for each
%   user in turn, it collects the holders of every matching permission and removes those
%   a deny applies to: the same answer as decision/5, much faster on large policies.

who_can(A, Res, Hour, Users) :-
    findall(U, ( permission(R, A, P, F, T), matches(P, Res), in_window(F, T, Hour),
                 holds(U, R) ),
            Candidates0),
    sort(Candidates0, Candidates),
    exclude(denied(A, Res), Candidates, Users).

denied(A, Res, U) :-
    deny(S, A, P),
    matches(P, Res),
    ( S == U ; holds(U, S) ), !.

% ------------------------------------------------------------- privileges

%!  receives(+User, ?Permission) is nondet.
%
%   User holds the permission's role and no deny on the user, or on one of their roles,
%   fully covers it. Time windows are ignored. Permission is a permission/5 term.

receives(U, permission(R, A, P, F, T)) :-
    holds(U, R),                            % roles first: one table per user, not per user and role
    permission(R, A, P, F, T),
    \+ denied_pattern(U, A, P).

%!  privileges(+User, -Labels) is det.
%
%   The sorted action(pattern) labels of the permissions User receives.

privileges(U, Labels) :-
    findall(L, ( receives(U, permission(_, A, P, _, _)), format(atom(L), "~w(~w)", [A, P]) ), Ls),
    sort(Ls, Labels).

%!  exceeds(+User, +Permission, +Other) is semidet.
%
%   Permission, which User receives, gives User access that Other lacks: at some hour of
%   its window no permission of Other covers its resource pattern, or a deny takes part of
%   it away from Other but not from User.

exceeds(_, permission(_, A, P, F, T), Other) :-
    findall(F2-T2, ( holds(Other, R), permission(R, A, Q, F2, T2), covers(Q, P) ), Windows),
    between(0, 23, Hour),
    in_window(F, T, Hour),
    \+ ( member(F2-T2, Windows), in_window(F2, T2, Hour) ), !.
exceeds(U, permission(_, A, P, _, _), Other) :-
    ( S = Other ; holds(Other, S) ),
    deny(S, A, D),
    common(D, P, Overlap),
    \+ denied_pattern(U, A, Overlap), !.

%   Two patterns overlap only when one covers the other; the narrower one is the overlap.
common(P1, P2, Overlap) :-
    (   covers(P1, P2) -> Overlap = P2
    ;   covers(P2, P1) -> Overlap = P1
    ).
