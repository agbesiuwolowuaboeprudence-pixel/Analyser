package com.rbac.analyser.engine;

import com.rbac.analyser.domain.model.Effect;
import com.rbac.analyser.domain.model.HierarchyEdge;
import com.rbac.analyser.domain.model.Permission;
import com.rbac.analyser.domain.model.PermissionRoleAssignment;
import com.rbac.analyser.domain.model.Policy;
import com.rbac.analyser.domain.model.Role;
import com.rbac.analyser.domain.model.UserRoleAssignment;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** Pre-computed lookups over a {@link Policy}, shared by all checks. */
public final class PolicyContext {

    /** A permission granted (ALLOW) or withheld (DENY) by a role. */
    public record Grant(String permissionId, Effect effect) {
    }

    private final Policy policy;
    private final Map<String, Role> roles = new LinkedHashMap<>();
    private final Map<String, Permission> permissions = new LinkedHashMap<>();
    private final Map<String, Set<String>> juniors = new HashMap<>();
    private final Map<String, Set<String>> seniors = new HashMap<>();
    private final Map<String, Set<Grant>> ownGrants = new HashMap<>();
    private final Map<String, Set<String>> rolesByUser = new TreeMap<>();

    public PolicyContext(Policy policy) {
        this.policy = policy;
        policy.roles().forEach(r -> roles.put(r.id(), r));
        policy.permissions().forEach(p -> permissions.put(p.id(), p));
        for (HierarchyEdge e : policy.hierarchy()) {
            juniors.computeIfAbsent(e.senior(), k -> new LinkedHashSet<>()).add(e.junior());
            seniors.computeIfAbsent(e.junior(), k -> new LinkedHashSet<>()).add(e.senior());
        }
        for (PermissionRoleAssignment a : policy.permissionRoleAssignments()) {
            ownGrants.computeIfAbsent(a.getRoleId(), k -> new LinkedHashSet<>())
                    .add(new Grant(a.getPermissionId(), a.getEffect()));
        }
        for (UserRoleAssignment a : policy.userRoleAssignments()) {
            rolesByUser.computeIfAbsent(a.getUserId(), k -> new TreeSet<>()).add(a.getRoleId());
        }
    }

    public Policy policy() {
        return policy;
    }

    public boolean hasRole(String roleId) {
        return roles.containsKey(roleId);
    }

    public boolean hasPermission(String permissionId) {
        return permissions.containsKey(permissionId);
    }

    public Set<String> juniors(String roleId) {
        return juniors.getOrDefault(roleId, Set.of());
    }

    public Set<String> seniors(String roleId) {
        return seniors.getOrDefault(roleId, Set.of());
    }

    /** Every role reachable below {@code roleId} in the hierarchy, excluding itself. */
    public Set<String> allJuniors(String roleId) {
        Set<String> seen = reachable(roleId);
        seen.remove(roleId);
        return seen;
    }

    /** True if the role can reach itself through the hierarchy (a cycle). */
    public boolean inCycle(String roleId) {
        return reachable(roleId).contains(roleId);
    }

    private Set<String> reachable(String roleId) {
        Set<String> seen = new LinkedHashSet<>();
        Deque<String> stack = new ArrayDeque<>(juniors(roleId));
        while (!stack.isEmpty()) {
            String next = stack.pop();
            if (seen.add(next)) {
                stack.addAll(juniors(next));
            }
        }
        return seen;
    }

    public Set<Grant> ownGrants(String roleId) {
        return ownGrants.getOrDefault(roleId, Set.of());
    }

    /** The role's own grants plus everything inherited from junior roles. */
    public Set<Grant> effectiveGrants(String roleId) {
        Set<Grant> out = new HashSet<>(ownGrants(roleId));
        allJuniors(roleId).forEach(j -> out.addAll(ownGrants(j)));
        return out;
    }

    /** user id -> directly assigned role ids (sorted). */
    public Map<String, Set<String>> rolesByUser() {
        return rolesByUser;
    }

    /** Directly assigned roles plus every role inherited from them. */
    public Set<String> effectiveRolesOf(String userId) {
        Set<String> direct = rolesByUser.getOrDefault(userId, Set.of());
        Set<String> out = new HashSet<>(direct);
        direct.forEach(r -> out.addAll(allJuniors(r)));
        return out;
    }

    /** "resource:action" for a permission, or its id if the permission is undefined. */
    public String accessKey(String permissionId) {
        Permission p = permissions.get(permissionId);
        return p == null ? permissionId : p.resource() + ":" + p.action();
    }
}
