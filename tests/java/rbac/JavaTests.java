package rbac;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Tests for the Java access checker, using only the standard library (no JUnit).
 * Run with {@code scripts/rbac test}; add {@code -v} to list every test.
 */
public final class JavaTests {

    private static boolean verbose;
    private static int passed;
    private static final List<String> failures = new ArrayList<>();
    /** Results per section, in order: name to {passed, failed}. */
    private static final Map<String, int[]> sections = new LinkedHashMap<>();
    private static String section = "General";

    // ------------------------------------------------------------ test kit

    private interface Body {
        void run() throws Exception;
    }

    private static void section(String name) {
        section = name;
        sections.putIfAbsent(name, new int[2]);
        if (verbose) {
            System.out.println();
            System.out.println(name);
        }
    }

    private static void test(String name, Body body) {
        int[] counts = sections.computeIfAbsent(section, k -> new int[2]);
        try {
            body.run();
            passed++;
            counts[0]++;
            if (verbose) {
                System.out.println("  PASS  " + name);
            }
        } catch (Throwable t) {
            counts[1]++;
            failures.add("[" + section + "] " + name + "\n      " + t.getMessage());
            if (verbose) {
                System.out.println("  FAIL  " + name + "\n        " + t.getMessage());
            }
        }
    }

    private static void summary() {
        System.out.println();
        System.out.println("Java checker tests");
        System.out.println("------------------------------------------");
        for (Map.Entry<String, int[]> e : sections.entrySet()) {
            int ok = e.getValue()[0];
            int total = ok + e.getValue()[1];
            String dots = ".".repeat(Math.max(2, 28 - e.getKey().length()));
            System.out.printf("  %s %s %2d/%-2d %s%n", e.getKey(), dots, ok, total,
                    e.getValue()[1] == 0 ? "ok" : "FAILED");
        }
        System.out.println("------------------------------------------");
        System.out.println("  Total: " + passed + " passed, " + failures.size() + " failed");
        if (!failures.isEmpty()) {
            System.out.println();
            System.out.println("Failures:");
            failures.forEach(f -> System.out.println("  " + f));
        }
        if (!verbose) {
            System.out.println();
            System.out.println("(Run with -v to list every test.)");
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static void equal(Object expected, Object actual) {
        if (!expected.equals(actual)) {
            throw new AssertionError("expected <" + expected + "> but was <" + actual + ">");
        }
    }

    /** A minimal valid policy: one user with one role that can read one document. */
    private static final String BASE = "user,u1\nrole,r1\nassign,u1,r1\npermission,r1,read,doc\n";

    /** Writes a policy to a temporary file. */
    private static Path file(String text) {
        try {
            Path f = Files.createTempFile("policy", ".csv");
            Files.writeString(f, text, StandardCharsets.UTF_8);
            return f;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Loads the base policy plus extra lines. */
    private static PolicyLoader.Result load(String extra) {
        return PolicyLoader.load(file(BASE + extra));
    }

    private static List<PolicyLoader.Issue> issues(PolicyLoader.Result r, PolicyLoader.Issue.Level level) {
        return r.issues().stream().filter(i -> i.level() == level).toList();
    }

    private static String firstIssue(PolicyLoader.Result r) {
        check(!r.issues().isEmpty(), "expected an issue, found none");
        return r.issues().get(0).toString();
    }

    /** A loaded policy with its graph and checker. */
    private record Setup(Policy policy, RoleGraph graph, AccessChecker access) {
    }

    private static Setup setup(PolicyLoader.Result r) {
        check(!r.hasErrors(), "fixture has errors: " + r.issues());
        RoleGraph g = new RoleGraph(r.policy());
        return new Setup(r.policy(), g, new AccessChecker(r.policy(), g));
    }

    private static Setup setup(String extra) {
        return setup(load(extra));
    }

    private static Setup scenarios() {
        return setup(PolicyLoader.load(Path.of("samples/scenarios.csv")));
    }

    private static List<String> messages(List<Analysis.Finding> findings) {
        return findings.stream().map(Analysis.Finding::message).toList();
    }

    /** "More privileges than their manager" findings for user u (role e) under boss (role m). */
    private static List<String> aboveManager(String extra) {
        Setup s = setup("user,boss\nuser,u,boss\nrole,m\nrole,e\nassign,boss,m\nassign,u,e\n" + extra);
        return messages(Analysis.aboveManager(s.policy(), s.access()));
    }

    /** Runs Main.run and returns {exit code, stdout, stderr}. */
    private static Object[] cli(String... args) {
        PrintStream out = System.out;
        PrintStream err = System.err;
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        ByteArrayOutputStream e = new ByteArrayOutputStream();
        try {
            System.setOut(new PrintStream(o, true, StandardCharsets.UTF_8));
            System.setErr(new PrintStream(e, true, StandardCharsets.UTF_8));
            int code = Main.run(args);
            return new Object[] {code, o.toString(StandardCharsets.UTF_8).strip(), e.toString(StandardCharsets.UTF_8).strip()};
        } finally {
            System.setOut(out);
            System.setErr(err);
        }
    }

    /**
     * Runs every query in tests/crosscheck/queries.csv against samples/faculty.csv. The Prolog
     * tests read the same file, so passing both means the two systems give the same answers (E8).
     */
    private static void crossCheck() {
        List<String> lines;
        try {
            lines = Files.readAllLines(Path.of("tests/crosscheck/queries.csv"), StandardCharsets.UTF_8);
        } catch (IOException e) {
            test("Read tests/crosscheck/queries.csv", () -> {
                throw new AssertionError(e.getMessage());
            });
            return;
        }
        Setup faculty = setup(PolicyLoader.load(Path.of("samples/faculty.csv")));
        for (String line : lines) {
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            List<String> f = PolicyLoader.splitCsv(line);
            String query = f.get(0) + " " + f.get(1) + " " + f.get(2) + " at " + f.get(3);
            test(query, () -> equal(f.get(4),
                    faculty.access().decide(f.get(0), f.get(1), f.get(2), Integer.parseInt(f.get(3))).explain()));
        }
    }

    // ---------------------------------------------------------------- tests

    public static void main(String[] args) {
        verbose = List.of(args).contains("-v") || List.of(args).contains("--verbose");

        section("Brief scenarios (Section F)");
        test("Scenario 1: ama can approve grades_csm281 via hod_csm -> lecturer", () ->
                equal("true, via ama -> hod_csm -> lecturer -> approve(grades_*)",
                        scenarios().access().decide("ama", "approve", "grades_csm281", 10).explain()));
        test("Scenario 2: kojo holds exam_officer and student", () -> {
            Setup s = scenarios();
            equal(List.of("kojo holds exam_officer and student (mutually exclusive)"),
                    messages(Analysis.sodViolations(s.policy(), s.graph())));
        });

        section("Policy validation");
        test("Empty user is a line-numbered error, not a crash", () ->
                equal("ERROR line 5: The user is empty.", firstIssue(load("assign,,r1\n"))));
        test("Duplicate role is reported and kept once", () -> {
            PolicyLoader.Result r = load("role,r1\n");
            equal("WARNING line 5: Duplicate role 'r1' ignored.", firstIssue(r));
            equal(1, r.policy().roles.size());
        });
        test("Duplicate assignment is reported", () ->
                equal("WARNING line 5: Duplicate assignment of 'r1' to 'u1' ignored.", firstIssue(load("assign,u1,r1\n"))));
        test("Undefined role in an assignment is an error", () ->
                equal("ERROR line 5: Undefined role 'ghost' in assignment of user 'u1'.", firstIssue(load("assign,u1,ghost\n"))));
        test("Separation-of-duty pair naming an unknown role is an error", () ->
                equal("ERROR line 5: Undefined role 'ghost'.", firstIssue(load("sod,r1,ghost\n"))));
        test("Separation-of-duty pair given in both orders is one duplicate", () -> {
            PolicyLoader.Result r = load("role,r2\nsod,r1,r2\nsod,r2,r1\n");
            equal(1, issues(r, PolicyLoader.Issue.Level.WARNING).size());
            equal(1, r.policy().sodPairs.size());
        });
        test("Misspelt fact type is an error, not silently ignored", () ->
                check(firstIssue(load("asign,u1,r1\n")).startsWith("ERROR line 5: Unknown fact type 'asign'"),
                        firstIssue(load("asign,u1,r1\n"))));
        test("Wrong number of values is an error", () ->
                equal("ERROR line 5: 'assign' needs 2 values but has 3.", firstIssue(load("assign,u1,r1,extra\n"))));
        test("Facts can appear in any order", () -> {
            PolicyLoader.Result r = PolicyLoader.load(file("assign,u1,r1\npermission,r1,read,doc\nrole,r1\nuser,u1\n"));
            check(!r.hasErrors(), r.issues().toString());
        });
        test("Missing policy file is an error, not an exception", () ->
                check(PolicyLoader.load(Path.of("no/such/policy.csv")).hasErrors(), "expected an error"));
        test("Non-numeric hour is an error", () ->
                check(firstIssue(load("permission,r1,write,doc,eight,17\n")).contains("from_hour must be a whole hour"),
                        "hour error"));
        test("Unknown manager is an error", () ->
                equal("ERROR line 5: Manager 'boss' of user 'u2' is not a defined user.", firstIssue(load("user,u2,boss\n"))));

        test("Signed hour is an error, as in the Prolog system", () ->
                equal("ERROR line 5: The from_hour must be a whole hour from 0 to 23, found '+8'.",
                        firstIssue(load("permission,r1,write,doc,+8,17\n"))));
        test("Deny on a name that is both a user and a role is an error", () ->
                equal("ERROR line 6: Deny subject 'u1' is both a user and a role; rename one of them.",
                        firstIssue(load("role,u1\ndeny,u1,read,doc\n"))));
        test("File name the system does not allow is an error, not an exception", () ->
                check(PolicyLoader.load("bad\0name.csv").hasErrors(), "expected an error"));

        section("Inheritance cycles");
        test("Two-role cycle is reported once with its path", () -> {
            Setup s = setup("role,a\nrole,b\ninherits,a,b\ninherits,b,a\n");
            equal(List.of("Cyclic role inheritance: a -> b -> a"), messages(Analysis.cycles(s.graph())));
        });
        test("Three-role cycle path", () -> {
            Setup s = setup("role,a\nrole,b\nrole,c\ninherits,a,b\ninherits,b,c\ninherits,c,a\n");
            equal(List.of("Cyclic role inheritance: a -> b -> c -> a"), messages(Analysis.cycles(s.graph())));
        });
        test("Role inheriting from itself is a cycle", () ->
                equal(List.of("Cyclic role inheritance: r1 -> r1"), messages(Analysis.cycles(setup("inherits,r1,r1\n").graph()))));
        test("Access check terminates on a cyclic hierarchy", () ->
                check(setup("role,r2\ninherits,r1,r2\ninherits,r2,r1\n").access().decide("u1", "read", "doc", 10).allowed(),
                        "u1 should read doc"));

        section("Other anomalies");
        test("Unused roles inside the hierarchy are reported", () -> {
            Setup s = setup("role,senior\nrole,junior\ninherits,senior,junior\n");
            equal(List.of("Role 'senior' is not held by any user.", "Role 'junior' is not held by any user."),
                    messages(Analysis.unusedRoles(s.policy(), s.graph())));
        });
        test("Permission on a role nobody holds is granted to nobody", () -> {
            Setup s = setup("role,r2\npermission,r2,write,doc\n");
            equal(List.of("Permission write(doc) of role 'r2' is granted to nobody."),
                    messages(Analysis.permissionsGrantedToNobody(s.policy(), s.access())));
        });
        test("Permission denied to every holder is granted to nobody", () -> {
            Setup s = setup("deny,r1,read,*\n");
            equal(1, Analysis.permissionsGrantedToNobody(s.policy(), s.access()).size());
        });
        test("User with more privileges than their manager", () -> {
            Setup s = setup("user,boss\nuser,u2,boss\nrole,r2\nassign,u2,r1\nassign,boss,r2\npermission,r2,write,doc\n");
            equal(List.of("User 'u2' has privileges their manager 'boss' lacks: read(doc)"),
                    messages(Analysis.aboveManager(s.policy(), s.access())));
        });
        test("Manager with a wider pattern is not below the user", () ->
                equal(List.of(), aboveManager("permission,m,read,grades_*\npermission,e,read,grades_csm\n")));
        test("All-day permission exceeds a manager who has it only 8-17", () ->
                equal(List.of("User 'u' has privileges their manager 'boss' lacks: write(doc)"),
                        aboveManager("permission,m,write,doc,8,17\npermission,e,write,doc\n")));
        test("Two manager windows together cover the user's window", () ->
                equal(List.of(), aboveManager("permission,m,write,doc,8,12\npermission,m,write,doc,12,17\n"
                        + "permission,e,write,doc,9,16\n")));
        test("Partial deny on the manager only is reported", () ->
                equal(List.of("User 'u' has privileges their manager 'boss' lacks: read(grades_*)"),
                        aboveManager("permission,m,read,grades_*\npermission,e,read,grades_*\ndeny,m,read,grades_secret_*\n")));
        test("Partial deny on both the manager and the user is not reported", () ->
                equal(List.of(), aboveManager("permission,m,read,grades_*\npermission,e,read,grades_*\n"
                        + "deny,m,read,grades_secret_*\ndeny,u,read,grades_secret_*\n")));
        test("Scenario policy has no anomalies", () -> {
            Setup s = scenarios();
            equal(List.of(), Analysis.anomalies(s.policy(), s.graph(), s.access()));
        });

        section("Access rules");
        test("Deny on an inherited role beats an allow", () -> {
            Setup s = setup("role,senior\ninherits,senior,r1\nassign,u1,senior\npermission,senior,write,doc\n"
                    + "deny,r1,write,doc\n");
            equal("false, denied via u1 -> r1 -> deny(r1, write, doc)", s.access().decide("u1", "write", "doc", 10).explain());
        });
        test("Deny on the user beats an allow", () ->
                equal("false, denied via u1 -> deny(u1, read, doc)",
                        setup("deny,u1,read,doc\n").access().decide("u1", "read", "doc", 10).explain()));
        test("kojo is denied approving grades through the student role", () ->
                equal("false, denied via kojo -> student -> deny(student, approve, grades_*)",
                        scenarios().access().decide("kojo", "approve", "grades_csm281", 10).explain()));
        test("Timed permission inside and outside its window", () -> {
            AccessChecker a = scenarios().access();
            check(a.decide("kojo", "publish", "timetable_l100", 8).allowed(), "8:00 is inside 8-17");
            check(!a.decide("kojo", "publish", "timetable_l100", 17).allowed(), "17:00 is outside 8-17");
        });
        test("Window crossing midnight", () -> {
            AccessChecker a = setup("permission,r1,write,doc,22,6\n").access();
            check(a.decide("u1", "write", "doc", 23).allowed(), "23:00 inside 22-6");
            check(a.decide("u1", "write", "doc", 3).allowed(), "03:00 inside 22-6");
            check(!a.decide("u1", "write", "doc", 12).allowed(), "12:00 outside 22-6");
        });
        test("Wildcard matches a prefix only", () -> {
            AccessChecker a = scenarios().access();
            check(a.decide("ama", "read", "grades_x", 10).allowed(), "grades_* matches grades_x");
            check(!a.decide("ama", "read", "exam_grades", 10).allowed(), "grades_* must not match exam_grades");
        });
        test("Chain keeps a role that has the same name as the user", () ->
                equal("true, via dean -> dean -> hod_csm -> lecturer -> approve(grades_*)",
                        scenarios().access().decide("dean", "approve", "grades_csm281", 10).explain()));
        test("Who-can agrees with the single decision for every faculty user", () -> {
            Setup s = setup(PolicyLoader.load(Path.of("samples/faculty.csv")));
            for (Policy.Permission p : s.policy().permissions) {
                String resource = p.resource().replace("*", "x");
                List<String> expected = s.policy().users.keySet().stream()
                        .filter(u -> s.access().decide(u, p.action(), resource, 10).allowed()).sorted().toList();
                equal(expected, List.copyOf(s.access().whoCan(p.action(), resource, 10)));
            }
        });
        test("Who can approve grades", () ->
                equal("[ama, dean]", scenarios().access().whoCan("approve", "grades_csm281", 10).toString()));

        section("Command line");
        test("Scenario 1 output", () -> {
            Object[] r = cli("samples/scenarios.csv", "can", "ama", "approve", "grades_csm281", "10");
            equal(0, r[0]);
            equal("true, via ama -> hod_csm -> lecturer -> approve(grades_*)", r[1]);
        });
        test("Unknown user gives a message and exit code 1", () -> {
            Object[] r = cli("samples/scenarios.csv", "can", "nobody", "read", "x");
            equal(1, r[0]);
            equal("Unknown user 'nobody'.", r[2]);
        });
        test("Broken sample policy gives exit code 2 and lists 8 problems", () -> {
            Object[] r = cli("samples/invalid.csv", "validate");
            equal(2, r[0]);
            equal(8L, r[2].toString().lines().count());
        });
        test("Bad hour gives a message and exit code 1", () ->
                equal(1, cli("samples/scenarios.csv", "can", "ama", "read", "grades_x", "25")[0]));

        section("Shared queries (E8)");
        crossCheck();

        summary();
        System.exit(failures.isEmpty() ? 0 : 1);
    }
}
