/*  The 50 shared queries of tests/crosscheck/queries.csv (brief E8). The Java tests read
    the same file, so passing both means the two systems give the same answers. */

:- use_module('../../src/prolog/policy').
:- use_module('../../src/prolog/access').
:- use_module(library(csv)).

:- begin_tests(crosscheck, [setup(load_policy('samples/faculty.csv'))]).

query(U, A, R, H, Expected) :-
    read_file_to_string('tests/crosscheck/queries.csv', Text, []),
    split_string(Text, "\n", "\r", Lines),
    member(Line, Lines),
    Line \== "",
    \+ string_concat("#", _, Line),
    string_codes(Line, Codes),
    phrase(csv([row(U, A, R, H, E)], [convert(false)]), Codes),
    atom_string(E, Expected).

test(query, [forall(query(U, A, R, H, Expected))]) :-
    atom_number(H, Hour),
    decision(U, A, R, Hour, D),
    explanation(D, Text),
    assertion(Text == Expected).

:- end_tests(crosscheck).
