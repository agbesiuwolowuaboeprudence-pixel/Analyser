package com.rbac.analyser.engine.check;

import com.rbac.analyser.domain.model.HierarchyEdge;
import com.rbac.analyser.domain.model.PermissionRoleAssignment;
import com.rbac.analyser.domain.model.Role;
import com.rbac.analyser.domain.model.User;
import com.rbac.analyser.domain.model.UserRoleAssignment;
import com.rbac.analyser.dto.Finding;
import com.rbac.analyser.dto.Severity;
import com.rbac.analyser.engine.PolicyContext;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** References to things that don't exist, and cycles in the role hierarchy. */
@Component
public class IntegrityCheck implements Check {

    @Override
    public List<Finding> run(PolicyContext ctx) {
        List<Finding> out = new ArrayList<>();
        Set<String> knownUsers = ctx.policy().users().stream().map(User::id).collect(Collectors.toSet());

        for (UserRoleAssignment a : ctx.policy().userRoleAssignments()) {
            if (!ctx.hasRole(a.getRoleId())) {
                out.add(dangling("Assignment of user '" + a.getUserId() + "' references unknown role '"
                        + a.getRoleId() + "'.", a.getUserId(), a.getRoleId()));
            }
            // Users are optional in a policy; only check them when the policy lists any.
            if (!knownUsers.isEmpty() && !knownUsers.contains(a.getUserId())) {
                out.add(dangling("Role assignment references unknown user '" + a.getUserId() + "'.",
                        a.getUserId(), a.getRoleId()));
            }
        }
        for (PermissionRoleAssignment a : ctx.policy().permissionRoleAssignments()) {
            if (!ctx.hasRole(a.getRoleId())) {
                out.add(dangling("Permission assignment references unknown role '" + a.getRoleId() + "'.",
                        a.getRoleId(), a.getPermissionId()));
            }
            if (!ctx.hasPermission(a.getPermissionId())) {
                out.add(dangling("Role '" + a.getRoleId() + "' references unknown permission '"
                        + a.getPermissionId() + "'.", a.getRoleId(), a.getPermissionId()));
            }
        }
        for (HierarchyEdge e : ctx.policy().hierarchy()) {
            for (String id : List.of(e.senior(), e.junior())) {
                if (!ctx.hasRole(id)) {
                    out.add(dangling("Hierarchy edge " + e.senior() + " -> " + e.junior()
                            + " references unknown role '" + id + "'.", e.senior(), e.junior()));
                }
            }
        }
        for (Role r : ctx.policy().roles()) {
            if (ctx.inCycle(r.id())) {
                out.add(new Finding("HIERARCHY_CYCLE", Severity.HIGH,
                        "Role '" + r.id() + "' inherits from itself through the hierarchy.",
                        List.of(r.id()), "Break the cycle by removing one of the hierarchy edges."));
            }
        }
        return out;
    }

    private static Finding dangling(String message, String... subjects) {
        return new Finding("DANGLING_REFERENCE", Severity.MEDIUM, message, List.of(subjects),
                "Fix the id or remove the entry.");
    }
}
