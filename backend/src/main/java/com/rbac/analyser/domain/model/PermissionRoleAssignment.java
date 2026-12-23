package com.rbac.analyser.domain.model;

/**
 * Assigns a {@link Permission} to a {@link Role}, either allowing or denying it.
 */
public class PermissionRoleAssignment extends Assignment {

    private Effect effect = Effect.ALLOW;

    public PermissionRoleAssignment() {
    }

    public PermissionRoleAssignment(String id, String roleId, String permissionId) {
        super(id, roleId, permissionId);
    }

    public PermissionRoleAssignment(String id, String roleId, String permissionId, Effect effect) {
        super(id, roleId, permissionId);
        setEffect(effect);
    }

    public String getRoleId() {
        return getSubject();
    }

    public void setRoleId(String roleId) {
        setSubject(roleId);
    }

    public String getPermissionId() {
        return getTarget();
    }

    public void setPermissionId(String permissionId) {
        setTarget(permissionId);
    }

    public Effect getEffect() {
        return effect;
    }

    /** A missing effect means ALLOW. */
    public void setEffect(Effect effect) {
        this.effect = effect == null ? Effect.ALLOW : effect;
    }
}
