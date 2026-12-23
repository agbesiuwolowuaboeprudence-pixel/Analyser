package com.rbac.analyser.engine;

import com.rbac.analyser.domain.model.Policy;
import com.rbac.analyser.dto.Finding;
import com.rbac.analyser.engine.check.Check;
import com.rbac.analyser.engine.check.ConflictCheck;
import com.rbac.analyser.engine.check.IntegrityCheck;
import com.rbac.analyser.engine.check.OrphanCheck;
import com.rbac.analyser.engine.check.RedundancyCheck;
import com.rbac.analyser.engine.check.RoleExplosionCheck;
import com.rbac.analyser.engine.check.SodViolationCheck;
import com.rbac.analyser.engine.check.UnusedPermissionCheck;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

/** Runs every registered {@link Check} and returns findings, most severe first. */
@Component
public class PolicyAnalysisEngine {

    private static final Comparator<Finding> ORDER = Comparator
            .comparing(Finding::severity, Comparator.reverseOrder())
            .thenComparing(Finding::type)
            .thenComparing(Finding::message);

    private final List<Check> checks;

    public PolicyAnalysisEngine(List<Check> checks) {
        this.checks = checks;
    }

    /** For tests and non-Spring use. */
    public static PolicyAnalysisEngine withDefaultChecks() {
        return new PolicyAnalysisEngine(List.of(
                new IntegrityCheck(), new ConflictCheck(), new SodViolationCheck(),
                new RedundancyCheck(), new RoleExplosionCheck(), new OrphanCheck(),
                new UnusedPermissionCheck()));
    }

    public List<Finding> analyse(Policy policy) {
        PolicyContext ctx = new PolicyContext(policy);
        return checks.stream()
                .flatMap(c -> c.run(ctx).stream())
                .sorted(ORDER)
                .toList();
    }
}
