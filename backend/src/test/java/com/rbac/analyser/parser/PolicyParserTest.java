package com.rbac.analyser.parser;

import com.rbac.analyser.domain.model.Effect;
import com.rbac.analyser.domain.model.Policy;
import com.rbac.analyser.dto.PolicyFormat;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PolicyParserTest {

    private final PolicyParser parser = new PolicyParser();

    @Test
    void parsesJson() {
        String json = """
                {
                  "users": [{"id": "alice", "name": "Alice"}],
                  "roles": [{"id": "viewer", "name": "Viewer"}],
                  "permissions": [{"id": "read", "resource": "doc", "action": "read"}],
                  "userRoleAssignments": [{"id": "1", "userId": "alice", "roleId": "viewer"}],
                  "permissionRoleAssignments": [
                    {"id": "2", "roleId": "viewer", "permissionId": "read", "effect": "DENY"}
                  ],
                  "hierarchy": [{"senior": "viewer", "junior": "guest"}]
                }
                """;

        Policy p = parser.parse(json, PolicyFormat.JSON);

        assertThat(p.users()).hasSize(1);
        assertThat(p.userRoleAssignments().get(0).getUserId()).isEqualTo("alice");
        assertThat(p.userRoleAssignments().get(0).getRoleId()).isEqualTo("viewer");
        assertThat(p.permissionRoleAssignments().get(0).getEffect()).isEqualTo(Effect.DENY);
        assertThat(p.hierarchy()).hasSize(1);
        assertThat(p.sodConstraints()).isEmpty();
    }

    @Test
    void parsesYamlAndDefaultsEffectToAllow() {
        String yaml = """
                roles:
                  - id: viewer
                    name: Viewer
                permissions:
                  - id: read
                    resource: doc
                    action: read
                permissionRoleAssignments:
                  - roleId: viewer
                    permissionId: read
                """;

        Policy p = parser.parse(yaml, PolicyFormat.YAML);

        assertThat(p.roles()).hasSize(1);
        assertThat(p.permissionRoleAssignments().get(0).getEffect()).isEqualTo(Effect.ALLOW);
    }

    @Test
    void rejectsMalformedInput() {
        assertThatThrownBy(() -> parser.parse("{ not json", PolicyFormat.JSON))
                .isInstanceOf(PolicyParseException.class);
    }
}
