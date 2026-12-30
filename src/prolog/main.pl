/*  main.pl -- command-line entry point of the Prolog RBAC policy analyser (Project 36)

    Run from the repository folder:
        swipl src/prolog/main.pl <policy-file> <command> [arguments]

    The shared commands (validate, can, who-can, sod, anomalies) print exactly what the
    Java checker prints and use the same exit codes: 0 ok, 1 bad command line,
    2 invalid policy, 3 internal error. Errors are messages, never stack traces.
*/

:- module(main, [main/0]).

:- use_module(policy).
:- use_module(access).
:- use_module(sod).
:- use_module(anomaly).
:- use_module(whatif).
:- use_module(library(lists)).

% Re-export the project predicates so interactive queries at the top level work
% directly after: swipl src/prolog/main.pl (see README).
:- reexport(policy).
:- reexport(access).
:- reexport(sod).
:- reexport(anomaly).
:- reexport(whatif).

:- initialization(main).

usage("Usage: swipl src/prolog/main.pl <policy-file> <command> [arguments]

Commands:
  validate                                  check the policy file and list problems
  can <user> <action> <resource> [hour]     answer an access question with a justification
  who-can <action> <resource> [hour]        list every user who can do it
  sod                                       list separation-of-duty violations
  anomalies                                 list cycles, unused roles, permissions granted
                                            to nobody and users above their manager
  whatif add|remove <user> <role> <action> <resource> [hour]
                                            who gains or loses access if the assignment changes
  sensitive                                 every user who can perform a sensitive action

hour is 0-23; it defaults to the current hour.").

%!  main is det.
%
%   Runs one command and halts with its exit code. With no arguments it succeeds
%   without halting, leaving SWI-Prolog interactive so the exported predicates can
%   be queried directly (see README).

main :-
    current_prolog_flag(argv, Args),
    (   Args == []
    ->  true
    ;   catch(run(Args, Code), E, internal_error(E, Code)),
        halt(Code)
    ).

internal_error(E, 3) :-
    format(user_error, "Internal error: ~q~n", [E]).

%!  run(+Args, -ExitCode) is det.

run(Args, 1) :-
    length(Args, N), N < 2, !,
    usage(U), format(user_error, "~w~n", [U]).
run([File, Command | Rest], Code) :-
    load_policy(File),
    forall(policy_issue(L, Line, M), print_issue(L, Line, M)),
    (   Command == validate
    ->  validate(Code)
    ;   \+ policy_valid
    ->  format(user_error, "The policy has errors; fix them before running queries.~n", []),
        Code = 2
    ;   command(Command, Rest, Code)
    ).

print_issue(Level, Line, Message) :-
    upcase_atom(Level, L),
    (   Line > 0
    ->  format(user_error, "~w line ~w: ~w~n", [L, Line, Message])
    ;   format(user_error, "~w: ~w~n", [L, Message])
    ).

validate(Code) :-
    aggregate_all(count, policy_issue(error, _, _), Errors),
    aggregate_all(count, policy_issue(_, _, _), All),
    (   Errors =:= 0
    ->  format("Policy is valid (~w warning(s)).~n", [All]), Code = 0
    ;   format("Policy has ~w error(s).~n", [Errors]), Code = 2
    ).

% ------------------------------------------------------------------ commands

command(can, Args, Code) :- !,
    (   Args = [U, A, R | H], length(H, NH), NH =< 1
    ->  (   \+ user_atom(U)
        ->  format(user_error, "Unknown user '~w'.~n", [U]), Code = 1
        ;   hour_arg(H, Hour)
        ->  atom_args([U, A, R], [Ua, Aa, Ra]),
            decision(Ua, Aa, Ra, Hour, D),
            (   D == none
            ->  format("false, no permission of ~w allows ~w on ~w at hour ~w~n", [U, A, R, Hour])
            ;   explanation(D, T), format("~w~n", [T])
            ),
            Code = 0
        ;   Code = 1
        )
    ;   bad_usage("can needs <user> <action> <resource> [hour]", Code)
    ).
command('who-can', Args, Code) :- !,
    (   Args = [A, R | H], length(H, NH), NH =< 1
    ->  (   hour_arg(H, Hour)
        ->  atom_args([A, R], [Aa, Ra]),
            who_can(Aa, Ra, Hour, Users),
            (   Users == []
            ->  format("Nobody.~n")
            ;   forall(member(U, Users), format("~w~n", [U]))
            ),
            Code = 0
        ;   Code = 1
        )
    ;   bad_usage("who-can needs <action> <resource> [hour]", Code)
    ).
command(sod, _, 0) :- !,
    sod_violations(Vs),
    (   Vs == []
    ->  format("No separation-of-duty violations.~n")
    ;   forall(member(V, Vs), ( sod_message(V, M), format("~w~n", [M]) ))
    ).
command(anomalies, _, 0) :- !,
    anomalies(Fs),
    (   Fs == []
    ->  format("No anomalies.~n")
    ;   forall(member(F, Fs), ( anomaly_message(F, M), format("~w~n", [M]) ))
    ).
command(whatif, Args, Code) :- !,
    (   Args = [Kind, U, Role, A, R | H], memberchk(Kind, [add, remove]),
        length(H, NH), NH =< 1
    ->  (   hour_arg(H, Hour)
        ->  atom_args([U, Role, A, R], [Ua, Rolea, Aa, Ra]),
            Change =.. [Kind, Ua, Rolea],
            (   whatif_check(Change, Problem)
            ->  format(user_error, "~w~n", [Problem]), Code = 1
            ;   whatif(Change, Aa, Ra, Hour, Gained, Lost),
                ( Kind == add -> Verb = "Adding" ; Verb = "Removing" ),
                format("~w role '~w' for '~w' changes who can ~w ~w at hour ~w:~n",
                       [Verb, Role, U, A, R, Hour]),
                print_users("  gain access", Gained),
                print_users("  lose access", Lost),
                Code = 0
            )
        ;   Code = 1
        )
    ;   bad_usage("whatif needs add|remove <user> <role> <action> <resource> [hour]", Code)
    ).
command(sensitive, _, 0) :- !,
    sensitive_report(Rows),
    (   Rows == []
    ->  format("No sensitive actions are defined.~n")
    ;   forall(member(sensitive(A, P, Us), Rows),
               (   Us == []
               ->  format("~w(~w): nobody~n", [A, P])
               ;   atomic_list_concat(Us, ', ', L), format("~w(~w): ~w~n", [A, P, L])
               ))
    ).
command(Command, _, Code) :-
    format(string(P), "Unknown command '~w'.", [Command]),
    bad_usage(P, Code).

% ------------------------------------------------------------------ helpers

print_users(Label, []) :- !,
    format("~w: nobody~n", [Label]).
print_users(Label, Users) :-
    atomic_list_concat(Users, ', ', L),
    format("~w: ~w~n", [Label, L]).

bad_usage(Problem, 1) :-
    usage(U),
    format(user_error, "~w~n~w~n", [Problem, U]).

user_atom(U) :-
    atom_string(A, U),
    user(A).

atom_args(In, Out) :-
    maplist([X, Y]>>atom_string(Y, X), In, Out).

%   hour_arg(+OptionalHourArg, -Hour): the given hour, or the current hour when absent.
%   Fails after printing a message when the hour is not 0-23.
hour_arg([], Hour) :- !,
    current_hour(Hour).
hour_arg([H], Hour) :-
    (   atom_codes(H, Cs), Cs \== [],
        forall(member(C, Cs), code_type(C, digit)),
        number_codes(Hour, Cs),
        Hour =< 23
    ->  true
    ;   format(user_error, "Hour must be a whole number from 0 to 23, found '~w'.~n", [H]),
        fail
    ).
