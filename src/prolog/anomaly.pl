/*  anomaly.pl -- privilege anomalies (Project 36, requirement D5)

    Four checks: cyclic role inheritance, unused roles, permissions granted to nobody,
    and users with more privileges than their manager. Each finding is a term; the
    messages match the Java checker word for word.
*/

:- module(anomaly,
          [ anomaly/1,              % ?Finding
            anomalies/1,            % -Findings
            anomaly_message/2,      % +Finding, -String
            inheritance_cycle/1,    % -Path
            unused_role/1,          % ?Role
            granted_to_nobody/1,    % ?PermissionFact
            above_manager/3         % ?User, ?Manager, -ExtraPrivileges
          ]).

:- use_module(policy).
:- use_module(access).
:- use_module(library(lists)).
:- use_module(library(ordsets)).

%!  anomaly(?Finding) is nondet.
%
%   Findings come grouped by check: cycles, unused roles, permissions granted to
%   nobody, then users above their manager.

anomaly(cycle(Path))                 :- inheritance_cycle(Path).
anomaly(unused_role(R))              :- unused_role(R).
anomaly(granted_to_nobody(P))        :- granted_to_nobody(P).
anomaly(above_manager(U, M, Extra))  :- above_manager(U, M, Extra).

anomalies(Findings) :-
    findall(F, anomaly(F), Findings).

% ----------------------------------------------------------------- cycles

%!  inheritance_cycle(-Path) is nondet.
%
%   One path per cycle, e.g. [a, b, a]. Roles R and S are in the same cycle when
%   each reaches the other (tabled closure from access.pl). Each cycle is reported
%   once, starting at its alphabetically first role, in alphabetical order.

inheritance_cycle(Path) :-
    setof(Start-Members, cycle_members(Start, Members), Cycles),
    member(Start-Members, Cycles),
    cycle_path(Start, Members, Path).

cycle_members(Start, Members) :-
    role(R),
    reaches(R, R),
    setof(S, ( reaches(R, S), reaches(S, R) ), Members),
    Members = [Start | _].

%   Breadth-first search from Start back to Start inside the cycle, children in
%   alphabetical order (the same search as the Java RoleGraph).
cycle_path(Start, Members, Path) :-
    walk([Start-[Start]], [], Start, Members, Rev),
    reverse(Rev, Path).

walk([Node-Rev | Queue], Seen, Start, Members, Path) :-
    findall(J, ( inherits(Node, J), memberchk(J, Members) ), Js0),
    sort(Js0, Js),
    (   memberchk(Start, Js)
    ->  Path = [Start | Rev]
    ;   ord_subtract(Js, Seen, New),
        ord_union(Seen, New, Seen1),
        findall(J-[J | Rev], member(J, New), Next),
        append(Queue, Next, Queue1),
        walk(Queue1, Seen1, Start, Members, Path)
    ).

% ----------------------------------------------------------- unused roles

%!  unused_role(?Role) is nondet.
%
%   No user holds Role, directly or through inheritance (negation as failure).

unused_role(R) :-
    role(R),
    \+ ( user(U), holds(U, R) ).

% ------------------------------------------------ permissions granted to nobody

%!  granted_to_nobody(?Permission) is nondet.
%
%   No user receives the permission: nobody holds its role, or every holder is
%   covered by a deny.

granted_to_nobody(permission(R, A, P, F, T)) :-
    permission(R, A, P, F, T),
    \+ ( user(U), receives(U, permission(R, A, P, F, T)) ).

% ------------------------------------------------------- above their manager

%!  above_manager(?User, ?Manager, -Extra) is nondet.
%
%   User can do something Manager cannot (exceeds/3 in access.pl); Extra lists the sorted
%   action(pattern) labels of the permissions that allow it.

above_manager(U, M, Extra) :-
    user(U),
    manager(U, M),
    findall(L, ( receives(U, Perm), exceeds(U, Perm, M),
                 Perm = permission(_, A, P, _, _), format(atom(L), "~w(~w)", [A, P]) ), Ls),
    sort(Ls, Extra),
    Extra \== [].

% --------------------------------------------------------------- messages

%!  anomaly_message(+Finding, -Text) is det.

anomaly_message(cycle(Path), Text) :-
    atomic_list_concat(Path, ' -> ', P),
    format(string(Text), "Cyclic role inheritance: ~w", [P]).
anomaly_message(unused_role(R), Text) :-
    format(string(Text), "Role '~w' is not held by any user.", [R]).
anomaly_message(granted_to_nobody(permission(R, A, P, _, _)), Text) :-
    format(string(Text), "Permission ~w(~w) of role '~w' is granted to nobody.", [A, P, R]).
anomaly_message(above_manager(U, M, Extra), Text) :-
    atomic_list_concat(Extra, ', ', E),
    format(string(Text), "User '~w' has privileges their manager '~w' lacks: ~w", [U, M, E]).
