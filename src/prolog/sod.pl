/*  sod.pl -- static separation of duty (Project 36, requirement D4)

    A violation is a user who holds two mutually exclusive roles (a sod/2 pair),
    directly or through inheritance.
*/

:- module(sod,
          [ sod_violation/3,        % ?User, ?RoleA, ?RoleB
            sod_violations/1,       % -Violations
            sod_message/2           % +Violation, -String
          ]).

:- use_module(policy).
:- use_module(access).

%!  sod_violation(?User, ?RoleA, ?RoleB) is nondet.
%
%   User holds both roles of the exclusive pair sod(RoleA, RoleB).
%   Solutions come in user order, then pair order, as in the policy file.

sod_violation(U, A, B) :-
    user(U),
    sod(A, B),
    holds(U, A),
    holds(U, B).

%!  sod_violations(-Violations) is det.
%
%   Every violation as violation(User, RoleA, RoleB), e.g.
%   [violation(kojo, exam_officer, student)].

sod_violations(Vs) :-
    findall(violation(U, A, B), sod_violation(U, A, B), Vs).

%!  sod_message(+Violation, -Text) is det.
%
%   "kojo holds exam_officer and student (mutually exclusive)"

sod_message(violation(U, A, B), Text) :-
    format(string(Text), "~w holds ~w and ~w (mutually exclusive)", [U, A, B]).
