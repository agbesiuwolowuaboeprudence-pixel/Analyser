package rbac;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Everything loaded from one policy file, plus the small record types that describe it.
 * The collections are filled by {@link PolicyLoader} and only read by the other classes.
 */
public final class Policy {

    /** User id to manager id (null when the user has no manager), in file order. */
    public final Map<String, String> users = new LinkedHashMap<>();
    /** Every declared role id, in file order. */
    public final Set<String> roles = new LinkedHashSet<>();
    /** Role inheritance edges: the senior role receives the junior role's permissions. */
    public final List<Edge> inherits = new ArrayList<>();
    /** Direct user-to-role assignments. */
    public final List<Assignment> assignments = new ArrayList<>();
    /** Permissions granted to roles. */
    public final List<Permission> permissions = new ArrayList<>();
    /** Explicit deny rules; a deny always beats an allow. */
    public final List<Deny> denies = new ArrayList<>();
    /** Pairs of mutually exclusive roles (static separation of duty). */
    public final List<SodPair> sodPairs = new ArrayList<>();
    /** Actions on resources listed in the sensitive-action report. */
    public final List<Sensitive> sensitive = new ArrayList<>();

    /**
     * Role inheritance: {@code senior} receives every permission of {@code junior}.
     *
     * @param senior the role that inherits
     * @param junior the role whose permissions are inherited
     */
    public record Edge(String senior, String junior) {
    }

    /**
     * A role assigned directly to a user.
     *
     * @param user the user id
     * @param role the role id
     */
    public record Assignment(String user, String role) {
    }

    /**
     * A role may perform {@code action} on every resource matching {@code resource}.
     * With {@code fromHour} and {@code toHour} set, it applies only from {@code fromHour}
     * (inclusive) to {@code toHour} (exclusive); a window such as 22 to 6 crosses midnight.
     *
     * @param role     the role that holds the permission
     * @param action   the action, e.g. {@code approve}
     * @param resource the resource or pattern, e.g. {@code grades_*}
     * @param fromHour start hour 0-23, or null for all day
     * @param toHour   end hour 0-24, or null for all day
     */
    public record Permission(String role, String action, String resource, Integer fromHour, Integer toHour) {

        /** True when this permission has a time-of-day window. */
        public boolean timed() {
            return fromHour != null;
        }

        /** Label used in justifications, e.g. {@code approve(grades_*)}. */
        public String label() {
            return action + "(" + resource + ")";
        }
    }

    /**
     * An explicit deny for a user or a role. A deny on a role applies to every user who holds
     * that role, directly or by inheritance.
     *
     * @param subject  the user or role
     * @param action   the denied action
     * @param resource the resource or pattern
     */
    public record Deny(String subject, String action, String resource) {

        /** Label used in justifications, e.g. {@code deny(student, approve, grades_*)}. */
        public String label() {
            return "deny(" + subject + ", " + action + ", " + resource + ")";
        }
    }

    /**
     * Two roles that no single user may hold together.
     *
     * @param roleA first role
     * @param roleB second role
     */
    public record SodPair(String roleA, String roleB) {
    }

    /**
     * An action on a resource that counts as sensitive.
     *
     * @param action   the action
     * @param resource the resource or pattern
     */
    public record Sensitive(String action, String resource) {
    }
}
