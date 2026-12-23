package com.rbac.analyser.domain.model;

import java.util.List;

public record Policy(
        List<User> users,
        List<Role> roles,
        List<Permission> permissions,
        List<UserRoleAssignment> userRoleAssignments,
        List<PermissionRoleAssignment> permissionRoleAssignments,
        List<HierarchyEdge> hierarchy,
        List<SodConstraint> sodConstraints) {

    public Policy {
        users = users == null ? List.of() : List.copyOf(users);
        roles = roles == null ? List.of() : List.copyOf(roles);
        permissions = permissions == null ? List.of() : List.copyOf(permissions);
        userRoleAssignments = userRoleAssignments == null ? List.of() : List.copyOf(userRoleAssignments);
        permissionRoleAssignments =
                permissionRoleAssignments == null ? List.of() : List.copyOf(permissionRoleAssignments);
        hierarchy = hierarchy == null ? List.of() : List.copyOf(hierarchy);
        sodConstraints = sodConstraints == null ? List.of() : List.copyOf(sodConstraints);
    }
}
