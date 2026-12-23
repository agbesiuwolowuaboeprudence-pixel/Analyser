package com.rbac.analyser.domain.model;

/** A named role. Its permissions live in {@link PermissionRoleAssignment}s. */
public record Role(String id, String name) {
}
