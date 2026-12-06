package live.curricula.web.catalog;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Presentation projection of producer-reviewed material for a single active publication. */
public record StructuredKnowledge(String profile, String conceptIri, String manifestSha256, List<Entry> entries) {
    private static final Map<String, String> SECTIONS = Map.of(
            "definition", "Definitions and mathematical characterisation",
            "specification", "Algorithm specifications",
            "observation", "Observations and properties",
            "proposition", "Derived propositions");
    private static final List<String> ORDER = List.of("definition", "observation", "specification", "proposition");
    private static final Map<String, String> BINARY = Map.ofEntries(
            Map.entry("eq", " = "), Map.entry("ne", " ≠ "), Map.entry("lt", " < "),
            Map.entry("le", " ≤ "), Map.entry("gt", " > "), Map.entry("ge", " ≥ "),
            Map.entry("add", " + "), Map.entry("sub", " − "), Map.entry("mul", " × "),
            Map.entry("implies", " ⇒ "), Map.entry("iff", " ⇔ "), Map.entry("in", " ∈ "));
    private static final Map<String, String> VARIADIC = Map.of(
            "and", " ∧ ", "or", " ∨ ", "intersection", " ∩ ", "union", " ∪ ");

    public record Entry(String id, String kind, String title, String text, String language,
                        String claimScope, String scopeNote, String reviewState, String sourceIri,
                        Expression expression, List<Condition> conditions, Trace derivation) {}
    public record Condition(String role, String text, Expression expression) {}
    public record Trace(String status, String ruleIri, String ruleLabel, List<Premise> premises) {}
    public record Premise(String assertionIri, String text, Expression expression) {}
    public record Expression(String op, String value, List<Expression> args) {}
    public record Section(String title, List<Item> items) {}
    public record Item(Entry entry, String notation, List<Line> conditions, List<Line> premises) {}
    public record Line(String label, String text, String notation, String assertion) {}

    public List<Section> sections(String expectedConcept, String expectedManifest) {
        if (!"curricula-scientific-article/v1".equals(profile)
                || expectedConcept == null || !expectedConcept.equals(conceptIri)
                || manifestSha256 == null || !manifestSha256.matches("[0-9a-f]{64}")
                || !manifestSha256.equals(expectedManifest) || entries == null) return List.of();

        var admitted = entries.stream().limit(40).filter(Objects::nonNull)
                .filter(StructuredKnowledge::admissible)
                .map(StructuredKnowledge::item).filter(Objects::nonNull).toList();
        return ORDER.stream().map(kind -> new Section(SECTIONS.get(kind), admitted.stream()
                        .filter(item -> kind.equals(item.entry().kind())).toList()))
                .filter(section -> !section.items().isEmpty()).toList();
    }

    private static boolean admissible(Entry entry) {
        if (entry.kind() == null || !SECTIONS.containsKey(entry.kind())
                || !"published-reviewed".equals(entry.reviewState())
                || !httpsReference(entry.id()) || !httpsReference(entry.sourceIri())
                || !present(entry.title(), 240) || !present(entry.scopeNote(), 2000)
                || entry.text() != null && !present(entry.text(), 4000)) return false;
        return switch (entry.kind()) {
            case "definition" -> "necessary".equals(entry.claimScope()) || "equivalent".equals(entry.claimScope())
                    || "descriptive".equals(entry.claimScope());
            case "observation" -> "scoped".equals(entry.claimScope());
            case "specification" -> "algorithm-variant".equals(entry.claimScope());
            case "proposition" -> "conditional".equals(entry.claimScope()) && eligibleTrace(entry.derivation());
            default -> false;
        };
    }

    private static boolean eligibleTrace(Trace trace) {
        return trace != null && "checked".equals(trace.status()) && httpsReference(trace.ruleIri())
                && present(trace.ruleLabel(), 200) && trace.premises() != null
                && !trace.premises().isEmpty() && trace.premises().size() <= 12
                && trace.premises().stream().allMatch(p -> p != null && httpsReference(p.assertionIri()));
    }

    private static Item item(Entry entry) {
        try {
            String notation = expression(entry.expression(), 0, new int[]{64});
            require(entry.text(), notation);
            var conditions = new ArrayList<Line>();
            if (entry.conditions() != null) {
                if (entry.conditions().size() > 12) return null;
                for (var condition : entry.conditions()) {
                    if (condition == null || condition.role() == null) return null;
                    String label = switch (condition.role()) {
                        case "precondition" -> "Precondition";
                        case "postcondition" -> "Postcondition";
                        case "invariant" -> "Invariant";
                        default -> throw new IllegalArgumentException("Unknown condition");
                    };
                    String rendered = expression(condition.expression(), 0, new int[]{64});
                    require(condition.text(), rendered);
                    conditions.add(new Line(label, condition.text(), rendered, null));
                }
            }
            if ("specification".equals(entry.kind()) && conditions.isEmpty()) return null;

            var premises = new ArrayList<Line>();
            if ("proposition".equals(entry.kind())) {
                for (var premise : entry.derivation().premises()) {
                    String rendered = expression(premise.expression(), 0, new int[]{64});
                    require(premise.text(), rendered);
                    premises.add(new Line(null, premise.text(), rendered, premise.assertionIri()));
                }
            }
            return new Item(entry, notation, List.copyOf(conditions), List.copyOf(premises));
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    private static void require(String text, String notation) {
        if ((text != null && !present(text, 4000)) || text == null && notation == null) {
            throw new IllegalArgumentException("Missing or invalid statement");
        }
    }

    private static String expression(Expression expression, int depth, int[] remaining) {
        if (expression == null && depth == 0) return null;
        if (expression == null || depth >= 10 || --remaining[0] < 0 || expression.op() == null) {
            throw new IllegalArgumentException("Invalid expression");
        }
        String op = expression.op();
        var args = expression.args() == null ? List.<Expression>of() : expression.args();
        if (op.equals("symbol") || op.equals("number")) {
            String value = expression.value();
            String pattern = op.equals("symbol") ? "[\\p{L}][\\p{L}\\p{N}_]*" : "-?[0-9]+(\\.[0-9]+)?";
            if (!args.isEmpty() || !present(value, 40) || !value.matches(pattern)) {
                throw new IllegalArgumentException("Invalid notation token");
            }
            return value;
        }
        String join = BINARY.get(op);
        if (join != null && args.size() != 2 || args.size() > 8 || expression.value() != null) {
            throw new IllegalArgumentException("Invalid operands");
        }
        if (args.size() == 1 && "not".equals(op)) return "¬" + expression(args.getFirst(), depth + 1, remaining);
        if (join == null) join = VARIADIC.get(op);
        if (join == null || args.size() < 2) throw new IllegalArgumentException("Unknown operator");
        var parts = new ArrayList<String>();
        for (var arg : args) parts.add(expression(arg, depth + 1, remaining));
        return "(" + String.join(join, parts) + ")";
    }

    private static boolean present(String value, int limit) {
        return value != null && !value.isBlank() && value.length() <= limit;
    }

    static boolean httpsReference(String value) {
        if (!present(value, 2048)) return false;
        try {
            URI uri = URI.create(value);
            return "https".equals(uri.getScheme()) && uri.getHost() != null && uri.getUserInfo() == null;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }
}
