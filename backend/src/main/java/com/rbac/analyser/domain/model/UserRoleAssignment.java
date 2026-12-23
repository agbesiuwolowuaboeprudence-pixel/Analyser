package com.rbac.analyser.domain.model;

/**
 * Assigns a {@link Role} to a {@code user}.
 */
public class UserRoleAssignment extends Assignment {

    public UserRoleAssignment() {
    }

    public UserRoleAssignment(String id, String userId, String roleId) {
        super(id, userId, roleId);
    }

    public String getUserId() {
        return getSubject();
    }

    public void setUserId(String userId) {
        setSubject(userId);
    }

    public String getRoleId() {
        return getTarget();
    }

    public void setRoleId(String roleId) {
        setTarget(roleId);
    }
}
