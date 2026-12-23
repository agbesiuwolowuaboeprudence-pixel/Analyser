package com.rbac.analyser.engine.check;

import com.rbac.analyser.domain.model.PermissionRoleAssignment;
import com.rbac.analyser.dto.Finding;
import com.rbac.analyser.dto.Severity;
import com.rbac.analyser.engine.PolicyContext;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Permissions that no role is assigned. */
@Component
public class UnusedPermissionCheck implements Check {

    @Override
    public List<Finding> run(PolicyContext ctx) {
        Set<String> used = ctx.policy().permissionRoleAssignments().stream()
                .map(PermissionRoleAssignment::getPermissionId).collect(Collectors.toSet());
        List<Finding> out = new ArrayList<>();
        ctx.policy().permissions().forEach(p -> {
            if (!used.contains(p.id())) {
                out.add(new Finding("UNUSED_PERMISSION", Severity.LOW,
                        "Permission '" + p.id() + "' is not assigned to any role.",
                        List.of(p.id()), "Delete the permission or assign it to a role."));
            }
        });
        return out;
    }
}
