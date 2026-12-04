package live.curricula.web.catalog;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** Readable statements with exact RDF endpoints and explicit derivation premises. */
public final class ConceptArticle {
    public static final String BROADER = "http://www.w3.org/2004/02/skos/core#broader";
    private static final String SKOS = "http://www.w3.org/2004/02/skos/core#";
    private static final String VOCAB = "https://curricula.live/id/formal-sciences/vocab/";
    private static final Map<String, String> READINGS = Map.ofEntries(
            Map.entry(SKOS + "broader", "has broader concept"),
            Map.entry(SKOS + "narrower", "has narrower concept"),
            Map.entry(SKOS + "related", "is associated with"),
            Map.entry(SKOS + "exactMatch", "matches across schemes"),
            Map.entry(SKOS + "closeMatch", "closely matches across schemes"),
            Map.entry(SKOS + "broadMatch", "maps to a broader concept"),
            Map.entry(SKOS + "narrowMatch", "maps to a narrower concept"),
            Map.entry("http://www.w3.org/2000/01/rdf-schema#seeAlso", "has related resource"),
            Map.entry(VOCAB + "partOf", "is part of"),
            Map.entry(VOCAB + "implementedBy", "is implemented by"),
            Map.entry(VOCAB + "propertyOf", "is a property of"),
            Map.entry(VOCAB + "subtypeOf", "is a subtype of"));

    private ConceptArticle() {}

    public record Statement(String subject, String object, String relatedIri, String reading,
                            boolean incoming, Relationship assertion) {}
    public record Derivation(String broader, String label, Statement first, Statement second) {}

    public static String label(String iri) {
        return iri.substring(Math.max(iri.lastIndexOf('/'), iri.lastIndexOf('#')) + 1)
                .replaceAll("([a-z0-9])([A-Z])", "$1 $2")
                .replace('-', ' ').replace('_', ' ');
    }

    public static String reading(String predicate) {
        return READINGS.getOrDefault(predicate, label(predicate).toLowerCase(java.util.Locale.ROOT));
    }

    public static List<Statement> statements(ConceptSummary concept, List<Relationship> edges) {
        return edges.stream()
                .filter(edge -> concept.iri().equals(edge.subject()) || concept.iri().equals(edge.object()))
                .map(edge -> {
                    boolean outgoing = concept.iri().equals(edge.subject());
                    String adjacent = outgoing ? edge.object() : edge.subject();
                    String name = Objects.equals(adjacent, edge.objectLabel()) || edge.objectLabel() == null
                            ? label(adjacent) : edge.objectLabel();
                    return new Statement(outgoing ? concept.label() : name, outgoing ? name : concept.label(),
                            adjacent, reading(edge.predicate()), !outgoing, edge);
                }).toList();
    }

    /** The connections view retains both directions and their named graphs. */
    public static List<Relationship> overviewRelationships(List<Relationship> edges) {
        record Endpoints(String narrower, String broader) {}
        Set<Endpoints> assertedBroader = edges.stream()
                .filter(edge -> BROADER.equals(edge.predicate()) && "asserted".equals(edge.graph()))
                .map(edge -> new Endpoints(edge.subject(), edge.object()))
                .collect(Collectors.toSet());
        return edges.stream()
                .filter(edge -> !(SKOS.concat("narrower").equals(edge.predicate())
                        && "inferred".equals(edge.graph())
                        && assertedBroader.contains(new Endpoints(edge.object(), edge.subject()))))
                .toList();
    }

    public static List<Derivation> derive(ConceptSummary concept, Neighborhood neighborhood) {
        if (neighborhood == null || !concept.iri().equals(neighborhood.root())
                || neighborhood.edges() == null) return List.of();

        Map<String, String> names = new LinkedHashMap<>();
        if (neighborhood.nodeDetails() != null) {
            neighborhood.nodeDetails().forEach(node -> names.put(node.iri(), node.label()));
        }
        var asserted = neighborhood.edges().stream()
                .filter(edge -> BROADER.equals(edge.predicate()) && "asserted".equals(edge.graph()))
                .filter(edge -> !edge.subject().equals(edge.object()))
                .collect(Collectors.groupingBy(Relationship::subject, LinkedHashMap::new, Collectors.toList()));
        var firstHops = asserted.getOrDefault(concept.iri(), List.of());
        Set<String> direct = firstHops.stream().map(Relationship::object).collect(Collectors.toSet());
        var result = new LinkedHashMap<String, Derivation>();
        for (var first : firstHops) {
            for (var second : asserted.getOrDefault(first.object(), List.of())) {
                String target = second.object();
                if (concept.iri().equals(target) || direct.contains(target) || result.containsKey(target)) continue;
                String intermediate = names.getOrDefault(first.object(), label(first.object()));
                String destination = names.getOrDefault(target, label(target));
                result.put(target, new Derivation(target, destination,
                        new Statement(concept.label(), intermediate, first.object(), reading(BROADER), false, first),
                        new Statement(intermediate, destination, target, reading(BROADER), false, second)));
                if (result.size() == 12) return List.copyOf(result.values());
            }
        }
        return List.copyOf(result.values());
    }
}
