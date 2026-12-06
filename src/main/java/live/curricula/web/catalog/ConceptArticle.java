package live.curricula.web.catalog;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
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

    private record DirectionLabels(String outgoing, String incoming) {}
    private static final Map<String, DirectionLabels> LINK_HEADINGS = Map.ofEntries(
            Map.entry(BROADER, new DirectionLabels("Broader concepts", "Narrower concepts")),
            Map.entry(SKOS + "narrower", new DirectionLabels("Narrower concepts", "Broader concepts")),
            Map.entry(SKOS + "related", new DirectionLabels("Related concepts", "Related concepts")),
            Map.entry(VOCAB + "uses", new DirectionLabels("Uses", "Used by")),
            Map.entry(VOCAB + "specializes", new DirectionLabels("Specialises", "Specialisations")),
            Map.entry(VOCAB + "includedIn", new DirectionLabels("Included in", "Includes")),
            Map.entry(VOCAB + "partOf", new DirectionLabels("Part of", "Parts")),
            Map.entry(VOCAB + "hasProperty", new DirectionLabels("Properties", "Property of")),
            Map.entry(VOCAB + "hasConstituentType", new DirectionLabels("Constituent types", "Constituent type of")),
            Map.entry(VOCAB + "hasInputStructure", new DirectionLabels("Input structures", "Accepts this structure")),
            Map.entry(VOCAB + "hasOperandType", new DirectionLabels("Operand types", "Operations on this type")),
            Map.entry(VOCAB + "supportsOperation", new DirectionLabels("Supported operations", "Supported by")),
            Map.entry(VOCAB + "represents", new DirectionLabels("Represents", "Represented by")),
            Map.entry(VOCAB + "canTarget", new DirectionLabels("Targets", "Targeted by")),
            Map.entry(VOCAB + "canDescribe", new DirectionLabels("Can describe", "Described by")),
            Map.entry(VOCAB + "requiresPremise", new DirectionLabels("Required premises", "Required as a premise by")),
            Map.entry(VOCAB + "requiresAssumption", new DirectionLabels("Required assumptions", "Assumed by")),
            Map.entry(VOCAB + "requires", new DirectionLabels("Requirements", "Required by")),
            Map.entry(VOCAB + "introducesEntityType", new DirectionLabels("Introduces", "Introduced by")),
            Map.entry(VOCAB + "computes", new DirectionLabels("Computes", "Computed by")),
            Map.entry(VOCAB + "solves", new DirectionLabels("Solves", "Solved by")),
            Map.entry(VOCAB + "implementsAlgorithm", new DirectionLabels("Implements", "Implemented by")),
            Map.entry(VOCAB + "invokesAlgorithm", new DirectionLabels("Invokes", "Invoked by")),
            Map.entry(VOCAB + "containsSymbol", new DirectionLabels("Symbols", "Used as a symbol in")),
            Map.entry(VOCAB + "hasFormulationComponent", new DirectionLabels("Formulation components", "Component of")),
            Map.entry(VOCAB + "appliesToModel", new DirectionLabels("Applies to", "Methods applied to this model")),
            Map.entry(VOCAB + "implementedBy", new DirectionLabels("Implemented by", "Implements")),
            Map.entry(VOCAB + "subtypeOf", new DirectionLabels("Subtype of", "Subtypes")),
            Map.entry(VOCAB + "guarantees", new DirectionLabels("Guarantees", "Guaranteed by")));

    private static final Set<String> FOUNDATION_OUTGOING = Set.of(
            "uses", "specializes", "hasProperty", "hasConstituentType", "hasInputStructure", "hasOperandType",
            "requiresPremise", "requiresAssumption", "requires", "subtypeOf", "containsSymbol", "hasFormulationComponent",
            "hasModelingAssumption", "hasDiscretization", "hasApproximation", "hasWeakFormulation", "invokesAlgorithm",
            "usesReferenceDistribution", "implementsAlgorithm");
    private static final Set<String> APPLICATION_OUTGOING = Set.of(
            "includedIn", "partOf", "implementedBy", "propertyOf", "supportsOperation", "represents", "canTarget",
            "canDescribe", "introducesEntityType", "computes", "solves", "guarantees", "appliesToModel", "analyzes",
            "recognizesExactly", "producesEstimate", "isSolutionOf", "estimates", "proves");

    public static String perspective(Statement statement) {
        String predicate = statement.assertion().predicate();
        if (BROADER.equals(predicate) || predicate.equals(SKOS + "broaderTransitive"))
            return statement.incoming() ? "applications" : "foundations";
        if (predicate.equals(SKOS + "narrower") || predicate.equals(SKOS + "narrowerTransitive"))
            return statement.incoming() ? "foundations" : "applications";
        if (predicate.startsWith(VOCAB)) {
            String name = predicate.substring(VOCAB.length());
            if (FOUNDATION_OUTGOING.contains(name)) return statement.incoming() ? "applications" : "foundations";
            if (APPLICATION_OUTGOING.contains(name)) return statement.incoming() ? "foundations" : "applications";
            return "other";
        }
        return "scientific".equals(statement.assertion().kind()) ? "other" : "context";
    }

    public static String relativeReading(Statement statement) {
        var headings = LINK_HEADINGS.get(statement.assertion().predicate());
        if (headings == null) return statement.incoming() ? "Incoming · " + statement.reading() : statement.reading();
        return statement.incoming() ? headings.incoming() : headings.outgoing();
    }

    private ConceptArticle() {}

    public record Statement(String subject, String object, String relatedIri, String reading,
                            boolean incoming, Relationship assertion) {}
    public record Link(String iri, String label, boolean inferred) {}
    public record LinkGroup(String label, List<Link> links) {}
    public record Derivation(String broader, String label, Statement first, Statement second, boolean narrower) {}

    public static String label(String iri) {
        return iri.substring(Math.max(iri.lastIndexOf('/'), iri.lastIndexOf('#')) + 1)
                .replaceAll("([a-z0-9])([A-Z])", "$1 $2")
                .replace('-', ' ').replace('_', ' ');
    }

    public static String reading(String predicate) {
        return READINGS.getOrDefault(predicate, label(predicate).toLowerCase(Locale.ROOT));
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

    public static List<LinkGroup> linkGroups(List<Statement> statements, int limit) {
        var groups = new LinkedHashMap<String, Map<String, Link>>();
        statements.stream().sorted(Comparator.comparing((Statement row) -> !"asserted".equals(row.assertion().graph()))
                .thenComparing(row -> !LINK_HEADINGS.containsKey(row.assertion().predicate())))
                .limit(limit).forEach(row -> {
                    String heading = relativeReading(row);
                    var links = groups.computeIfAbsent(heading, key -> new LinkedHashMap<>());
                    links.putIfAbsent(row.relatedIri(), new Link(row.relatedIri(),
                            row.incoming() ? row.subject() : row.object(), "inferred".equals(row.assertion().graph())));
                });
        return groups.entrySet().stream().map(group ->
                new LinkGroup(group.getKey(), List.copyOf(group.getValue().values()))).toList();
    }

    /** The connections view retains both directions and their named graphs. */
    public static List<Relationship> overviewRelationships(List<Relationship> edges) {
        record Endpoints(String narrower, String broader) {}
        Set<Endpoints> assertedBroader = edges.stream()
                .filter(edge -> BROADER.equals(edge.predicate()) && "asserted".equals(edge.graph()))
                .map(edge -> new Endpoints(edge.subject(), edge.object()))
                .collect(Collectors.toSet());
        Set<Endpoints> specialisations = edges.stream()
                .filter(edge -> (VOCAB + "specializes").equals(edge.predicate()) && "asserted".equals(edge.graph()))
                .map(edge -> new Endpoints(edge.subject(), edge.object()))
                .collect(Collectors.toSet());
        return edges.stream().filter(edge -> {
            if (BROADER.equals(edge.predicate())) {
                return !specialisations.contains(new Endpoints(edge.subject(), edge.object()));
            }
            if ((SKOS + "narrower").equals(edge.predicate())) {
                var inverse = new Endpoints(edge.object(), edge.subject());
                return !specialisations.contains(inverse)
                        && !("inferred".equals(edge.graph()) && assertedBroader.contains(inverse));
            }
            return true;
        }).toList();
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
                .filter(edge -> !edge.subject().equals(edge.object())).toList();
        var broader = asserted.stream().collect(Collectors.groupingBy(Relationship::subject, LinkedHashMap::new, Collectors.toList()));
        var narrower = asserted.stream().collect(Collectors.groupingBy(Relationship::object, LinkedHashMap::new, Collectors.toList()));
        return java.util.stream.Stream.concat(
                taxonomyPaths(concept, names, broader, false).stream(),
                taxonomyPaths(concept, names, narrower, true).stream()).toList();
    }

    private static List<Derivation> taxonomyPaths(ConceptSummary concept, Map<String, String> names,
                                                   Map<String, List<Relationship>> index, boolean narrower) {
        var firstHops = index.getOrDefault(concept.iri(), List.of());
        java.util.function.Function<Relationship, String> endpoint = narrower ? Relationship::subject : Relationship::object;
        Set<String> direct = firstHops.stream().map(endpoint).collect(Collectors.toSet());
        var result = new LinkedHashMap<String, Derivation>();
        for (var first : firstHops) {
            for (var second : index.getOrDefault(endpoint.apply(first), List.of())) {
                String target = endpoint.apply(second);
                if (concept.iri().equals(target) || direct.contains(target) || result.containsKey(target)) continue;
                var firstPremise = taxonomyPremise(narrower ? second : first, concept, names);
                var secondPremise = taxonomyPremise(narrower ? first : second, concept, names);
                result.put(target, new Derivation(target, names.getOrDefault(target, label(target)),
                        firstPremise, secondPremise, narrower));
                if (result.size() == 12) return List.copyOf(result.values());
            }
        }
        return List.copyOf(result.values());
    }

    private static Statement taxonomyPremise(Relationship edge, ConceptSummary focus, Map<String, String> names) {
        String subject = focus.iri().equals(edge.subject()) ? focus.label() : names.getOrDefault(edge.subject(), label(edge.subject()));
        String object = focus.iri().equals(edge.object()) ? focus.label() : names.getOrDefault(edge.object(), label(edge.object()));
        return new Statement(subject, object, edge.object(), reading(BROADER), false, edge);
    }
}
