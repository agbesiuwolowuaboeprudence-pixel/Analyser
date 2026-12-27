package rbac;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * The role hierarchy and user assignments as an explicit graph (maps and sets), with
 * breadth-first traversal. This is the imperative counterpart of the transitive closure
 * that the Prolog version computes with tabling.
 */
public final class RoleGraph {

    private final Map<String, Set<String>> juniors = new HashMap<>();
    private final Map<String, Set<String>> seniors = new HashMap<>();
    private final Map<String, Set<String>> directRoles = new LinkedHashMap<>();
    private final Map<String, Set<String>> effective = new HashMap<>();
    private final Set<String> roles;
    private final Set<String> users;

    /**
     * Builds the graph from a loaded policy.
     *
     * @param policy the policy
     */
    public RoleGraph(Policy policy) {
        this.roles = policy.roles;
        this.users = policy.users.keySet();
        for (Policy.Edge e : policy.inherits) {
            juniors.computeIfAbsent(e.senior(), k -> new LinkedHashSet<>()).add(e.junior());
            seniors.computeIfAbsent(e.junior(), k -> new LinkedHashSet<>()).add(e.senior());
        }
        for (String u : users) {
            directRoles.put(u, new LinkedHashSet<>());
        }
        for (Policy.Assignment a : policy.assignments) {
            directRoles.computeIfAbsent(a.user(), k -> new LinkedHashSet<>()).add(a.role());
        }
    }

    /** Roles assigned directly to {@code user}; empty for an unknown user. */
    public Set<String> directRoles(String user) {
        return directRoles.getOrDefault(user, Set.of());
    }

    /** Roles directly below {@code role} in the hierarchy. */
    public Set<String> juniors(String role) {
        return juniors.getOrDefault(role, Set.of());
    }

    /**
     * Every role a user holds, directly or through inheritance. A visited set stops
     * the traversal from looping forever on a cyclic hierarchy. Each user's roles are
     * worked out once and remembered, because the analyses ask for them many times.
     *
     * @param user the user id
     * @return the user's effective roles (read-only)
     */
    public Set<String> effectiveRoles(String user) {
        return effective.computeIfAbsent(user, u -> Collections.unmodifiableSet(findEffectiveRoles(u)));
    }

    private Set<String> findEffectiveRoles(String user) {
        Set<String> seen = new LinkedHashSet<>();
        Deque<String> queue = new ArrayDeque<>(directRoles(user));
        while (!queue.isEmpty()) {
            String r = queue.poll();
            if (seen.add(r)) {
                queue.addAll(juniors(r));
            }
        }
        return seen;
    }

    /**
     * The given roles plus every role above them: whoever is assigned one of the returned
     * roles holds at least one of {@code targets}. One walk up the hierarchy answers this
     * for all users at once.
     *
     * @param targets the roles to start from
     * @return the targets and all their senior roles
     */
    public Set<String> rolesReaching(Collection<String> targets) {
        Set<String> seen = new LinkedHashSet<>();
        Deque<String> queue = new ArrayDeque<>(targets);
        while (!queue.isEmpty()) {
            String r = queue.poll();
            if (seen.add(r)) {
                queue.addAll(seniors.getOrDefault(r, Set.of()));
            }
        }
        return seen;
    }

    /**
     * Shortest chain from a user to a role they hold, e.g. {@code [ama, hod_csm, lecturer]}.
     * Roles are visited in alphabetical order, so among equally short chains the
     * alphabetically first one is returned (the Prolog version does the same).
     *
     * @param user the user id
     * @param role the target role
     * @return the chain starting with the user, or an empty list when the user does not hold the role
     */
    public List<String> pathTo(String user, String role) {
        // A directly assigned role has a null parent. The user is not stored as the parent,
        // because a user and a role may share a name (user dean with role dean).
        Map<String, String> parent = new HashMap<>();
        Deque<String> queue = new ArrayDeque<>();
        for (String r : new TreeSet<>(directRoles(user))) {
            parent.put(r, null);
            queue.add(r);
        }
        while (!queue.isEmpty()) {
            String r = queue.poll();
            if (r.equals(role)) {
                List<String> path = new ArrayList<>();
                for (String n = r; n != null; n = parent.get(n)) {
                    path.add(n);
                }
                path.add(user);
                Collections.reverse(path);
                return path;
            }
            for (String j : new TreeSet<>(juniors(r))) {
                if (!parent.containsKey(j)) {
                    parent.put(j, r);
                    queue.add(j);
                }
            }
        }
        return List.of();
    }

    /** Users who hold {@code role} directly or through inheritance, sorted. */
    public Set<String> holders(String role) {
        Set<String> out = new TreeSet<>();
        for (String u : directRoles.keySet()) {
            if (effectiveRoles(u).contains(role)) {
                out.add(u);
            }
        }
        return out;
    }

    /**
     * Every inheritance cycle, reported once each. Uses Tarjan's strongly-connected-components
     * algorithm; each component with more than one role, or a role that inherits from itself,
     * is one cycle. The returned path starts and ends at the alphabetically first role,
     * e.g. {@code [a, b, a]}.
     *
     * @return one path per cycle
     */
    public List<List<String>> cycles() {
        List<List<String>> out = new ArrayList<>();
        for (Set<String> scc : stronglyConnected()) {
            String start = new TreeSet<>(scc).first();
            boolean selfLoop = juniors(start).contains(start);
            if (scc.size() > 1 || selfLoop) {
                out.add(cycleThrough(start, scc));
            }
        }
        out.sort((x, y) -> x.get(0).compareTo(y.get(0)));
        return out;
    }

    /** Breadth-first search inside one component from {@code start} back to itself. */
    private List<String> cycleThrough(String start, Set<String> scc) {
        Map<String, String> parent = new HashMap<>();
        Deque<String> queue = new ArrayDeque<>();
        queue.add(start);
        while (!queue.isEmpty()) {
            String r = queue.poll();
            for (String j : new TreeSet<>(juniors(r))) {
                if (!scc.contains(j)) {
                    continue;
                }
                if (j.equals(start)) {
                    List<String> path = new ArrayList<>();
                    path.add(start);
                    for (String n = r; !n.equals(start); n = parent.get(n)) {
                        path.add(n);
                    }
                    if (path.size() > 1) {
                        Collections.reverse(path.subList(1, path.size()));
                    }
                    path.add(start);
                    return path;
                }
                if (!parent.containsKey(j)) {
                    parent.put(j, r);
                    queue.add(j);
                }
            }
        }
        return List.of(start, start);
    }

    // Tarjan's algorithm. Plain recursion is fine for a few hundred roles.
    private int index;
    private final Map<String, Integer> idx = new HashMap<>();
    private final Map<String, Integer> low = new HashMap<>();
    private final Deque<String> stack = new ArrayDeque<>();
    private final Set<String> onStack = new LinkedHashSet<>();
    private final List<Set<String>> components = new ArrayList<>();

    private List<Set<String>> stronglyConnected() {
        index = 0;
        idx.clear();
        low.clear();
        stack.clear();
        onStack.clear();
        components.clear();
        for (String r : roles) {
            if (!idx.containsKey(r)) {
                strongConnect(r);
            }
        }
        return components;
    }

    private void strongConnect(String v) {
        idx.put(v, index);
        low.put(v, index);
        index++;
        stack.push(v);
        onStack.add(v);
        for (String w : juniors(v)) {
            if (!idx.containsKey(w)) {
                strongConnect(w);
                low.put(v, Math.min(low.get(v), low.get(w)));
            } else if (onStack.contains(w)) {
                low.put(v, Math.min(low.get(v), idx.get(w)));
            }
        }
        if (low.get(v).equals(idx.get(v))) {
            Set<String> scc = new LinkedHashSet<>();
            String w;
            do {
                w = stack.pop();
                onStack.remove(w);
                scc.add(w);
            } while (!w.equals(v));
            components.add(scc);
        }
    }
}
