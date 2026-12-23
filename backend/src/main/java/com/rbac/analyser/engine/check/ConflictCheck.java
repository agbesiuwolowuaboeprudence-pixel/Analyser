package com.rbac.analyser.engine.check;

import com.rbac.analyser.domain.model.Effect;
import com.rbac.analyser.domain.model.Role;
import com.rbac.analyser.dto.Finding;
import com.rbac.analyser.dto.Severity;
import com.rbac.analyser.engine.PolicyContext;
import com.rbac.analyser.engine.PolicyContext.Grant;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Finds the same access ({@code resource:action}) both allowed and denied, either inside a
 * single role (including inherited grants) or only once a user's roles are combined.
 */
@Component
public class ConflictCheck implements Check {

    @Override
    public List<Finding> run(PolicyContext ctx) {
        List<Finding> out = new ArrayList<>();
        Map<String, Set<String>> conflictsByRole = new HashMap<>();

        for (Role r : ctx.policy().roles()) {
            Set<String> keys = conflictingKeys(ctx, ctx.effectiveGrants(r.id()));
            conflictsByRole.put(r.id(), keys);
            for (String key : keys) {
                out.add(new Finding("PERMISSION_CONFLICT", Severity.HIGH,
                        "Role '" + r.id() + "' both allows and denies '" + key + "'.",
                        List.of(r.id(), key),
                        "Keep either the ALLOW or the DENY for '" + key + "' in role '" + r.id() + "'."));
            }
        }

        ctx.rolesByUser().forEach((user, roles) -> {
            Set<Grant> grants = new HashSet<>();
            Set<String> alreadyReported = new HashSet<>();
            for (String role : roles) {
                grants.addAll(ctx.effectiveGrants(role));
                alreadyReported.addAll(conflictsByRole.getOrDefault(role, Set.of()));
            }
            Set<String> keys = conflictingKeys(ctx, grants);
            keys.removeAll(alreadyReported);
            for (String key : keys) {
                out.add(new Finding("PERMISSION_CONFLICT", Severity.HIGH,
                        "User '" + user + "' is both allowed and denied '" + key + "' by different roles.",
                        List.of(user, key),
                        "Decide which role should win for '" + key + "' and drop the other grant."));
            }
        });
        return out;
    }

    private static Set<String> conflictingKeys(PolicyContext ctx, Set<Grant> grants) {
        Map<String, Set<Effect>> effects = new HashMap<>();
        for (Grant g : grants) {
            effects.computeIfAbsent(ctx.accessKey(g.permissionId()), k -> EnumSet.noneOf(Effect.class))
                    .add(g.effect());
        }
        Set<String> keys = new TreeSet<>();
        effects.forEach((key, set) -> {
            if (set.size() > 1) {
                keys.add(key);
            }
        });
        return keys;
    }
}
