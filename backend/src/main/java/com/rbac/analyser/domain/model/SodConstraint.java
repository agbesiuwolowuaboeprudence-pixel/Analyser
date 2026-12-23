package com.rbac.analyser.domain.model;

import java.util.Set;

/** No single user may hold (directly or by inheritance) more than one of these roles. */
public record SodConstraint(String id, String description, Set<String> mutuallyExclusiveRoles) {
    public SodConstraint {
        mutuallyExclusiveRoles = mutuallyExclusiveRoles == null ? Set.of() : Set.copyOf(mutuallyExclusiveRoles);
    }
}
