package rbac;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Imperative access check: can a user perform an action on a resource at a given hour?
 * <ul>
 *   <li>Roles are inherited through the hierarchy ({@link RoleGraph}).</li>
 *   <li>A deny on the user, or on any role the user holds, always beats an allow.</li>
 *   <li>A timed permission only applies inside its hour window.</li>
 * </ul>
 * Every answer carries a justification: the shortest chain of roles that led to it.
 */
public final class AccessChecker {

    /**
     * The answer to one access question.
     *
     * @param allowed whether access is granted
     * @param chain   the chain used, e.g. {@code [ama, hod_csm, lecturer]}; empty when nothing applied
     * @param rule    the permission or deny label that decided it, or null when nothing applied
     */
    public record Decision(boolean allowed, List<String> chain, String rule) {

        /**
         * The justification in the brief's format, e.g.
         * {@code true, via ama -> hod_csm -> lecturer -> approve(grades_*)}.
         */
        public String explain() {
            if (rule == null) {
                return "false, no permission applies";
            }
            String via = String.join(" -> ", chain) + " -> " + rule;
            return allowed ? "true, via " + via : "false, denied via " + via;
        }
    }

    private final Policy policy;
    private final RoleGraph graph;
    /** Per user, worked out on first use: the permissions of their roles, and the denies on them. */
    private final Map<String, List<Policy.Permission>> permissionsOf = new HashMap<>();
    private final Map<String, List<Policy.Deny>> deniesOf = new HashMap<>();

    /**
     * @param policy the loaded policy
     * @param graph  the role graph built from the same policy
     */
    public AccessChecker(Policy policy, RoleGraph graph) {
        this.policy = policy;
        this.graph = graph;
    }

    /**
     * Decides one access question.
     *
     * @param user     the user id (must be a defined user; check {@code policy.users} first)
     * @param action   the action
     * @param resource the concrete resource
     * @param hour     the hour of day, 0-23
     * @return the decision with its justification
     */
    public Decision decide(String user, String action, String resource, int hour) {
        Decision deny = findDeny(user, action, resource);
        if (deny != null) {
            return deny;
        }
        List<String> best = null;
        Policy.Permission bestPerm = null;
        for (Policy.Permission p : policy.permissions) {
            if (!p.action().equals(action) || !matches(p.resource(), resource) || !inWindow(p, hour)) {
                continue;
            }
            List<String> chain = graph.pathTo(user, p.role());
            if (!chain.isEmpty() && (best == null || chain.size() < best.size())) {
                best = chain;
                bestPerm = p;
            }
        }
        if (bestPerm == null) {
            return new Decision(false, List.of(), null);
        }
        return new Decision(true, best, bestPerm.label());
    }

    /**
     * Every user who can perform {@code action} on {@code resource} at {@code hour}
     * (the "who can delete grades?" question). The matching permissions and denies are
     * found once, then the roles that lead to them; each user then only needs a look at
     * their directly assigned roles.
     * Gives the same answer as {@link #decide} for each user, much faster on large policies.
     *
     * @return the user ids, sorted
     */
    public Set<String> whoCan(String action, String resource, int hour) {
        List<String> allowed = new ArrayList<>();
        for (Policy.Permission p : policy.permissions) {
            if (p.action().equals(action) && matches(p.resource(), resource) && inWindow(p, hour)) {
                allowed.add(p.role());
            }
        }
        Set<String> denied = new HashSet<>(); // users and roles
        for (Policy.Deny d : policy.denies) {
            if (d.action().equals(action) && matches(d.resource(), resource)) {
                denied.add(d.subject());
            }
        }
        Set<String> out = new TreeSet<>();
        Set<String> allowRoles = graph.rolesReaching(allowed);
        Set<String> denyRoles = graph.rolesReaching(denied);
        for (String u : policy.users.keySet()) {
            Set<String> direct = graph.directRoles(u);
            if (!Collections.disjoint(direct, allowRoles) && !denied.contains(u)
                    && Collections.disjoint(direct, denyRoles)) {
                out.add(u);
            }
        }
        return out;
    }

    /**
     * A user's privileges as {@code action(pattern)} labels, ignoring time windows and
     * leaving out any permission that a deny on the user (or one of their roles) fully covers.
     * To compare two users use {@link #exceeds}: labels alone say nothing about wider
     * patterns, hours or partial denies.
     *
     * @param user the user id
     * @return the privilege labels, sorted
     */
    public Set<String> privileges(String user) {
        Set<String> roles = graph.effectiveRoles(user);
        Set<String> out = new TreeSet<>();
        for (Policy.Permission p : policy.permissions) {
            if (roles.contains(p.role()) && !cancelled(user, p.action(), p.resource())) {
                out.add(p.label());
            }
        }
        return out;
    }

    /**
     * Does {@code user} actually receive permission {@code p}? True when the user holds its role
     * and no deny on the user, or on one of their roles, fully covers it.
     *
     * @param user the user id
     * @param p    a permission from the policy
     * @return true when the user effectively has the permission (time windows ignored)
     */
    public boolean receives(String user, Policy.Permission p) {
        return graph.effectiveRoles(user).contains(p.role()) && !cancelled(user, p.action(), p.resource());
    }

    /**
     * Does permission {@code p}, which {@code user} receives, give them access that {@code other}
     * lacks? It does when, at some hour of its window, no permission of {@code other} covers its
     * resource pattern, or when a deny takes part of it away from {@code other} but not from
     * {@code user}.
     *
     * @param user  a user who receives {@code p}
     * @param p     the permission to compare
     * @param other the user to compare with, e.g. the manager
     * @return true when {@code user} can do something through {@code p} that {@code other} cannot
     */
    public boolean exceeds(String user, Policy.Permission p, String other) {
        List<Policy.Permission> covering = permissionsOf(other).stream()
                .filter(q -> q.action().equals(p.action()) && covers(q.resource(), p.resource()))
                .toList();
        for (int h = 0; h < 24; h++) {
            int hour = h;
            if (inWindow(p, hour) && covering.stream().noneMatch(q -> inWindow(q, hour))) {
                return true;
            }
        }
        for (Policy.Deny d : deniesOf(other)) {
            if (!d.action().equals(p.action())) {
                continue;
            }
            // Two patterns overlap only when one covers the other; the narrower one is the overlap.
            String overlap = covers(d.resource(), p.resource()) ? p.resource()
                    : covers(p.resource(), d.resource()) ? d.resource() : null;
            if (overlap != null && !cancelled(user, p.action(), overlap)) {
                return true;
            }
        }
        return false;
    }

    /** True when a deny that applies to the user covers the whole resource pattern. */
    private boolean cancelled(String user, String action, String pattern) {
        for (Policy.Deny d : deniesOf(user)) {
            if (d.action().equals(action) && covers(d.resource(), pattern)) {
                return true;
            }
        }
        return false;
    }

    /** The permissions of every role the user holds, before any deny. */
    private List<Policy.Permission> permissionsOf(String user) {
        return permissionsOf.computeIfAbsent(user, u -> policy.permissions.stream()
                .filter(p -> graph.effectiveRoles(u).contains(p.role())).toList());
    }

    /** The denies on the user or on any role they hold. */
    private List<Policy.Deny> deniesOf(String user) {
        return deniesOf.computeIfAbsent(user, u -> policy.denies.stream()
                .filter(d -> d.subject().equals(u) || graph.effectiveRoles(u).contains(d.subject())).toList());
    }

    /** Is the hour inside the permission's window? A window such as 22-6 crosses midnight. */
    static boolean inWindow(Policy.Permission p, int hour) {
        if (!p.timed()) {
            return true;
        }
        int from = p.fromHour();
        int to = p.toHour();
        return from < to ? hour >= from && hour < to : hour >= from || hour < to;
    }

    /** The deny that applies with the shortest chain, or null when none applies. */
    private Decision findDeny(String user, String action, String resource) {
        Decision best = null;
        for (Policy.Deny d : policy.denies) {
            if (!d.action().equals(action) || !matches(d.resource(), resource)) {
                continue;
            }
            List<String> chain = d.subject().equals(user) ? List.of(user) : graph.pathTo(user, d.subject());
            if (!chain.isEmpty() && (best == null || chain.size() < best.chain().size())) {
                best = new Decision(false, chain, d.label());
            }
        }
        return best;
    }

    // ------------------------------------------------------ resource patterns

    /**
     * Does {@code pattern} match the concrete {@code resource}?
     * {@code grades_*} matches {@code grades_csm281}; {@code *} matches everything.
     *
     * @param pattern  a resource or resource pattern
     * @param resource a concrete resource
     * @return true on a match
     */
    static boolean matches(String pattern, String resource) {
        if (pattern.endsWith("*")) {
            return resource.startsWith(pattern.substring(0, pattern.length() - 1));
        }
        return pattern.equals(resource);
    }

    /**
     * Does pattern {@code outer} cover every resource that pattern {@code inner} can match?
     * Used to tell whether a deny cancels a whole permission.
     *
     * @param outer the wider pattern (e.g. from a deny)
     * @param inner the narrower pattern (e.g. from a permission)
     * @return true when every match of {@code inner} is also a match of {@code outer}
     */
    static boolean covers(String outer, String inner) {
        if (outer.endsWith("*")) {
            String prefix = outer.substring(0, outer.length() - 1);
            String innerFixed = inner.endsWith("*") ? inner.substring(0, inner.length() - 1) : inner;
            return innerFixed.startsWith(prefix);
        }
        return outer.equals(inner);
    }
}
