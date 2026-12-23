/*  whatif.pl -- what-if analysis and the sensitive-action report
    (Project 36, requirements D6 and D7)

    whatif/6 adds or removes one role assignment, asks who can perform an action on a
    resource before and after, and always puts the policy back as it was.
*/

:- module(whatif,
          [ whatif/6,               % +Change, +Action, +Resource, +Hour, -Gained, -Lost
            whatif_check/2,         % +Change, -Problem
            sensitive_report/1,     % -Rows
            sensitive_holders/3     % +Action, +Pattern, -Users
          ]).

:- use_module(policy).
:- use_module(access).
:- use_module(library(lists)).
:- use_module(library(ordsets)).

%!  whatif(+Change, +Action, +Resource, +Hour, -Gained, -Lost) is semidet.
%
%   Change is add(User, Role) or remove(User, Role). Gained and Lost are the sorted
%   users who would gain or lose access. Fails (after nothing has changed) when the
%   change is not possible; whatif_check/2 says why.

whatif(Change, A, Res, Hour, Gained, Lost) :-
    \+ whatif_check(Change, _),
    who_can(A, Res, Hour, Before),
    setup_call_cleanup(
        apply_change(Change),
        ( abolish_all_tables, who_can(A, Res, Hour, After) ),
        ( undo_change(Change), abolish_all_tables )),
    ord_subtract(After, Before, Gained),
    ord_subtract(Before, After, Lost).

%!  whatif_check(+Change, -Problem) is semidet.
%
%   True when Change cannot be applied, with a message saying why.

whatif_check(add(U, _), P) :-
    \+ user(U), !, format(string(P), "Unknown user '~w'.", [U]).
whatif_check(add(_, R), P) :-
    \+ role(R), !, format(string(P), "Unknown role '~w'.", [R]).
whatif_check(add(U, R), P) :-
    assign(U, R), !, format(string(P), "User '~w' already has role '~w'.", [U, R]).
whatif_check(remove(U, R), P) :-
    \+ assign(U, R), !, format(string(P), "User '~w' does not have role '~w' directly.", [U, R]).
whatif_check(Change, P) :-
    \+ memberchk(Change, [add(_, _), remove(_, _)]),
    format(string(P), "Change must be add(User, Role) or remove(User, Role).", []).

apply_change(add(U, R))    :- assertz(policy:assign(U, R)).
apply_change(remove(U, R)) :- retract(policy:assign(U, R)).

undo_change(add(U, R))     :- retract(policy:assign(U, R)).
undo_change(remove(U, R))  :- assertz(policy:assign(U, R)).

%!  sensitive_report(-Rows) is det.
%
%   One row per sensitive/2 fact, in file order: sensitive(Action, Pattern, Users),
%   where Users (sorted) receive a permission for Action on resources overlapping
%   Pattern, at any time of day.

sensitive_report(Rows) :-
    findall(sensitive(A, P, Users),
            ( sensitive(A, P), sensitive_holders(A, P, Users) ),
            Rows).

sensitive_holders(A, P, Users) :-
    findall(U, ( user(U),
                 once(( receives(U, permission(_, A, PP, _, _)), overlaps(PP, P) )) ),
            Us),
    sort(Us, Users).
