package com.rbac.analyser.engine.check;

import com.rbac.analyser.domain.model.Role;
import com.rbac.analyser.domain.model.User;
import com.rbac.analyser.dto.Finding;
import com.rbac.analyser.dto.Severity;
import com.rbac.analyser.engine.PolicyContext;
import com.rbac.analyser.engine.PolicyContext.Grant;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Roles with identical effective permissions, and far more roles than users. */
@Component
public class RoleExplosionCheck implements Check {

    static final int MIN_ROLES = 10;

    @Override
    public List<Finding> run(PolicyContext ctx) {
        List<Finding> out = new ArrayList<>();

        Map<Set<Grant>, List<String>> byGrants = new LinkedHashMap<>();
        for (Role r : ctx.policy().roles()) {
            Set<Grant> effective = ctx.effectiveGrants(r.id());
            if (!effective.isEmpty()) {
                byGrants.computeIfAbsent(effective, k -> new ArrayList<>()).add(r.id());
            }
        }
        byGrants.values().stream().filter(l -> l.size() > 1).forEach(l ->
                out.add(new Finding("DUPLICATE_ROLES", Severity.MEDIUM,
                        "Roles " + l + " have identical effective permissions.",
                        l, "Merge these roles into one.")));

        Set<String> users = new HashSet<>(ctx.rolesByUser().keySet());
        ctx.policy().users().stream().map(User::id).forEach(users::add);
        int roleCount = ctx.policy().roles().size();
        if (roleCount >= MIN_ROLES && roleCount > users.size()) {
            out.add(new Finding("ROLE_EXPLOSION", Severity.MEDIUM,
                    roleCount + " roles for only " + users.size() + " users.",
                    List.of(), "Consolidate roles or share permissions through the hierarchy."));
        }
        return out;
    }
}
