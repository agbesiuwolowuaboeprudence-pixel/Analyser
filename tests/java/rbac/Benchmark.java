package rbac;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Times the Java checker on the large policy (brief E10). Runs the same 200 queries as
 * tests/performance/timing.pl and prints how many were allowed, so the two systems can be
 * compared at scale. Run with {@code scripts/rbac bench samples/large.csv}.
 */
public final class Benchmark {

    private static final String[] ACTIONS = {"read", "write", "approve", "delete", "publish"};

    private Benchmark() {
    }

    public static void main(String[] args) {
        Path file = Path.of(args.length > 0 ? args[0] : "samples/large.csv");
        long t0 = System.nanoTime();
        PolicyLoader.Result r = PolicyLoader.load(file);
        if (r.hasErrors()) {
            System.out.println("The policy has errors. Generate it with: swipl tests/performance/generate.pl " + file);
            System.exit(2);
        }
        RoleGraph graph = new RoleGraph(r.policy());
        AccessChecker access = new AccessChecker(r.policy(), graph);
        long t1 = System.nanoTime();
        System.out.printf("Loaded %d users and %d roles in %d ms%n",
                r.policy().users.size(), r.policy().roles.size(), (t1 - t0) / 1_000_000);

        // Warm-up so the first timings do not include class loading and JIT compilation.
        for (int i = 1; i <= 200; i++) {
            query(access, i);
        }
        List<Double> times = new ArrayList<>();
        int allowed = 0;
        for (int i = 1; i <= 200; i++) {
            long s = System.nanoTime();
            boolean ok = query(access, i);
            times.add((System.nanoTime() - s) / 1e6);
            allowed += ok ? 1 : 0;
        }
        Collections.sort(times);
        double max = times.get(times.size() - 1);
        System.out.printf("200 access queries: median %.2f ms, slowest %.2f ms, allowed %d%n",
                times.get(99), max, allowed);

        long w0 = System.nanoTime();
        Set<String> who = access.whoCan("read", "res_5_x", 10);
        double whoMs = (System.nanoTime() - w0) / 1e6;
        System.out.printf("who-can read res_5_x (all %d users): %.2f ms, %d users%n",
                r.policy().users.size(), whoMs, who.size());
        if (max < 100 && whoMs < 100) {
            System.out.println("PASS: every single query took under 100 ms");
        } else {
            System.out.println("FAIL: a query took 100 ms or more");
            System.exit(1);
        }
    }

    /** Query i of 200; the same formula as query/5 in tests/performance/timing.pl. */
    private static boolean query(AccessChecker access, int i) {
        String user = "u" + ((i * 37) % 5000 + 1);
        String action = ACTIONS[i % 5];
        String resource = "res_" + ((i * 13) % 30) + "_x";
        int hour = (i * 7) % 24;
        return access.decide(user, action, resource, hour).allowed();
    }
}
