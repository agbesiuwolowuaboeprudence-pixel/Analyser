/*  Runs every plunit test file (*.plt) in tests/prolog. From the repository folder:
        swipl tests/prolog/run_tests.pl
    Exit code 0 means every test passed. */

:- initialization(main, main).

main :-
    source_file(main, This),
    file_directory_name(This, Dir),
    directory_files(Dir, Entries),
    msort(Entries, Sorted),
    forall(( member(E, Sorted), file_name_extension(_, plt, E) ),
           ( directory_file_path(Dir, E, Path), load_files(Path, []) )),
    (   run_tests
    ->  halt(0)
    ;   halt(1)
    ).
