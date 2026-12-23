package com.rbac.analyser.engine.check;

import com.rbac.analyser.dto.Finding;
import com.rbac.analyser.engine.PolicyContext;

import java.util.List;

/** One self-contained analysis rule. Register new rules by adding a {@code @Component}. */
public interface Check {
    List<Finding> run(PolicyContext ctx);
}
