package rbac;

import java.nio.file.Path;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

/**
 * Command-line entry point of the Java (imperative) access checker.
 * Every error is printed as a clear message; the program never shows a stack trace.
 */
public final class Main {

    private static final String USAGE = """
            Usage: rbac <policy-file> <command> [arguments]

            Commands:
              validate                              check the policy files and list problems
              can <user> <action> <resource> [hour] answer an access question with a justification
              who-can <action> <resource> [hour]    list every user who can do it
              sod                                   list separation-of-duty violations
              anomalies                             list cycles, unused roles, permissions granted
                                                    to nobody and users above their manager

            hour is 0-23; it defaults to the current hour.""";

    private Main() {
    }

    /**
     * Runs one command and exits with 0 (ok), 1 (bad command line), 2 (invalid policy) or 3 (internal error).
     *
     * @param args policy file, command, then the command's arguments
     */
    public static void main(String[] args) {
        int code;
        try {
            code = run(args);
        } catch (RuntimeException e) {
            System.err.println("Internal error: " + e);
            code = 3;
        }
        System.exit(code);
    }

    /** Runs a command and returns the exit code. Separated from {@link #main} so tests can call it. */
    static int run(String[] args) {
        if (args.length < 2) {
            System.err.println(USAGE);
            return 1;
        }
        PolicyLoader.Result loaded = PolicyLoader.load(Path.of(args[0]));
        for (PolicyLoader.Issue i : loaded.issues()) {
            System.err.println(i);
        }
        String command = args[1];
        if (command.equals("validate")) {
            long errors = loaded.issues().stream().filter(i -> i.level() == PolicyLoader.Issue.Level.ERROR).count();
            System.out.println(errors == 0 ? "Policy is valid (" + loaded.issues().size() + " warning(s))."
                    : "Policy has " + errors + " error(s).");
            return errors == 0 ? 0 : 2;
        }
        if (loaded.hasErrors()) {
            System.err.println("The policy has errors; fix them before running queries.");
            return 2;
        }
        Policy policy = loaded.policy();
        RoleGraph graph = new RoleGraph(policy);
        AccessChecker access = new AccessChecker(policy, graph);

        switch (command) {
            case "can" -> {
                if (args.length < 5 || args.length > 6) {
                    return usage("can needs <user> <action> <resource> [hour]");
                }
                if (!policy.users.containsKey(args[2])) {
                    System.err.println("Unknown user '" + args[2] + "'.");
                    return 1;
                }
                Integer hour = hour(args, 5);
                if (hour == null) {
                    return 1;
                }
                AccessChecker.Decision d = access.decide(args[2], args[3], args[4], hour);
                System.out.println(d.rule() != null ? d.explain()
                        : "false, no permission of " + args[2] + " allows " + args[3] + " on " + args[4]
                                + " at hour " + hour);
                return 0;
            }
            case "who-can" -> {
                if (args.length < 4 || args.length > 5) {
                    return usage("who-can needs <action> <resource> [hour]");
                }
                Integer hour = hour(args, 4);
                if (hour == null) {
                    return 1;
                }
                Set<String> users = access.whoCan(args[2], args[3], hour);
                System.out.println(users.isEmpty() ? "Nobody." : String.join("\n", users));
                return 0;
            }
            case "sod" -> {
                print(Analysis.sodViolations(policy, graph), "No separation-of-duty violations.");
                return 0;
            }
            case "anomalies" -> {
                print(Analysis.anomalies(policy, graph, access), "No anomalies.");
                return 0;
            }
            default -> {
                return usage("Unknown command '" + command + "'.");
            }
        }
    }

    private static void print(List<Analysis.Finding> findings, String none) {
        if (findings.isEmpty()) {
            System.out.println(none);
        }
        findings.forEach(System.out::println);
    }

    /** The optional hour argument at {@code index}, the current hour when absent, or null when invalid. */
    private static Integer hour(String[] args, int index) {
        if (args.length <= index) {
            return LocalTime.now().getHour();
        }
        try {
            int h = Integer.parseInt(args[index]);
            if (h >= 0 && h <= 23) {
                return h;
            }
        } catch (NumberFormatException ignored) {
            // reported below
        }
        System.err.println("Hour must be a whole number from 0 to 23, found '" + args[index] + "'.");
        return null;
    }

    private static int usage(String problem) {
        System.err.println(problem);
        System.err.println(USAGE);
        return 1;
    }
}
