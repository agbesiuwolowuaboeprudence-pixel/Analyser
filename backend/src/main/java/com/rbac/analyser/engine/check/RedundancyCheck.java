package com.rbac.analyser.engine.check;

import com.rbac.analyser.domain.model.Role;
import com.rbac.analyser.dto.Finding;
import com.rbac.analyser.dto.Severity;
import com.rbac.analyser.engine.PolicyContext;
import com.rbac.analyser.engine.PolicyContext.Grant;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** Grants already inherited from a junior role, and user assignments covered by inheritance. */
@Component
public class RedundancyCheck implements Check {

    @Override
    public List<Finding> run(PolicyContext ctx) {
        List<Finding> out = new ArrayList<>();

        for (Role r : ctx.policy().roles()) {
            Set<Grant> inherited = new HashSet<>();
            ctx.allJuniors(r.id()).forEach(j -> inherited.addAll(ctx.ownGrants(j)));
            ctx.ownGrants(r.id()).stream()
                    .filter(inherited::contains)
                    .sorted(Comparator.comparing(Grant::permissionId))
                    .forEach(g -> out.add(new Finding("REDUNDANT_PERMISSION", Severity.MEDIUM,
                            "Role '" + r.id() + "' assigns " + g.effect() + " '" + g.permissionId()
                                    + "' directly but already inherits it.",
                            List.of(r.id(), g.permissionId()),
                            "Remove '" + g.permissionId() + "' from role '" + r.id() + "'.")));
        }

        ctx.rolesByUser().forEach((user, roles) -> {
            for (String role : roles) {
                for (String junior : new TreeSet<>(ctx.allJuniors(role))) {
                    if (roles.contains(junior)) {
                        out.add(new Finding("REDUNDANT_ASSIGNMENT", Severity.LOW,
                                "User '" + user + "' has '" + junior + "' directly and via '" + role + "'.",
                                List.of(user, role, junior),
                                "Remove the direct assignment of '" + junior + "'."));
                    }
                }
            }
        });
        return out;
    }
}
