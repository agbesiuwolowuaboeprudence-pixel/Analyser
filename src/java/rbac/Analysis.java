package rbac;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Policy analysis: static separation of duty (D4) and the four anomaly checks (D5):
 * cyclic role inheritance, unused roles, permissions granted to nobody, and users with
 * more privileges than their manager.
 */
public final class Analysis {

    /**
     * One problem found by an analysis.
     *
     * @param type     short code, e.g. {@code SOD_VIOLATION}
     * @param subjects the users, roles or permissions involved
     * @param message  a sentence describing the problem
     */
    public record Finding(String type, List<String> subjects, String message) {

        @Override
        public String toString() {
            return message;
        }
    }

    private Analysis() {
    }

    /**
     * Users who hold two mutually exclusive roles, directly or by inheritance; one finding per
     * user per pair, e.g. {@code kojo holds exam_officer and student (mutually exclusive)}.
     */
    public static List<Finding> sodViolations(Policy policy, RoleGraph graph) {
        List<Finding> out = new ArrayList<>();
        for (String user : policy.users.keySet()) {
            Set<String> held = graph.effectiveRoles(user);
            for (Policy.SodPair pair : policy.sodPairs) {
                if (held.contains(pair.roleA()) && held.contains(pair.roleB())) {
                    out.add(new Finding("SOD_VIOLATION", List.of(user, pair.roleA(), pair.roleB()),
                            user + " holds " + pair.roleA() + " and " + pair.roleB() + " (mutually exclusive)"));
                }
            }
        }
        return out;
    }

    /** All four anomaly checks, grouped by check. */
    public static List<Finding> anomalies(Policy policy, RoleGraph graph, AccessChecker access) {
        List<Finding> out = new ArrayList<>();
        out.addAll(cycles(graph));
        out.addAll(unusedRoles(policy, graph));
        out.addAll(permissionsGrantedToNobody(policy, access));
        out.addAll(aboveManager(policy, access));
        return out;
    }

    /** Each inheritance cycle once, with its path, e.g. {@code a -> b -> a}. */
    public static List<Finding> cycles(RoleGraph graph) {
        List<Finding> out = new ArrayList<>();
        for (List<String> cycle : graph.cycles()) {
            out.add(new Finding("INHERITANCE_CYCLE", cycle.subList(0, cycle.size() - 1),
                    "Cyclic role inheritance: " + String.join(" -> ", cycle)));
        }
        return out;
    }

    /** Roles that no user holds, directly or through inheritance. */
    public static List<Finding> unusedRoles(Policy policy, RoleGraph graph) {
        Set<String> held = new TreeSet<>();
        for (String u : policy.users.keySet()) {
            held.addAll(graph.effectiveRoles(u));
        }
        List<Finding> out = new ArrayList<>();
        for (String r : policy.roles) {
            if (!held.contains(r)) {
                out.add(new Finding("UNUSED_ROLE", List.of(r), "Role '" + r + "' is not held by any user."));
            }
        }
        return out;
    }

    /** Permissions that reach no user: nobody holds their role, or every holder is covered by a deny. */
    public static List<Finding> permissionsGrantedToNobody(Policy policy, AccessChecker access) {
        List<Finding> out = new ArrayList<>();
        for (Policy.Permission p : policy.permissions) {
            if (policy.users.keySet().stream().noneMatch(u -> access.receives(u, p))) {
                out.add(new Finding("PERMISSION_GRANTED_TO_NOBODY", List.of(p.role(), p.label()),
                        "Permission " + p.label() + " of role '" + p.role() + "' is granted to nobody."));
            }
        }
        return out;
    }

    /** Users who can do something their manager cannot (see {@link AccessChecker#exceeds}); the extra privileges are listed. */
    public static List<Finding> aboveManager(Policy policy, AccessChecker access) {
        List<Finding> out = new ArrayList<>();
        for (Map.Entry<String, String> e : policy.users.entrySet()) {
            if (e.getValue() == null) {
                continue;
            }
            Set<String> extra = new TreeSet<>();
            for (Policy.Permission p : policy.permissions) {
                if (access.receives(e.getKey(), p) && access.exceeds(e.getKey(), p, e.getValue())) {
                    extra.add(p.label());
                }
            }
            if (!extra.isEmpty()) {
                out.add(new Finding("MORE_PRIVILEGES_THAN_MANAGER", List.of(e.getKey(), e.getValue()),
                        "User '" + e.getKey() + "' has privileges their manager '" + e.getValue() + "' lacks: "
                                + String.join(", ", extra)));
            }
        }
        return out;
    }
}
