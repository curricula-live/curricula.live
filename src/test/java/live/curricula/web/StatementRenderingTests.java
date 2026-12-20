package live.curricula.web;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.regex.Pattern;
import live.curricula.web.catalog.*;
import live.curricula.web.catalog.StructuredKnowledge.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.RestClientException;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "curricula.concept.statement-navigation.enabled=true")
class StatementRenderingTests {
    private static final String IRI = "https://curricula.live/id/formal-sciences/concept/test";
    private static final String DIGEST = "b".repeat(64);
    private static final String PATH = "/concepts/test";
    @LocalServerPort int port;
    @MockitoBean CatalogClient api;
    private final HttpClient http = HttpClient.newHttpClient();

    @BeforeEach void setUp() {
        var summary = new ConceptSummary(IRI, "test", "Fixture");
        when(api.concept("test")).thenReturn(summary);
        when(api.conceptByIri(IRI)).thenReturn(summary);
    }

    private Entry observation() {
        return new Entry(IRI + "/entry","observation","A <record>","Body", "en", "scoped",
                "Limited scope", "published-reviewed", IRI, null, null, null);
    }

    private ConceptDocumentation documentation(String iri, String manifest, List<Entry> entries) {
        var article = new StructuredKnowledge("curricula-scientific-article/v1", iri, manifest, entries);
        return new ConceptDocumentation(IRI, List.of(), List.of(), List.of(), DIGEST, article);
    }

    private String get(String path) throws Exception {
        var response = http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        return response.body();
    }

    @Test void linksHaveOneDestinationAndPreserveRecordedRolesAndScope() throws Exception {
        var spec = new Entry(IRI + "/spec","specification","Specification","Body", "en", "algorithm-variant",
                "One variant", "published-reviewed", IRI, null, List.of(new Condition("invariant","Stays",null)), null);
        var trace = new Trace("checked", IRI + "/rule","Rule", List.of(new Premise(IRI + "/a","Evidence",null)));
        var prop = new Entry(IRI + "/prop","proposition","Claim","Body", "en", "conditional",
                "Scope", "published-reviewed", IRI, null, null, trace);
        var doc = documentation(IRI, DIGEST, List.of(observation(), spec, prop));
        when(api.documentation("test")).thenReturn(doc);
        when(api.documentationByIri(IRI)).thenReturn(doc);
        String body = get(PATH);
        String canonical = get("/concepts/by-iri?iri=" + IRI);
        for (String expected : List.of("In this article","Observations","Conditional propositions",
                "Invariant","A &lt;record&gt;","Source and record","Derivation and premises")) {
            assertTrue(body.contains(expected), expected);
        }
        assertFalse(body.contains("Observations and properties"));
        assertFalse(body.contains("Derived propositions"));
        assertFalse(body.contains("A <record>"));
        var links = Pattern.compile("href=\"#(stmt-[a-z0-9-]+)\"").matcher(body).results()
                .map(m -> m.group(1)).distinct().toList();
        assertEquals(6, links.size());
        for (String id : links) {
            var match = Pattern.compile("id=\"" + id + "\"");
            assertEquals(1, match.matcher(body).results().count());
            assertEquals(1, match.matcher(canonical).results().count());
        }
        assertFalse(get(PATH + "?view=connections").contains("statement-map"));
    }

    @Test void navigationDoesNotReplaceOrEnableLearningResources() throws Exception {
        when(api.documentation("test")).thenReturn(documentation(IRI, DIGEST, List.of(observation())));
        var item = new LearningResources.Item("pbinfo:problems:1", "pbinfo",
                "PROGRAMMING_PROBLEM", "Practice fixture", "ro", "https://www.pbinfo.ro/probleme/1",
                null, null, null, null, List.of("PRACTISES"), "VERIFIED");
        when(api.learningResources(IRI, "", "", 0)).thenReturn(
                new LearningResources.Page(List.of(item), 0, 6, 1, false, false),
                new LearningResources.Page(List.of(item), 0, 6, 1, false, true));
        String visible = get(PATH);
        assertTrue(visible.contains("Practice fixture") && visible.contains("statement-map"));
        String privateOnly = get(PATH);
        assertFalse(privateOnly.contains("Practice fixture"));
        assertTrue(privateOnly.contains("statement-map"));
    }

    @Test void sparseMismatchedAndUnavailableDocumentationStayUnenhanced() throws Exception {
        when(api.documentation("test")).thenReturn(null,
                documentation(IRI + "/other", DIGEST, List.of(observation())),
                documentation(IRI, "a".repeat(64), List.of(observation())),
                documentation(IRI, DIGEST, List.of())).thenThrow(new RestClientException("offline"));
        for (int i = 0; i < 5; i++) {
            String html = get(PATH);
            assertFalse(html.contains("statement-map"));
            assertFalse(html.contains("scientific-entries"));
            assertTrue(html.contains("Concept views"));
        }
    }
}
