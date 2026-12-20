package live.curricula.web.catalog;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import live.curricula.web.catalog.StructuredKnowledge.Item;
import live.curricula.web.catalog.StructuredKnowledge.Line;
import live.curricula.web.catalog.StructuredKnowledge.Section;

/** Navigation over already admitted items. Never interprets prose or infers a scientific role. */
public record StatementNavigation(List<Section> sections, Map<String, Target> targets) {
    public record Target(String id, List<String> conditions, List<String> premises) {
        public String derivation() { return premises.isEmpty() ? null : id + "-derivation"; }
    }

    private static final List<String> ORDER = List.of("descriptive", "equivalent", "necessary",
            "algorithm-variant", "conditional", "scoped");
    private static final Map<String, String> TITLES = Map.of(
            "descriptive", "Descriptive definitions",
            "equivalent", "Equivalent characterizations",
            "necessary", "Necessary conditions",
            "algorithm-variant", "Algorithm specifications",
            "conditional", "Conditional propositions",
            "scoped", "Observations");

    public static StatementNavigation from(List<Section> admitted) {
        var items = admitted.stream().flatMap(section -> section.items().stream()).toList();
        var groups = new ArrayList<Section>();
        for (String scope : ORDER) {
            var members = items.stream().filter(i -> scope.equals(i.entry().claimScope())).toList();
            if (!members.isEmpty()) groups.add(new Section(TITLES.get(scope), members));
        }
        // A future unsupported scope must not cause an otherwise valid item to disappear.
        if (groups.stream().mapToInt(g -> g.items().size()).sum() != items.size()) {
            return new StatementNavigation(admitted, Map.of());
        }
        var targets = new HashMap<String, Target>();
        for (Item item : items) {
            String iri = item.entry().id();
            String id = "stmt-" + digest(iri);
            var target = new Target(id,
                    children(id + "-condition-", item.conditions(), line ->
                            line.label() + "\0" + (line.text() == null ? "" : line.text()) + "\0"
                                    + (line.notation() == null ? "" : line.notation())),
                    children(id + "-premise-", item.premises(), Line::assertion));
            // Ambiguous fragments are worse than ordinary readable sections.
            if (targets.put(iri, target) != null) return new StatementNavigation(List.copyOf(groups), Map.of());
        }
        return new StatementNavigation(List.copyOf(groups), Map.copyOf(targets));
    }

    private static List<String> children(String prefix, List<Line> lines, Function<Line, String> key) {
        // Conditions have no IRI in v1. Scope their content to the statement. Only exact
        // repetitions need a local ordinal. Distinct siblings can move without breaking links.
        var seen = new HashMap<String, Integer>();
        return lines.stream().map(line -> {
            String base = prefix + digest(key.apply(line));
            int occurrence = seen.merge(base, 1, Integer::sum);
            return occurrence == 1 ? base : base + "-" + occurrence;
        }).toList();
    }

    private static String digest(String value) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash, 0, 12);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
