<<<<<<< HEAD
# RBAC Policy Analyser

Analyses role-based access control policies (JSON or YAML) and reports findings with
a severity and a suggested fix.

## Checks

| Type | Severity | What it finds |
|---|---|---|
| `SOD_VIOLATION` | CRITICAL | A user holds mutually exclusive roles (directly or via inheritance) |
| `PERMISSION_CONFLICT` | HIGH | Same `resource:action` both ALLOWed and DENYed, in one role or across a user's roles |
| `HIERARCHY_CYCLE` | HIGH | A role inherits from itself |
| `DANGLING_REFERENCE` | MEDIUM | Assignment/hierarchy points at an unknown user, role or permission |
| `REDUNDANT_PERMISSION` | MEDIUM | Role grants directly what it already inherits |
| `DUPLICATE_ROLES` / `ROLE_EXPLOSION` | MEDIUM | Roles with identical effective permissions; far more roles than users |
| `REDUNDANT_ASSIGNMENT` | LOW | User holds a role directly and via a senior role |
| `ORPHAN_ROLE` / `UNUSED_PERMISSION` | LOW | Role nobody holds; permission no role has |
| `ORPHAN_USER` | INFO | User with no roles |

## Layout

```
backend/   Java 17 + Spring Boot 3.3
  domain/model   User, Role, Permission, UserRoleAssignment, PermissionRoleAssignment (ALLOW/DENY),
                 HierarchyEdge, SodConstraint, Policy
  parser         JSON/YAML -> Policy
  engine         PolicyAnalysisEngine + PolicyContext; one class per rule in engine/check
  service        parse -> analyse
  controller     POST /api/policies/analyse
frontend/  React 18 + Vite (upload/paste panel + results)
```

To add a rule: implement `Check` in `engine/check` and annotate it `@Component`.

## Policy format

```yaml
users:        [{ id: alice, name: Alice }]
roles:        [{ id: viewer, name: Viewer }]
permissions:  [{ id: invoice.read, resource: invoice, action: read }]
userRoleAssignments:       [{ userId: alice, roleId: viewer }]
permissionRoleAssignments: [{ roleId: viewer, permissionId: invoice.read, effect: ALLOW }]  # effect defaults to ALLOW
hierarchy:                 [{ senior: editor, junior: viewer }]   # senior inherits junior
sodConstraints:            [{ id: sod-1, mutuallyExclusiveRoles: [payer, approver] }]
```

## Run

```bash
cd backend  && mvn spring-boot:run     # http://localhost:8080   (mvn test to run tests)
cd frontend && npm install && npm run dev   # http://localhost:5173, proxies /api -> :8080
```

API: `POST /api/policies/analyse` with `{ "format": "JSON" | "YAML", "content": "<policy text>" }`
returns `{ findings: [...], summary: { SEVERITY: count } }`; malformed input returns 400 `{ error }`.

## Next
- [ ] Decide what to persist, then wire Postgres (see `docker-compose.yml`)
- [ ] Configurable severities / thresholds
- [ ] Policy diff (compare two versions)
=======
# Analyser
>>>>>>> 39158fb3ed8cd1a76017018ab8ec1916cc485c96
