package live.curricula.web;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.List;
import live.curricula.web.catalog.CatalogClient;
import live.curricula.web.catalog.StructuredKnowledge;
import live.curricula.web.catalog.ConceptDocumentation;
import live.curricula.web.catalog.ConceptSummary;
import live.curricula.web.catalog.Relationship;
import live.curricula.web.catalog.Evidence;
import live.curricula.web.catalog.Neighborhood;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** Renders real RDF-shaped response fixtures through the complete MVC/Thymeleaf path. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ConceptRenderingTests {
    @LocalServerPort int port;
    @MockitoBean CatalogClient api;
    private final HttpClient http = HttpClient.newHttpClient();
    private static final String BASE = "https://curricula.live/id/formal-sciences/";
    private static final String DPLL = BASE + "concept/dpll-algorithm";
    private static final String UNIT = BASE + "concept/unit-propagation";
    private static final String USES = BASE + "vocab/uses";
    private static final String LOGIC = BASE + "scheme/logic";
    private static final String ASSERTED = BASE + "graph/asserted";

    @BeforeEach void data() {
        when(api.concept("dpll-algorithm")).thenReturn(
                new ConceptSummary(DPLL, "dpll-algorithm", "DPLL algorithm"));
        var relations = List.of(
                new Relationship(UNIT, USES, DPLL,
                        "asserted", "incoming", "scientific", "Unit propagation", ASSERTED),
                new Relationship(DPLL, USES, UNIT,
                        "asserted", "outgoing", "scientific", "Unit propagation", ASSERTED),
                new Relationship(DPLL, "http://www.w3.org/2004/02/skos/core#broader",
                        BASE + "concept/boolean-satisfiability", "asserted", "outgoing",
                        "taxonomy", "Boolean satisfiability", ASSERTED));
        when(api.relationships("dpll-algorithm", "all")).thenReturn(relations);
        var evidence = List.of(new Evidence(BASE + "assertion/test-witness", USES,
                UNIT, "https://example.org/source", BASE + "witness/test", "example-digest", DPLL));
        when(api.provenance("dpll-algorithm")).thenReturn(evidence);
        when(api.edgeProvenance("dpll-algorithm", USES, UNIT)).thenReturn(evidence);
        var neighborhood = new Neighborhood(DPLL, List.of(DPLL, UNIT), relations, 2, false, List.of(
                new Neighborhood.NodeDetails(DPLL, "dpll-algorithm", "DPLL algorithm", List.of(LOGIC)),
                new Neighborhood.NodeDetails(UNIT, "unit-propagation", "Unit propagation", List.of(LOGIC))));
        when(api.neighborhood("dpll-algorithm", 2, "all", "all", "", "")).thenReturn(neighborhood);
        when(api.neighborhood("dpll-algorithm", 2, "asserted", "scientific", LOGIC, USES)).thenReturn(neighborhood);
    }

    private HttpResponse<String> request(String route) throws Exception {
        return http.send(HttpRequest.newBuilder(
                URI.create("http://localhost:" + port + route)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test void learningResourcesAppearOnlyWhenAvailableAndPublic() throws Exception {
        var item = new live.curricula.web.catalog.LearningResources.Item("pbinfo:problems:1","pbinfo",
                "PROGRAMMING_PROBLEM","Example practice","ro","https://www.pbinfo.ro/probleme/1",
                null,null,null,null,List.of("PRACTISES"),"VERIFIED");
        assertFalse(request("/concepts/dpll-algorithm").body().contains("id=\"learning-resources\""));
        when(api.learningResources(DPLL,"","",0)).thenReturn(
                new live.curricula.web.catalog.LearningResources.Page(List.of(item),0,6,1,false,false));
        var page=request("/concepts/dpll-algorithm");
        assertEquals(200,page.statusCode());
        assertTrue(page.body().contains("Example practice"));
        assertTrue(page.body().contains("https://www.pbinfo.ro/probleme/1"));
        assertTrue(page.body().contains("Scientific relationships"));
        when(api.learningResources(DPLL,"","",0)).thenReturn(
                new live.curricula.web.catalog.LearningResources.Page(List.of(item),0,6,1,false,true));
        assertFalse(request("/concepts/dpll-algorithm").body().contains("Example practice"));
    }

    @Test void rendersOnlyPublicationBoundReviewedStructures() throws Exception {
        String digest = "a".repeat(64);
        var symbol = new StructuredKnowledge.Expression("symbol", "n", null);
        var number = new StructuredKnowledge.Expression("number", "0", null);
        var condition = new StructuredKnowledge.Expression("ge", null, List.of(symbol, number));
        var premise = new StructuredKnowledge.Premise(BASE + "assertion/premise", null, condition);
        var checked = new StructuredKnowledge.Trace("checked", BASE + "rule/example", "Example rule", List.of(premise));
        var reviewed = new StructuredKnowledge.Entry(BASE + "entry/proposition", "proposition",
                "Reviewed statement", "<script>fixture</script>", "en", "conditional", "Under the fixture premises.",
                "published-reviewed", BASE + "source/reviewed", condition, null, checked);
        var unchecked = new StructuredKnowledge.Entry(BASE + "entry/unverified", "proposition",
                "Unverified draft fixture", "Draft", "en", "conditional", "Fixture premises.",
                "published-reviewed", BASE + "source/reviewed", null, null, null);
        var article = new StructuredKnowledge("curricula-scientific-article/v1", DPLL, digest, List.of(reviewed, unchecked));
        when(api.documentation("dpll-algorithm")).thenReturn(
                new ConceptDocumentation(DPLL, List.of(), List.of(), List.of(), digest, article));

        String html = request("/concepts/dpll-algorithm").body();
        assertTrue(html.contains("Derived propositions"));
        assertTrue(html.contains("Example rule"));
        assertTrue(html.contains("(n ≥ 0)"));
        assertTrue(html.contains("&lt;script&gt;fixture&lt;/script&gt;"));
        assertFalse(html.contains("Unverified draft fixture"));

        when(api.documentation("dpll-algorithm")).thenReturn(
                new ConceptDocumentation(DPLL, List.of(), List.of(), List.of(), "b".repeat(64), article));
        html = request("/concepts/dpll-algorithm").body();
        assertFalse(html.contains("Derived propositions"));
    }

    @Test void contextualReferencesRequireSafeSourcesAndRecordedDirections() throws Exception {
        var incoming = new ConceptDocumentation.ContextReference(BASE + "assertion/context", "scientific-cross-reference",
                "incoming", UNIT, "Recorded relationship", "https://example.test/record",
                "Applies under the recorded assumptions.");
        var invalidSource = new ConceptDocumentation.ContextReference(BASE + "assertion/invalid", "scientific-cross-reference",
                "outgoing", UNIT, "Invalid source fixture", "http://example.test/source", "Unqualified reference.");
        var invalidDirection = new ConceptDocumentation.ContextReference(BASE + "assertion/direction",
                "recommended-learning-context", "incoming", UNIT, "Invalid direction fixture",
                "https://example.test/record", "Unqualified direction.");
        when(api.documentation("dpll-algorithm")).thenReturn(new ConceptDocumentation(DPLL, List.of(),
                List.of(), List.of(), "a".repeat(64), null, List.of(incoming, invalidSource, invalidDirection)));

        var response = request("/concepts/dpll-algorithm");
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("Incoming cross-reference"));
        assertTrue(response.body().contains("https://example.test/record"));
        assertFalse(response.body().contains("Invalid source fixture"));
        assertFalse(response.body().contains("Invalid direction fixture"));
    }

    @Test void rendersRealScientificAndProvenanceFields() throws Exception {
        var response = request("/concepts/dpll-algorithm");
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("DPLL algorithm"));
        assertTrue(response.body().contains("Unit propagation"));
        assertTrue(response.body().contains("Boolean satisfiability"));
        assertTrue(response.body().contains("Scientific relationships"));
        assertTrue(response.body().contains(">Uses<"));
        assertFalse(response.body().contains(USES));
        assertFalse(response.body().contains("test-witness"));
        assertEquals(1, response.body().split("<header\\b", -1).length - 1);
        assertEquals(1, response.body().split("<footer\\b", -1).length - 1);
        var provenance = request("/concepts/dpll-algorithm?view=provenance");
        assertEquals(200, provenance.statusCode());
        assertTrue(provenance.body().contains("test-witness"));
        assertTrue(response.body().contains("Explore relationship graph"));
    }

    @Test void embeddedNeighbourhoodUsesCanonicalIdentityAndPreservesExplorer() throws Exception {
        var overview = request("/concepts/dpll-algorithm");
        assertEquals(200, overview.statusCode());
        assertTrue(overview.body().contains("id=\"concept-neighborhood\""));
        assertTrue(overview.body().contains("data-iri=\"" + DPLL + "\""));
        assertTrue(overview.body().contains("neighborhood-model.js"));
        assertTrue(overview.body().contains("concept-neighborhood.js"));
        assertTrue(overview.body().contains("id=\"neighborhood-dialog\""));
        assertTrue(overview.body().contains("Open standalone graph"));
        assertTrue(request("/concepts/dpll-algorithm?view=connections").body()
                .contains("id=\"concept-neighborhood\""));
        assertFalse(request("/concepts/dpll-algorithm?view=provenance").body()
                .contains("id=\"concept-neighborhood\""));
        var result = new Neighborhood(DPLL, List.of(DPLL, UNIT), List.of(
                new Relationship(UNIT, USES, DPLL, "asserted", "incoming",
                        "scientific", "Unit propagation", ASSERTED)), 1, false,
                List.of(new Neighborhood.NodeDetails(DPLL, "dpll-algorithm", "DPLL algorithm", List.of(LOGIC)),
                        new Neighborhood.NodeDetails(UNIT, "unit-propagation", "Unit propagation", List.of(LOGIC))));
        when(api.neighborhoodByIri(DPLL, 1, "all", "all", "", "")).thenReturn(result);
        var adjacency = request("/graph/by-iri/data?depth=1&iri=" + encode(DPLL));
        assertEquals(200, adjacency.statusCode());
        assertTrue(adjacency.body().contains("incoming"));
        assertTrue(adjacency.body().contains("nodeDetails"));
    }

    @Test void rendersGraphPageAndData() throws Exception {
        var html = request("/concepts/dpll-algorithm/graph");
        assertEquals(200, html.statusCode());
        assertTrue(html.body().contains("concept-graph.js"));
        assertTrue(html.body().contains("graph-domain"));
        assertTrue(html.body().contains("Zoom in"));
        var json = request("/concepts/dpll-algorithm/graph/data?depth=2");
        assertEquals(200, json.statusCode());
        assertTrue(json.body().contains("unit-propagation"));
        assertTrue(json.body().contains("asserted"));
        assertTrue(json.body().contains(ASSERTED));
        assertTrue(json.body().contains("nodeDetails"));
    }

    @Test void forwardsNeighborhoodFiltersAndEvidenceLookup() throws Exception {
        var graph = request("/concepts/dpll-algorithm/graph/data?depth=2&graph=asserted&kind=scientific"
                + "&domain=" + encode(LOGIC) + "&predicate=" + encode(USES));
        assertEquals(200, graph.statusCode());
        verify(api).neighborhood("dpll-algorithm", 2, "asserted", "scientific", LOGIC, USES);

        var provenance = request("/concepts/dpll-algorithm/graph/evidence?predicate=" + encode(USES)
                + "&object=" + encode(UNIT));
        assertEquals(200, provenance.statusCode());
        assertTrue(provenance.body().contains("test-witness"));
        verify(api).edgeProvenance("dpll-algorithm", USES, UNIT);
    }

    @Test void rejectsInvalidGraphAndEvidenceInputs() throws Exception {
        assertEquals(400, request("/concepts/dpll-algorithm/graph/data?depth=6").statusCode());
        assertEquals(400, request("/concepts/dpll-algorithm/graph/data?kind=unknown").statusCode());
        assertEquals(400, request("/concepts/dpll-algorithm/graph/data?predicate=relative").statusCode());
        assertEquals(400, request("/concepts/dpll-algorithm/graph/evidence?predicate=uses&object=unit").statusCode());
    }

    @Test void graphEntryAndConnectionsViewUseCanonicalSlug() throws Exception {
        var entry = request("/graph?concept=dpll-algorithm");
        assertEquals(302, entry.statusCode());
        assertEquals("/concepts/dpll-algorithm/graph", entry.headers().firstValue("location").orElseThrow());
        assertEquals(400, request("/graph?concept=%2fother").statusCode());
        var connections = request("/concepts/dpll-algorithm?view=connections");
        assertEquals(200, connections.statusCode());
        assertTrue(connections.body().contains("article-section section-current"));
        assertTrue(connections.body().contains("aria-current=\"page\">Connections"));
        assertTrue(connections.body().matches("(?s).*>Unit propagation</a>\\s*<span>uses</span>"
                + "\\s*<span>DPLL algorithm</span>.*"));
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
