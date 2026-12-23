package com.rbac.analyser.engine.check;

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

/** Roles nobody holds and that sit outside the hierarchy, and users with no roles. */
@Component
public class OrphanCheck implements Check {

    @Override
    public List<Finding> run(PolicyContext ctx) {
        List<Finding> out = new ArrayList<>();
        Set<String> assignedRoles = ctx.policy().userRoleAssignments().stream()
                .map(UserRoleAssignment::getRoleId).collect(Collectors.toSet());

        for (Role r : ctx.policy().roles()) {
            boolean inHierarchy = !ctx.juniors(r.id()).isEmpty() || !ctx.seniors(r.id()).isEmpty();
            if (!assignedRoles.contains(r.id()) && !inHierarchy) {
                out.add(new Finding("ORPHAN_ROLE", Severity.LOW,
                        "Role '" + r.id() + "' is not assigned to any user and is not part of the hierarchy.",
                        List.of(r.id()), "Remove the role or assign it to a user."));
            }
        }
        for (User u : ctx.policy().users()) {
            if (!ctx.rolesByUser().containsKey(u.id())) {
                out.add(new Finding("ORPHAN_USER", Severity.INFO,
                        "User '" + u.id() + "' has no roles.",
                        List.of(u.id()), "Assign a role or remove the user."));
            }
        }
        return out;
    }
}
