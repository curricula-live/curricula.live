package live.curricula.web;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import live.curricula.web.catalog.CatalogClient;
import live.curricula.web.catalog.ConceptDocumentation;
import live.curricula.web.catalog.ConceptSummary;
import live.curricula.web.catalog.EducationContext;
import live.curricula.web.catalog.PublicationStatus;
import live.curricula.web.catalog.Scholarly;
import live.curricula.web.catalog.SearchResults;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.http.HttpStatus;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class Phase3PublicPagesTests {
    @LocalServerPort int port;
    @MockitoBean CatalogClient api;
    private final HttpClient http = HttpClient.newHttpClient();

    private HttpResponse<String> get(String route) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + route)).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test void localPlannerUsesRealCatalogAndKeepsAccountGate() throws Exception {
        var c = new ConceptSummary("https://curricula.live/id/formal-sciences/concept/variable","variable","Variable");
        when(api.search("variable")).thenReturn(new SearchResults("variable", List.of(c)));
        var page = get("/planner");
        assertEquals(200, page.statusCode());
        assertTrue(page.body().contains("Local draft"));
        assertTrue(page.body().contains("csrf-token"));
        assertTrue(page.body().contains("Teaching weeks"));
        assertFalse(get("/planner?embedded=true").body().contains("Primary navigation"));
        assertEquals(403, get("/teach").statusCode());
        assertTrue(get("/planner/catalog?q=variable").body().contains(c.iri()));
        assertEquals(400, get("/planner/catalog?q=").statusCode());
        String token = java.util.regex.Pattern.compile("name=\"csrf-token\" content=\"([^\"]+)\"")
                .matcher(page.body()).results().findFirst().orElseThrow().group(1);
        String cookie = page.headers().allValues("Set-Cookie").stream()
                .filter(x -> x.startsWith("JSESSIONID=")).findFirst().orElseThrow().split(";")[0];
        String body = """
                {"start":"2026-09-07","end":"2026-09-14","sessions":[{"weekday":1,"minutes":180}],
                "excluded":[],"tasks":[{"id":"a","minutes":400}],"locked":[]}
                """;
        var req = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/planner/generate"))
                .header("Content-Type","application/json").header("Cookie",cookie)
                .POST(HttpRequest.BodyPublishers.ofString(body));
        assertEquals(403,http.send(req.build(),HttpResponse.BodyHandlers.ofString()).statusCode());
        var result=http.send(req.header("X-CSRF-TOKEN",token).build(),HttpResponse.BodyHandlers.ofString());
        assertEquals(200,result.statusCode(),result.body());
        assertTrue(result.body().contains("\"available\":360"));
        assertTrue(result.body().contains("\"minutes\":40"));
    }

    @Test void downloadablePdfRequiresCsrfAndContainsActualPlan() throws Exception {
        var page = get("/planner");
        String token = java.util.regex.Pattern.compile("name=\"csrf-token\" content=\"([^\"]+)\"")
                .matcher(page.body()).results().findFirst().orElseThrow().group(1);
        String cookie = page.headers().allValues("Set-Cookie").stream()
                .filter(x -> x.startsWith("JSESSIONID=")).findFirst().orElseThrow().split(";")[0];
        String body = """
                {"title":"Plan test — Matematică","identification":"Class 9","period":"2026–2027",
                 "summary":"1 h","notice":"Annual schedule","rows":[{"date":"2026-12-09",
                 "unit":"Programming","lesson":"Values and types","minutes":60,"objectives":"Compare representations",
                 "concepts":"Program variable","interdisciplinary":"Mathematics"}]}
                """;
        var req = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/planner/pdf"))
                .header("Content-Type","application/json").header("Cookie",cookie)
                .POST(HttpRequest.BodyPublishers.ofString(body));
        assertEquals(403,http.send(req.build(),HttpResponse.BodyHandlers.discarding()).statusCode());
        var result=http.send(req.header("X-CSRF-TOKEN",token).build(),HttpResponse.BodyHandlers.ofByteArray());
        assertEquals(200,result.statusCode());
        assertEquals("application/pdf",result.headers().firstValue("Content-Type").orElseThrow());
        assertEquals("no-store",result.headers().firstValue("Cache-Control").orElseThrow());
        assertTrue(result.headers().firstValue("Content-Disposition").orElseThrow().contains("attachment"));
        try(var pdf=org.apache.pdfbox.Loader.loadPDF(result.body())){
            String text=new org.apache.pdfbox.text.PDFTextStripper().getText(pdf);
            assertTrue(text.contains("Plan test — Matematică"));
            assertTrue(text.contains("Values and types"));
            assertTrue(text.contains("Cross-curricular: Mathematics"));
        }
    }

    @Test void utilitiesAndGraphSupportBookmarks() throws Exception {
        assertTrue(get("/privacy").body().contains("Your information"));
        assertTrue(get("/contact").body().contains("Privacy &amp; security"));
        assertTrue(get("/graph").body().contains("Find a starting concept"));
        var concept = new ConceptSummary("https://curricula.live/id/formal-sciences/concept/dpll-algorithm",
                "dpll-algorithm", "DPLL");
        when(api.searchAcross("DPLL")).thenReturn(new SearchResults("DPLL", List.of(concept)));
        assertTrue(get("/graph?q=DPLL").body().contains("/graph/by-iri?iri="));

        String archived = "https://curricula.live/knowledge/computing/overlay/002bd701-c4a9-5e04-a861-40dfab515cf7";
        var result = get("/graph?concept=" + URLEncoder.encode(archived, StandardCharsets.UTF_8));
        assertEquals(302, result.statusCode());
        assertTrue(result.headers().firstValue("Location").orElseThrow().startsWith("https://graph.curricula.live/"));
        assertEquals(400, get("/graph?concept=https%3A%2F%2Fexample.org").statusCode());
    }

    @Test void conceptTabsUseRecordedDefinitionsAndRecognizeMissingEducationData() throws Exception {
        String iri = "https://curricula.live/id/formal-sciences/concept/dpll-algorithm";
        when(api.concept("dpll-algorithm")).thenReturn(new ConceptSummary(iri, "dpll-algorithm", "DPLL"));
        when(api.documentation("dpll-algorithm")).thenReturn(new ConceptDocumentation(iri,
                List.of(new ConceptDocumentation.Definition("Recorded definition", "en"))));
        assertTrue(get("/concepts/dpll-algorithm").body().contains("Recorded definition"));
        assertFalse(get("/concepts/dpll-algorithm?view=curriculum").body().contains("Educational perspectives"));
        assertFalse(get("/concepts/dpll-algorithm?view=pedagogical").body().contains("Teaching notes"));
    }

    @Test void planningIsDisabledAndCanonicalPagesRenderOnlyRecordedEducation() throws Exception {
        assertEquals(403, get("/teach").statusCode());
        assertFalse(get("/").body().contains("Teacher planning"));
        String iri = "https://example.test/learning/concept/algebra";
        String graph = "https://example.test/learning/graph/asserted";
        var concept = new ConceptSummary(iri, "algebra", "Algebra test concept");
        when(api.conceptByIri(iri)).thenReturn(concept);
        when(api.education(iri)).thenReturn(new EducationContext(iri, true, List.of(),
                List.of(new EducationContext.Item("https://example.test/curriculum/test", "", graph)),
                List.of(new EducationContext.Item("Published test note", "en", graph)), false));
        var response = get("/concepts/by-iri?iri=" + URLEncoder.encode(iri, StandardCharsets.UTF_8));
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("Published test note"));
        assertTrue(response.body().contains("https://example.test/curriculum/test"));
        assertFalse(response.body().contains("<h3>Prerequisites</h3>"));
    }

    @Test void sourcesCanBeSelectedByProducerWithoutLosingThePublicationPin() throws Exception {
        String pin = "a".repeat(64);
        var current = new PublicationStatus(true, "fixture-1", pin, null, java.util.Map.of(), 1);
        when(api.publications()).thenReturn(java.util.Map.of("formal-sciences", current, "fixture", current));
        when(api.sources("fixture", 0, null)).thenReturn(new Scholarly.Page<>("fixture-1", pin, 0, 25, List.of(
                new Scholarly.Source("https://example.test/fixture-source", 1))));
        var response = get("/evidence?producer=fixture");
        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("Ontology publication"));
        assertTrue(response.body().contains("fixture vfixture-1"));
        assertTrue(response.body().contains("publication=" + pin + "&amp;producer=fixture"));
    }

    @Test void evidenceLinksPinThePublicationAndHandleRollovers() throws Exception {
        String pin = "b".repeat(64);
        var source = new Scholarly.Source("https://doi.org/10.3233/FAIA336", 25);
        when(api.sources(0, null)).thenReturn(new Scholarly.Page<>("0.8.0", pin, 0, 25, List.of(source)));
        var result = get("/evidence");
        assertEquals(200, result.statusCode());
        assertTrue(result.body().contains("25 recorded assertions"));
        assertTrue(result.body().contains("/evidence?offset=25&amp;publication=" + pin));
        when(api.sources(25, pin)).thenThrow(HttpClientErrorException.create(HttpStatus.CONFLICT,
                "Changed", null, null, null));
        assertEquals(409, get("/evidence?offset=25&publication=" + pin).statusCode());

        var term = new Scholarly.Term("A recorded term", "literal", "http://www.w3.org/2001/XMLSchema#string", "");
        var citation = new Scholarly.Citation("https://example.org/assertion", "https://example.org/subject",
                null, "https://example.org/predicate", term, null, source.iri(), "https://example.org/graph");
        when(api.citations(source.iri(), null, 0, pin))
                .thenReturn(new Scholarly.Page<>("0.8.0", pin, 0, null, List.of(citation)));
        String selected = "/evidence?source=" + URLEncoder.encode(source.iri(), StandardCharsets.UTF_8) + "&publication=" + pin;
        assertTrue(get(selected).body().contains("href=\"" + source.iri() + "\" rel=\"noreferrer\">Open cited source"));
    }
}
