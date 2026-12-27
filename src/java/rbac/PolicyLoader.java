package rbac;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Loads and validates a policy file (format: {@code docs/policy-format.md}). Each line is one fact,
 * e.g. {@code assign,ama,hod_csm}. Facts may appear in any order. The loader never throws on bad
 * data: every problem becomes an {@link Issue} with its line number, and the bad line is left out.
 */
public final class PolicyLoader {

    /** Fact types and how many values each takes after the type: {min, max}. */
    private static final Map<String, int[]> FACTS = new LinkedHashMap<>();

    static {
        FACTS.put("user", new int[] {1, 2});
        FACTS.put("role", new int[] {1, 1});
        FACTS.put("inherits", new int[] {2, 2});
        FACTS.put("assign", new int[] {2, 2});
        FACTS.put("permission", new int[] {3, 5});
        FACTS.put("deny", new int[] {3, 3});
        FACTS.put("sod", new int[] {2, 2});
        FACTS.put("sensitive", new int[] {2, 2});
    }

    /**
     * A problem found while loading.
     *
     * @param level   ERROR (the line was rejected) or WARNING (the line was ignored, e.g. a duplicate)
     * @param line    1-based line number, or 0 for the whole file
     * @param message a clear description
     */
    public record Issue(Level level, int line, String message) {

        /** How serious an issue is. */
        public enum Level { ERROR, WARNING }

        @Override
        public String toString() {
            return level + (line > 0 ? " line " + line : "") + ": " + message;
        }
    }

    /**
     * The policy built from the valid lines, plus every problem found.
     *
     * @param policy the policy
     * @param issues errors and warnings in line order
     */
    public record Result(Policy policy, List<Issue> issues) {

        /** True when at least one issue is an ERROR. */
        public boolean hasErrors() {
            return issues.stream().anyMatch(i -> i.level() == Issue.Level.ERROR);
        }
    }

    /** One parsed line: its number and its values (the fact type removed). */
    private record Fact(int line, List<String> values) {
        String get(int i) {
            return i < values.size() ? values.get(i) : "";
        }
    }

    private final Policy policy = new Policy();
    private final List<Issue> issues = new ArrayList<>();
    private final Map<String, List<Fact>> byType = new LinkedHashMap<>();

    private PolicyLoader() {
        FACTS.keySet().forEach(t -> byType.put(t, new ArrayList<>()));
    }

    /**
     * Loads the policy file with this name. A name the operating system does not allow
     * (e.g. {@code a|b.csv} on Windows) is reported like any other missing file.
     *
     * @param file the file name typed by the user
     * @return the policy and the issues found; never null
     */
    public static Result load(String file) {
        try {
            return load(Path.of(file));
        } catch (InvalidPathException e) {
            PolicyLoader l = new PolicyLoader();
            l.error(0, "Policy file not found: " + file);
            return l.result();
        }
    }

    /**
     * Loads and validates a policy file.
     *
     * @param file the policy file
     * @return the policy and the issues found; never null
     */
    public static Result load(Path file) {
        PolicyLoader l = new PolicyLoader();
        List<String> lines;
        try {
            lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            l.error(0, Files.exists(file) ? "Cannot read policy file: " + e.getMessage()
                    : "Policy file not found: " + file);
            return l.result();
        }
        l.parse(lines);
        // Facts are processed type by type, so a user or role can be used before the line that defines it.
        l.users();
        l.roles();
        l.inherits();
        l.assignments();
        l.permissions();
        l.denies();
        l.sod();
        l.sensitive();
        return l.result();
    }

    private Result result() {
        List<Issue> sorted = new ArrayList<>(issues);
        sorted.sort((a, b) -> Integer.compare(a.line(), b.line()));
        return new Result(policy, sorted);
    }

    // ---------------------------------------------------------------- parsing

    private void parse(List<String> lines) {
        for (int i = 0; i < lines.size(); i++) {
            String text = lines.get(i);
            if (i == 0 && text.startsWith("\uFEFF")) {
                text = text.substring(1); // byte-order mark added by some editors
            }
            if (text.isBlank() || text.stripLeading().startsWith("#")) {
                continue;
            }
            int line = i + 1;
            List<String> fields = splitCsv(text);
            if (fields == null) {
                error(line, "Unclosed quote.");
                continue;
            }
            String type = fields.get(0).toLowerCase();
            int[] count = FACTS.get(type);
            if (count == null) {
                error(line, "Unknown fact type '" + fields.get(0) + "'. Expected one of: "
                        + String.join(", ", FACTS.keySet()) + ".");
                continue;
            }
            List<String> values = fields.subList(1, fields.size());
            if (values.size() < count[0] || values.size() > count[1]) {
                String n = count[0] == count[1] ? String.valueOf(count[0]) : count[0] + " to " + count[1];
                error(line, "'" + type + "' needs " + n + " values but has " + values.size() + ".");
                continue;
            }
            byType.get(type).add(new Fact(line, List.copyOf(values)));
        }
    }

    /** Splits one CSV line into trimmed fields; supports quotes. Returns null on an unclosed quote. */
    static List<String> splitCsv(String text) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted && c == '"' && i + 1 < text.length() && text.charAt(i + 1) == '"') {
                cur.append('"');
                i++;
            } else if (c == '"') {
                quoted = !quoted;
            } else if (c == ',' && !quoted) {
                out.add(cur.toString().trim());
                cur.setLength(0);
            } else {
                cur.append(c);
            }
        }
        if (quoted) {
            return null;
        }
        out.add(cur.toString().trim());
        return out;
    }

    // ------------------------------------------------------------ fact types

    private void users() {
        List<Fact> withManager = new ArrayList<>();
        for (Fact f : byType.get("user")) {
            String user = f.get(0);
            if (empty(f, "user", user)) {
                continue;
            }
            if (policy.users.containsKey(user)) {
                duplicate(f, "user '" + user + "'");
                continue;
            }
            policy.users.put(user, null);
            if (!f.get(1).isEmpty()) {
                withManager.add(f);
            }
        }
        // Managers are checked once every user is known, so line order does not matter.
        for (Fact f : withManager) {
            String user = f.get(0);
            String manager = f.get(1);
            if (user.equals(manager)) {
                error(f.line(), "User '" + user + "' cannot be their own manager.");
            } else if (!policy.users.containsKey(manager)) {
                error(f.line(), "Manager '" + manager + "' of user '" + user + "' is not a defined user.");
            } else {
                policy.users.put(user, manager);
            }
        }
    }

    private void roles() {
        for (Fact f : byType.get("role")) {
            String role = f.get(0);
            if (!empty(f, "role", role) && !policy.roles.add(role)) {
                duplicate(f, "role '" + role + "'");
            }
        }
    }

    private void inherits() {
        Set<Policy.Edge> seen = new HashSet<>();
        for (Fact f : byType.get("inherits")) {
            if (!knownRoles(f, f.get(0), f.get(1))) {
                continue;
            }
            Policy.Edge e = new Policy.Edge(f.get(0), f.get(1));
            if (seen.add(e)) {
                policy.inherits.add(e);
            } else {
                duplicate(f, "inheritance " + e.senior() + " -> " + e.junior());
            }
        }
    }

    private void assignments() {
        Set<Policy.Assignment> seen = new HashSet<>();
        for (Fact f : byType.get("assign")) {
            String user = f.get(0);
            String role = f.get(1);
            if (empty(f, "user", user) || empty(f, "role", role)) {
                continue;
            }
            boolean ok = true;
            if (!policy.users.containsKey(user)) {
                error(f.line(), "Undefined user '" + user + "' in assignment.");
                ok = false;
            }
            if (!policy.roles.contains(role)) {
                error(f.line(), "Undefined role '" + role + "' in assignment of user '" + user + "'.");
                ok = false;
            }
            Policy.Assignment a = new Policy.Assignment(user, role);
            if (ok && seen.add(a)) {
                policy.assignments.add(a);
            } else if (ok) {
                duplicate(f, "assignment of '" + role + "' to '" + user + "'");
            }
        }
    }

    private void permissions() {
        Set<Policy.Permission> seen = new HashSet<>();
        for (Fact f : byType.get("permission")) {
            String role = f.get(0);
            if (!knownRoles(f, role) || empty(f, "action", f.get(1)) || empty(f, "resource", f.get(2))) {
                continue;
            }
            Integer from = null;
            Integer to = null;
            if (f.values().size() > 3) {
                if (f.values().size() != 5) {
                    error(f.line(), "Give both from_hour and to_hour, or neither.");
                    continue;
                }
                from = hour(f, "from_hour", f.get(3), 23);
                to = hour(f, "to_hour", f.get(4), 24);
                if (from == null || to == null) {
                    continue;
                }
                if (from.equals(to)) {
                    error(f.line(), "from_hour and to_hour are both " + from + "; leave both out for all day.");
                    continue;
                }
            }
            Policy.Permission p = new Policy.Permission(role, f.get(1), f.get(2), from, to);
            if (seen.add(p)) {
                policy.permissions.add(p);
            } else {
                duplicate(f, "permission " + p.label() + " for role '" + role + "'");
            }
        }
    }

    private void denies() {
        Set<Policy.Deny> seen = new HashSet<>();
        for (Fact f : byType.get("deny")) {
            String subject = f.get(0);
            if (empty(f, "subject", subject) || empty(f, "action", f.get(1)) || empty(f, "resource", f.get(2))) {
                continue;
            }
            if (!policy.users.containsKey(subject) && !policy.roles.contains(subject)) {
                error(f.line(), "Deny subject '" + subject + "' is neither a defined user nor a defined role.");
                continue;
            }
            if (policy.users.containsKey(subject) && policy.roles.contains(subject)) {
                error(f.line(), "Deny subject '" + subject + "' is both a user and a role; rename one of them.");
                continue;
            }
            Policy.Deny d = new Policy.Deny(subject, f.get(1), f.get(2));
            if (seen.add(d)) {
                policy.denies.add(d);
            } else {
                duplicate(f, d.label());
            }
        }
    }

    private void sod() {
        Set<Set<String>> seen = new HashSet<>();
        for (Fact f : byType.get("sod")) {
            String a = f.get(0);
            String b = f.get(1);
            if (!knownRoles(f, a, b)) {
                continue;
            }
            if (a.equals(b)) {
                error(f.line(), "A role cannot be mutually exclusive with itself ('" + a + "').");
            } else if (!seen.add(Set.of(a, b))) { // a,b and b,a are the same rule
                duplicate(f, "separation-of-duty pair " + a + " / " + b);
            } else {
                policy.sodPairs.add(new Policy.SodPair(a, b));
            }
        }
    }

    private void sensitive() {
        Set<Policy.Sensitive> seen = new HashSet<>();
        for (Fact f : byType.get("sensitive")) {
            if (empty(f, "action", f.get(0)) || empty(f, "resource", f.get(1))) {
                continue;
            }
            Policy.Sensitive s = new Policy.Sensitive(f.get(0), f.get(1));
            if (seen.add(s)) {
                policy.sensitive.add(s);
            } else {
                duplicate(f, "sensitive action " + s.action() + "(" + s.resource() + ")");
            }
        }
    }

    // ---------------------------------------------------------------- helpers

    private boolean empty(Fact f, String what, String value) {
        if (value.isEmpty()) {
            error(f.line(), "The " + what + " is empty.");
            return true;
        }
        return false;
    }

    /** Checks that every given role is non-empty and defined; reports the first problem. */
    private boolean knownRoles(Fact f, String... roles) {
        for (String r : roles) {
            if (empty(f, "role", r)) {
                return false;
            }
            if (!policy.roles.contains(r)) {
                error(f.line(), "Undefined role '" + r + "'.");
                return false;
            }
        }
        return true;
    }

    private Integer hour(Fact f, String what, String text, int max) {
        Integer h = parseHour(text, max);
        if (h == null) {
            error(f.line(), "The " + what + " must be a whole hour from 0 to " + max + ", found '" + text + "'.");
        }
        return h;
    }

    /** The hour written in {@code text} using only the digits 0-9, or null when it is not one from 0 to max. */
    static Integer parseHour(String text, int max) {
        if (!text.matches("0*[0-9]{1,2}")) { // no signs: Integer.parseInt alone would accept "+5"
            return null;
        }
        int h = Integer.parseInt(text.substring(Math.max(0, text.length() - 2)));
        return h <= max ? h : null;
    }

    private void duplicate(Fact f, String what) {
        issues.add(new Issue(Issue.Level.WARNING, f.line(), "Duplicate " + what + " ignored."));
    }

    private void error(int line, String message) {
        issues.add(new Issue(Issue.Level.ERROR, line, message));
    }
}
