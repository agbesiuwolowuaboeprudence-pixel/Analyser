package com.rbac.analyser.engine.check;

import com.rbac.analyser.domain.model.SodConstraint;
import com.rbac.analyser.dto.Finding;
import com.rbac.analyser.dto.Severity;
import com.rbac.analyser.engine.PolicyContext;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** Users who hold, directly or by inheritance, more than one mutually exclusive role. */
@Component
public class SodViolationCheck implements Check {

    @Override
    public List<Finding> run(PolicyContext ctx) {
        List<Finding> out = new ArrayList<>();
        for (SodConstraint c : ctx.policy().sodConstraints()) {
            for (String user : ctx.rolesByUser().keySet()) {
                Set<String> clash = new TreeSet<>(c.mutuallyExclusiveRoles());
                clash.retainAll(ctx.effectiveRolesOf(user));
                if (clash.size() > 1) {
                    List<String> subjects = new ArrayList<>();
                    subjects.add(user);
                    subjects.addAll(clash);
                    out.add(new Finding("SOD_VIOLATION", Severity.CRITICAL,
                            "User '" + user + "' holds mutually exclusive roles " + clash
                                    + " (constraint '" + c.id() + "').",
                            subjects, "Revoke all but one of these roles from '" + user + "'."));
                }
            }
        }
        return out;
    }
}
