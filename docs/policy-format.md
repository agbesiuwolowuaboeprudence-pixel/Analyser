# Policy format

A policy is **one CSV file**. Each line is one fact: the fact type, then its values.
Facts can appear in any order. Blank lines and lines starting with `#` are ignored.
Values may be quoted (`"a, b"`). Both the Prolog system and the Java checker read this format.
Example: [`samples/scenarios.csv`](../samples/scenarios.csv).

| Fact | Values | Example | Meaning |
|---|---|---|---|
| `user` | user, manager (optional) | `user,ama,dean` | A user; the manager must be another user. |
| `role` | role | `role,lecturer` | A role. |
| `inherits` | senior role, junior role | `inherits,hod_csm,lecturer` | The senior role gets all of the junior role's permissions. |
| `assign` | user, role | `assign,ama,hod_csm` | A role assigned directly to a user. |
| `permission` | role, action, resource, from_hour, to_hour | `permission,lecturer,approve,grades_*` | The role may perform the action on the resource. The two hours are optional. |
| `deny` | user or role, action, resource | `deny,student,approve,grades_*` | Explicit deny. |
| `sod` | role, role | `sod,exam_officer,student` | No user may hold both roles. |
| `sensitive` | action, resource | `sensitive,approve,grades_*` | Listed in the sensitive-action report. |

## Rules

- **Resources:** a resource ending in `*` is a pattern. `grades_*` matches `grades_csm281`; `*` matches
  everything. Anything else must match exactly.
- **Inheritance:** a user holds every role assigned to them plus every role below those in the hierarchy.
- **Deny overrides allow:** if a deny applies to the user, or to any role they hold (including inherited
  roles), access is denied whatever permissions exist.
- **Time of day:** `permission,exam_officer,publish,timetable_*,8,17` applies from 08:00 (inclusive) to
  17:00 (exclusive). A window such as `22,6` crosses midnight. Denies have no time window.
- **Justification:** the shortest chain of roles that led to the answer, e.g.
  `true, via ama -> hod_csm -> lecturer -> approve(grades_*)`. When several chains are equally
  short, the alphabetically first wins; when several facts give equally short chains, the first in the
  file wins. A deny is chosen the same way.
- **Resource left open:** asking `can(ama, A, R)` with no resource lists the permission patterns the
  user receives at that hour, leaving out any that a deny fully covers.
- **Sensitive-action report:** a user is listed for a sensitive `action,pattern` when they receive a
  permission for that action whose resource pattern overlaps it, at any hour.
- **More privileges than their manager:** a user is reported, with the `action(resource)` permissions
  responsible, when a permission they receive lets them do something their manager cannot do: at some
  hour of its window none of the manager's permissions covers its resource pattern, or a deny takes part
  of it away from the manager but not from the user. A manager with `grades_*` therefore covers a user
  with `grades_csm281`, but a manager with 8-17 access does not cover a user with all-day access.
- **Permission granted to nobody:** no user holds its role, or every holder is covered by a deny.

## Validation

Every problem is reported with its line number, and the bad line is left out.

| Problem | Level |
|---|---|
| Unknown fact type (e.g. `asign`), wrong number of values, empty value | Error |
| Undefined user or role, unknown manager, user as their own manager | Error |
| Hour not a whole number in range, only one hour given, both hours equal | Error |
| A role mutually exclusive with itself | Error |
| A deny whose subject is both a user and a role (it would silently apply to both) | Error |
| Exact duplicate fact (for `sod`, in either order) | Warning, line ignored |

> These rules follow Section 5 of the team plan; the team should confirm them in the design note.
> The Prolog system and the Java checker implement exactly the same rules, checked by
> `tests/crosscheck/queries.csv` and by 2,000 matching justifications on the large policy.
