package com.rbac.analyser.engine;

import com.rbac.analyser.domain.model.Effect;
import com.rbac.analyser.domain.model.HierarchyEdge;
import com.rbac.analyser.domain.model.Permission;
import com.rbac.analyser.domain.model.PermissionRoleAssignment;
import com.rbac.analyser.domain.model.Policy;
import com.rbac.analyser.domain.model.Role;
import com.rbac.analyser.domain.model.SodConstraint;
import com.rbac.analyser.domain.model.User;
import com.rbac.analyser.domain.model.UserRoleAssignment;
import com.rbac.analyser.dto.Finding;
import com.rbac.analyser.dto.Severity;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class PolicyAnalysisEngineTest {

    private final PolicyAnalysisEngine engine = PolicyAnalysisEngine.withDefaultChecks();

    private static Permission perm(String id, String resource, String action) {
        return new Permission(id, resource, action);
    }

    private static Role role(String id) {
        return new Role(id, id);
    }

    private static UserRoleAssignment ur(String user, String role) {
        return new UserRoleAssignment(user + "-" + role, user, role);
    }

    private static PermissionRoleAssignment pr(String role, String permission) {
        return new PermissionRoleAssignment(role + "-" + permission, role, permission);
    }

    private static PermissionRoleAssignment deny(String role, String permission) {
        return new PermissionRoleAssignment(role + "-" + permission + "-deny", role, permission, Effect.DENY);
    }

    private static List<String> types(List<Finding> findings) {
        return findings.stream().map(Finding::type).toList();
    }

    @Test
    void cleanPolicyHasNoFindings() {
        Policy p = new Policy(
                List.of(new User("alice", "Alice")),
                List.of(role("viewer")),
                List.of(perm("read", "doc", "read")),
                List.of(ur("alice", "viewer")),
                List.of(pr("viewer", "read")),
                List.of(), List.of());

        assertThat(engine.analyse(p)).isEmpty();
    }

    @Test
    void detectsOrphanRoleOrphanUserAndUnusedPermission() {
        Policy p = new Policy(
                List.of(new User("alice", "Alice"), new User("nobody", "Nobody")),
                List.of(role("viewer"), role("ghost")),
                List.of(perm("read", "doc", "read"), perm("purge", "doc", "delete")),
                List.of(ur("alice", "viewer")),
                List.of(pr("viewer", "read")),
                List.of(), List.of());

        assertThat(types(engine.analyse(p)))
                .containsExactlyInAnyOrder("ORPHAN_ROLE", "ORPHAN_USER", "UNUSED_PERMISSION");
    }

    @Test
    void detectsRedundantPermissionViaHierarchy() {
        Policy p = new Policy(
                List.of(),
                List.of(role("viewer"), role("editor")),
                List.of(perm("read", "doc", "read")),
                List.of(ur("alice", "editor")),
                List.of(pr("viewer", "read"), pr("editor", "read")),
                List.of(new HierarchyEdge("editor", "viewer")), List.of());

        assertThat(types(engine.analyse(p))).contains("REDUNDANT_PERMISSION");
    }

    @Test
    void detectsRedundantAssignment() {
        Policy p = new Policy(
                List.of(),
                List.of(role("viewer"), role("editor")),
                List.of(perm("read", "doc", "read"), perm("write", "doc", "write")),
                List.of(ur("alice", "editor"), ur("alice", "viewer")),
                List.of(pr("viewer", "read"), pr("editor", "write")),
                List.of(new HierarchyEdge("editor", "viewer")), List.of());

        assertThat(types(engine.analyse(p))).containsExactly("REDUNDANT_ASSIGNMENT");
    }

    @Test
    void detectsSodViolationIncludingInheritedRoles() {
        Policy p = new Policy(
                List.of(),
                List.of(role("payer"), role("approver"), role("boss")),
                List.of(perm("pay", "invoice", "pay"), perm("approve", "invoice", "approve")),
                List.of(ur("bob", "boss"), ur("bob", "payer")),
                List.of(pr("payer", "pay"), pr("approver", "approve")),
                List.of(new HierarchyEdge("boss", "approver")),
                List.of(new SodConstraint("sod-1", "Pay vs approve", Set.of("payer", "approver"))));

        assertThat(engine.analyse(p))
                .filteredOn(f -> f.type().equals("SOD_VIOLATION"))
                .singleElement()
                .satisfies(f -> assertThat(f.severity()).isEqualTo(Severity.CRITICAL));
    }

    @Test
    void detectsDuplicateRoles() {
        Policy p = new Policy(
                List.of(),
                List.of(role("a"), role("b")),
                List.of(perm("read", "doc", "read")),
                List.of(ur("alice", "a"), ur("bob", "b")),
                List.of(pr("a", "read"), pr("b", "read")),
                List.of(), List.of());

        assertThat(types(engine.analyse(p))).containsExactly("DUPLICATE_ROLES");
    }

    @Test
    void detectsConflictInsideOneRole() {
        Policy p = new Policy(
                List.of(),
                List.of(role("editor")),
                List.of(perm("read", "doc", "read")),
                List.of(ur("alice", "editor")),
                List.of(pr("editor", "read"), deny("editor", "read")),
                List.of(), List.of());

        assertThat(engine.analyse(p))
                .filteredOn(f -> f.type().equals("PERMISSION_CONFLICT"))
                .singleElement()
                .satisfies(f -> assertThat(f.subjects()).containsExactly("editor", "doc:read"));
    }

    @Test
    void detectsConflictAcrossARolesOfOneUser() {
        // Two different permission ids that describe the same access (doc:read).
        Policy p = new Policy(
                List.of(),
                List.of(role("reader"), role("restricted")),
                List.of(perm("p1", "doc", "read"), perm("p2", "doc", "read")),
                List.of(ur("alice", "reader"), ur("alice", "restricted")),
                List.of(pr("reader", "p1"), deny("restricted", "p2")),
                List.of(), List.of());

        assertThat(engine.analyse(p))
                .filteredOn(f -> f.type().equals("PERMISSION_CONFLICT"))
                .singleElement()
                .satisfies(f -> assertThat(f.subjects()).containsExactly("alice", "doc:read"));
    }

    @Test
    void detectsDanglingReferencesAndHierarchyCycle() {
        Policy p = new Policy(
                List.of(),
                List.of(role("a"), role("b")),
                List.of(perm("read", "doc", "read")),
                List.of(ur("alice", "missing")),
                List.of(pr("a", "read")),
                List.of(new HierarchyEdge("a", "b"), new HierarchyEdge("b", "a")), List.of());

        assertThat(types(engine.analyse(p))).contains("DANGLING_REFERENCE", "HIERARCHY_CYCLE");
    }

    @Test
    void findingsAreSortedMostSevereFirst() {
        Policy p = new Policy(
                List.of(),
                List.of(role("payer"), role("approver"), role("ghost")),
                List.of(perm("pay", "invoice", "pay"), perm("approve", "invoice", "approve")),
                List.of(ur("bob", "payer"), ur("bob", "approver")),
                List.of(pr("payer", "pay"), pr("approver", "approve")),
                List.of(),
                List.of(new SodConstraint("sod-1", "Pay vs approve", Set.of("payer", "approver"))));

        List<Finding> findings = engine.analyse(p);

        assertThat(findings).isNotEmpty();
        assertThat(findings.get(0).severity()).isEqualTo(Severity.CRITICAL);
        assertThat(findings).extracting(Finding::severity).isSortedAccordingTo(
                java.util.Comparator.reverseOrder());
    }
}
