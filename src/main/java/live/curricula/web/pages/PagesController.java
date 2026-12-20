package live.curricula.web.pages;

import jakarta.servlet.http.HttpServletResponse;
import java.net.URI;
import java.util.List;
import live.curricula.web.catalog.CatalogClient;
import live.curricula.web.catalog.ConceptArticle;
import live.curricula.web.catalog.ConceptSummary;
import live.curricula.web.catalog.Evidence;
import live.curricula.web.catalog.GraphArchive;
import live.curricula.web.catalog.Neighborhood;
import live.curricula.web.catalog.StatementNavigation;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

@Controller
public class PagesController {
    private static final List<String> GRAPHS = List.of("all", "asserted", "inferred", "alignments");
    private static final List<String> KINDS = List.of("all", "scientific", "taxonomy", "association", "mapping", "other");
    private final CatalogClient client;
    @org.springframework.beans.factory.annotation.Value("${curricula.resources.private-preview:false}")
    private boolean resourcePreview;
    @org.springframework.beans.factory.annotation.Value("${curricula.concept.statement-navigation.enabled:false}")
    private boolean statementNavigation;
    @org.springframework.beans.factory.annotation.Value("${server.address:}")
    private String bindAddress;

    private final GraphArchive archive;
    private final live.curricula.web.catalog.ConceptSuggestions suggestions;

    public PagesController(CatalogClient client, GraphArchive archive) {
        this.client = client;
        this.archive = archive;
        this.suggestions = new live.curricula.web.catalog.ConceptSuggestions(client);
    }

    @GetMapping("/")
    public String home() { return "home"; }

    @GetMapping("/concept-suggestions") @ResponseBody
    public List<ConceptSummary> conceptSuggestions(HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        return suggestions.select();
    }

    @GetMapping("/random-concept")
    public ResponseEntity<Void> randomConcept() {
        var selected = suggestions.select(1);
        URI destination = selected.isEmpty()
                ? URI.create("/search?category=concepts")
                : UriComponentsBuilder.fromPath("/concepts/by-iri")
                    .queryParam("iri", "{iri}").encode()
                    .buildAndExpand(selected.getFirst().iri()).toUri();
        return ResponseEntity.status(HttpStatus.FOUND)
                .header("Cache-Control", "no-store")
                .location(destination).build();
    }

    @GetMapping("/about")
    public String about() { return "about"; }

    @GetMapping("/search")
    public String search(@RequestParam(defaultValue = "") String q,
                         @RequestParam(defaultValue = "all") String category, Model model) {
        populateSearch(q.strip(), searchCategory(category), model);
        return "search";
    }

    @GetMapping("/search/results")
    public String searchResults(@RequestParam(defaultValue = "") String q,
                                @RequestParam(defaultValue = "all") String category,
                                Model model, HttpServletResponse response) {
        String query = q.strip();
        String resultType = searchCategory(category);
        populateSearch(query, resultType, model);
        String bookmark = UriComponentsBuilder.fromPath("/search")
                .queryParam("q", "{query}").queryParam("category", resultType)
                .encode().buildAndExpand(query).toUriString();
        response.setHeader("HX-Push-Url", bookmark);
        return "fragments/results :: results";
    }

    private String searchCategory(String category) {
        return switch (category) {
            case "concepts", "connections" -> category;
            default -> "all";
        };
    }

    private void populateSearch(String query, String category, Model model) {
        populateSearch(query, category, model, false);
    }

    private void populateSearch(String query, String category, Model model, boolean acrossProducers) {
        model.addAttribute("query", query);
        model.addAttribute("category", category);
        model.addAttribute("searched", !query.isBlank());
        model.addAttribute("results", List.of());
        model.addAttribute("connections", List.of());
        model.addAttribute("conceptsUnavailable", false);
        model.addAttribute("connectionsUnavailable", false);
        model.addAttribute("connectionsInvalid", false);
        model.addAttribute("archiveResults", List.of());
        boolean invalidQuery = query.codePointCount(0, query.length()) > 160;
        model.addAttribute("invalidQuery", invalidQuery);
        if (query.isBlank() || invalidQuery) return;
        if (!category.equals("connections")) model.addAttribute("archiveResults", archive.search(query));

        if (!category.equals("connections")) {
            try {
                var result = acrossProducers ? client.searchAcross(query) : client.search(query);
                if (result != null && result.concepts() != null) {
                    model.addAttribute("results", result.concepts());
                    if (result.concepts().isEmpty()) model.addAttribute("searchSuggestion", result.suggestion());
                }
            } catch (RestClientException exception) {
                model.addAttribute("conceptsUnavailable", true);
            }
        }
        if (!category.equals("concepts")) {
            try {
                var result = client.searchConnections(query);
                if (result != null && result.connections() != null) model.addAttribute("connections", result.connections());
            } catch (HttpClientErrorException.BadRequest exception) {
                model.addAttribute("connectionsInvalid", true);
            } catch (RestClientException exception) {
                model.addAttribute("connectionsUnavailable", true);
            }
        }
    }

    @GetMapping("/concepts/{slug}")
    public String concept(@PathVariable String slug, @RequestParam(defaultValue = "overview") String view,
                          Model model, HttpServletResponse response) {
        model.addAttribute("slug", slug);
        model.addAttribute("unavailable", false);
        ConceptSummary concept;
        try {
            concept = client.concept(slug);
        } catch (HttpClientErrorException.NotFound exception) {
            response.setStatus(404);
            return "concept";
        } catch (RestClientException exception) {
            model.addAttribute("unavailable", true);
            response.setStatus(503);
            return "concept";
        }
        populateArticle(concept, slug, view, model);
        return "concept";
    }

    private void populateArticle(ConceptSummary concept, String slug, String view, Model model) {
        model.addAttribute("concept", concept);
        if (concept == null) return;
        String activeView = switch (view) {
            case "connections", "curriculum", "pedagogical", "provenance" -> view;
            default -> "overview";
        };
        String iri = concept.iri();
        model.addAttribute("overviewUrl", articleUrl(slug, iri, "overview"));
        model.addAttribute("connectionsUrl", articleUrl(slug, iri, "connections"));
        model.addAttribute("provenanceUrl", articleUrl(slug, iri, "provenance"));
        model.addAttribute("graphUrl", slug == null
                ? UriComponentsBuilder.fromPath("/graph/by-iri").queryParam("iri", "{iri}")
                        .encode().buildAndExpand(iri).toUriString()
                : UriComponentsBuilder.fromPath("/concepts/{slug}/graph").encode().buildAndExpand(slug).toUriString());
        model.addAttribute("activeView", activeView);
        model.addAttribute("broaderTopics", List.of());
        model.addAttribute("definitions", List.of());
        model.addAttribute("compactConceptViews", statementNavigation);
        model.addAttribute("structuredSections", List.of());
        model.addAttribute("articleCrossReferences", List.of());
        model.addAttribute("recommendedLearningContext", List.of());
        model.addAttribute("scientificStatements", List.of());
        model.addAttribute("scientificLinks", List.of());
        model.addAttribute("foundationStatements", List.of());
        model.addAttribute("applicationStatements", List.of());
        model.addAttribute("additionalScientificStatements", List.of());
        model.addAttribute("contextLinks", List.of());
        model.addAttribute("otherStatements", List.of());
        model.addAttribute("mappings", List.of());
        model.addAttribute("derivations", List.of());
        model.addAttribute("evidence", List.of());

        articleSection(model, () -> {
            var documentation = slug == null ? client.documentationByIri(iri) : client.documentation(slug);
            if (documentation != null) {
                model.addAttribute("definitions", documentation.definitions());
                model.addAttribute("aliases", documentation.aliases());
                model.addAttribute("subjects", documentation.subjects());
                if ("overview".equals(activeView) && iri.equals(documentation.iri())) {
                    model.addAttribute("articleCrossReferences", documentation.contextualReferences().stream()
                            .filter(reference -> "scientific-cross-reference".equals(reference.kind())).toList());
                    model.addAttribute("recommendedLearningContext", documentation.contextualReferences().stream()
                            .filter(reference -> "recommended-learning-context".equals(reference.kind())).toList());
                }
                if ("overview".equals(activeView) && iri.equals(documentation.iri())
                        && documentation.scientificArticle() != null) {
                    var sections = documentation.scientificArticle().sections(iri, documentation.manifestSha256());
                    if (statementNavigation && !sections.isEmpty()) {
                        var navigation = StatementNavigation.from(sections);
                        sections = navigation.sections();
                        if (!navigation.targets().isEmpty()) model.addAttribute("statementTargets", navigation.targets());
                    }
                    model.addAttribute("structuredSections", sections);
                }
            }
        });
        if ("overview".equals(activeView) || "connections".equals(activeView)) {
            articleSection(model, () -> {
                var relationships = slug == null ? client.relationshipsByIri(iri) : client.relationships(slug, "all");
                // Direct asserted broader topics, not a hierarchy inferred from associations.
                model.addAttribute("broaderTopics", relationships.stream()
                        .filter(edge -> iri.equals(edge.subject()) && ConceptArticle.BROADER.equals(edge.predicate())
                                && "asserted".equals(edge.graph()) && edge.object() != null
                                && edge.object().startsWith("https://curricula.live/id/formal-sciences/concept/"))
                        .map(edge -> new ConceptArticle.Link(edge.object(),
                                edge.objectLabel() == null || edge.objectLabel().equals(edge.object())
                                        ? ConceptArticle.label(edge.object()) : edge.objectLabel(), false))
                        .distinct().limit(4).toList());
                var statements = ConceptArticle.statements(concept, "overview".equals(activeView)
                        ? ConceptArticle.overviewRelationships(relationships) : relationships);
                var scientific = statements.stream()
                        .filter(statement -> "scientific".equals(statement.assertion().kind())).toList();
                model.addAttribute("scientificStatements", scientific);
                var foundations = statements.stream().filter(row -> "foundations".equals(ConceptArticle.perspective(row))).toList();
                var applications = statements.stream().filter(row -> "applications".equals(ConceptArticle.perspective(row))).toList();
                var additional = scientific.stream().filter(row -> "other".equals(ConceptArticle.perspective(row))).toList();
                model.addAttribute("foundationStatements", foundations);
                model.addAttribute("applicationStatements", applications);
                model.addAttribute("additionalScientificStatements", additional);
                model.addAttribute("foundationLinks", ConceptArticle.linkGroups(foundations, 6));
                model.addAttribute("applicationLinks", ConceptArticle.linkGroups(applications, 6));
                model.addAttribute("mappings", statements.stream()
                        .filter(statement -> "mapping".equals(statement.assertion().kind())).toList());
                var context = statements.stream()
                        .filter(statement -> !"scientific".equals(statement.assertion().kind())
                                && !"mapping".equals(statement.assertion().kind())
                                && "context".equals(ConceptArticle.perspective(statement))).toList();
                model.addAttribute("otherStatements", context);
                if ("overview".equals(activeView)) {
                    model.addAttribute("scientificLinks", ConceptArticle.linkGroups(additional, 6));
                    model.addAttribute("contextLinks", ConceptArticle.linkGroups(context, 8));
                    model.addAttribute("hasBroaderTopic", relationships.stream().anyMatch(edge ->
                            iri.equals(edge.subject()) && ConceptArticle.BROADER.equals(edge.predicate())
                                    && "asserted".equals(edge.graph())));
                }
                model.addAttribute("relationshipsAtLimit", relationships.size() >= 100);
            });
        }
        if ("overview".equals(activeView) || "connections".equals(activeView)) {
            articleSection(model, () -> {
                var neighborhood = slug == null
                        ? client.neighborhoodByIri(iri, 2, "asserted", "taxonomy", "", ConceptArticle.BROADER)
                        : client.neighborhood(slug, 2, "asserted", "taxonomy", "", ConceptArticle.BROADER);
                model.addAttribute("derivations", ConceptArticle.derive(concept, neighborhood));
                model.addAttribute("derivationsTruncated", neighborhood != null && neighborhood.truncated());
            });
        }
        if ("overview".equals(activeView) && iri != null &&
                iri.startsWith("https://curricula.live/id/formal-sciences/concept/")) {
            loadLearningResources(iri, "", "", 0, model);
        }
        if ("overview".equals(activeView) && iri.startsWith("https://curricula.live/id/formal-sciences/concept/")) {
            var summary = client.formalSummary(iri);
            if (summary != null && summary.result() != null
                    && "AVAILABLE".equals(summary.result().availability())
                    && iri.equals(summary.result().concept()) && summary.result().reviewedAlignments() > 0) {
                model.addAttribute("formalSummary", summary.result());
            }
        }
        if ("curriculum".equals(activeView) || "pedagogical".equals(activeView) || "overview".equals(activeView)) {
            addEducation(iri, model);
        }
        if ("provenance".equals(activeView)) {
            articleSection(model, () -> model.addAttribute("evidence",
                    slug == null ? client.provenanceByIri(iri) : client.provenance(slug)));
        }
    }

    @GetMapping("/learning-resources")
    public String learningResources(@RequestParam String iri,
            @RequestParam(defaultValue = "") String provider, @RequestParam(defaultValue = "") String type,
            @RequestParam(defaultValue = "") String language, @RequestParam(defaultValue = "") String difficulty,
            @RequestParam(defaultValue = "0") int offset, Model model) {
        loadLearningResources(iri, provider, type, language, difficulty, offset, model);
        model.addAttribute("resourceFragmentRequested", true);
        return "fragments/learning-resources :: section";
    }

    private void loadLearningResources(String iri, String provider, String type, int offset, Model model) {
        loadLearningResources(iri,provider,type,"","",offset,model);
    }
    private void loadLearningResources(String iri, String provider, String type, String language, String difficulty, int offset, Model model) {
        model.addAttribute("resourceIri", iri);
        model.addAttribute("resourceProvider", provider);
        model.addAttribute("resourceType", type);
        model.addAttribute("resourceLanguage", language);
        model.addAttribute("resourceDifficulty", difficulty);
        try {
            var page = language.isBlank() && difficulty.isBlank() ? client.learningResources(iri, provider, type, offset) : client.learningResources(iri,provider,type,language,difficulty,offset);
            if (page != null && (!page.preview() || resourcePreview && "127.0.0.1".equals(bindAddress))) {
                model.addAttribute("learningResources", page);
            }
        } catch (RestClientException ex) {
            model.addAttribute("resourcesUnavailable", true);
        }
    }

    private static String articleUrl(String slug, String iri, String view) {
        var path = slug == null
                ? UriComponentsBuilder.fromPath("/concepts/by-iri").queryParam("iri", "{key}")
                : UriComponentsBuilder.fromPath("/concepts/{key}");
        if (!"overview".equals(view)) path.queryParam("view", view);
        return path.encode().buildAndExpand(slug == null ? iri : slug).toUriString();
    }

    private void articleSection(Model model, Runnable load) {
        try {
            load.run();
        } catch (RestClientException exception) {
            model.addAttribute("articleSectionUnavailable", true);
        }
    }

    @GetMapping(value = "/graph", params = "!concept")
    public String graphChooser(@RequestParam(defaultValue = "") String q, Model model) {
        populateSearch(q.strip(), "concepts", model, true);
        return "graph-chooser";
    }

    @GetMapping(value = "/graph", params = "concept")
    public ResponseEntity<Void> graphEntry(@RequestParam(defaultValue = "") String concept) {
        if (GraphArchive.isLegacyIri(concept)) {
            return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(GraphArchive.legacyUrl(concept))).build();
        }
        if (isCanonicalCandidate(concept)) {
            URI path = UriComponentsBuilder.fromPath("/graph/by-iri").queryParam("iri", "{iri}")
                    .encode().buildAndExpand(concept).toUri();
            return ResponseEntity.status(HttpStatus.FOUND).location(path).build();
        }
        if (!concept.isBlank() && !concept.matches("[a-z0-9][-a-z0-9]{0,127}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a canonical concept slug");
        }
        String path = concept.isBlank() ? "/graph" : "/concepts/" + concept + "/graph";
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create(path)).build();
    }

    @GetMapping("/concepts/{slug}/graph")
    public String graph(@PathVariable String slug, @RequestParam(defaultValue = "false") boolean embedded, Model model, HttpServletResponse response) {
        model.addAttribute("graphEmbedded", embedded);
        model.addAttribute("slug", slug);
        model.addAttribute("concept", null);
        model.addAttribute("unavailable", false);
        try { model.addAttribute("concept", client.concept(slug)); }
        catch (HttpClientErrorException.NotFound exception) { response.setStatus(404); }
        catch (RestClientException exception) {
            model.addAttribute("unavailable", true);
            response.setStatus(503);
        }
        return "graph";
    }

    @GetMapping("/graph/by-iri")
    public String graphByIri(@RequestParam String iri, @RequestParam(defaultValue = "false") boolean embedded, Model model, HttpServletResponse response) {
        model.addAttribute("graphEmbedded", embedded);
        addCanonical(iri, model, response);
        return "graph";
    }

    @GetMapping("/concepts/by-iri")
    public String canonicalConcept(@RequestParam String iri, @RequestParam(defaultValue = "overview") String view,
                                   Model model, HttpServletResponse response) {
        addCanonical(iri, model, response);
        populateArticle((ConceptSummary) model.getAttribute("concept"), null, view, model);
        return "concept";
    }

    private void addCanonical(String iri, Model model, HttpServletResponse response) {
        if (!isCanonicalCandidate(iri)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Expected a canonical HTTP(S) IRI");
        model.addAttribute("iri", iri);
        model.addAttribute("unavailable", false);
        try { model.addAttribute("concept", client.conceptByIri(iri)); }
        catch (HttpClientErrorException.NotFound failure) { response.setStatus(404); }
        catch (RestClientException failure) {
            model.addAttribute("unavailable", true);
            response.setStatus(503);
        }
    }

    private void addEducation(String iri, Model model) {
        try { model.addAttribute("education", client.education(iri)); }
        catch (RestClientException failure) { model.addAttribute("educationUnavailable", true); }
    }

    @ResponseBody
    @GetMapping("/graph/by-iri/data")
    public Neighborhood graphDataByIri(@RequestParam String iri, @RequestParam(defaultValue = "2") int depth,
                                       @RequestParam(defaultValue = "all") String graph,
                                       @RequestParam(defaultValue = "all") String kind,
                                       @RequestParam(defaultValue = "") String domain,
                                       @RequestParam(defaultValue = "") String predicate) {
        if (!isCanonicalCandidate(iri)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid concept IRI");
        validateGraphRequest(depth, graph, kind, domain, predicate);
        return catalogResult(() -> client.neighborhoodByIri(iri, depth, graph, kind, domain, predicate));
    }

    @ResponseBody
    @GetMapping("/graph/by-iri/evidence")
    public List<Evidence> evidenceByIri(@RequestParam String iri, @RequestParam String predicate,
                                        @RequestParam String object) {
        if (!isCanonicalCandidate(iri) || !isAbsoluteIri(predicate) || !isAbsoluteIri(object)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid evidence IRIs");
        }
        return catalogResult(() -> client.edgeProvenanceByIri(iri, predicate, object));
    }

    private static <T> T catalogResult(java.util.function.Supplier<T> request) {
        try { return request.get(); }
        catch (HttpClientErrorException.NotFound failure) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Concept not found");
        } catch (HttpClientErrorException.BadRequest failure) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid graph request");
        } catch (RestClientException failure) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Knowledge API unavailable");
        }
    }

    private static boolean isCanonicalCandidate(String value) {
        return isAbsoluteIri(value) && (value.startsWith("https://") || value.startsWith("http://"))
                && value.contains("/concept/") && !GraphArchive.isLegacyIri(value);
    }

    @ResponseBody
    @GetMapping("/concepts/{slug}/graph/data")
    public Neighborhood graphData(@PathVariable String slug,
                                  @RequestParam(defaultValue = "2") int depth,
                                  @RequestParam(defaultValue = "all") String graph,
                                  @RequestParam(defaultValue = "all") String kind,
                                  @RequestParam(defaultValue = "") String domain,
                                  @RequestParam(defaultValue = "") String predicate) {
        validateGraphRequest(depth, graph, kind, domain, predicate);
        return catalogResult(() -> client.neighborhood(slug, depth, graph, kind, domain, predicate));
    }

    private static void validateGraphRequest(int depth, String graph, String kind, String domain, String predicate) {
        if (depth < 1 || depth > 5) throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Depth must be 1..5");
        if (!GRAPHS.contains(graph) || !KINDS.contains(kind)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown graph or relation category");
        }
        if ((!domain.isEmpty() && !isAbsoluteIri(domain)) ||
                (!predicate.isEmpty() && !isAbsoluteIri(predicate))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Domain and predicate must be absolute IRIs");
        }
    }

    @ResponseBody
    @GetMapping("/concepts/{slug}/graph/evidence")
    public List<Evidence> edgeEvidence(@PathVariable String slug, @RequestParam String predicate,
                                      @RequestParam String object) {
        if (!isAbsoluteIri(predicate) || !isAbsoluteIri(object)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Predicate and object must be absolute IRIs");
        }
        return catalogResult(() -> client.edgeProvenance(slug, predicate, object));
    }

    private static boolean isAbsoluteIri(String value) {
        if (value.length() > 2048) return false;
        try { return URI.create(value).isAbsolute(); }
        catch (IllegalArgumentException exception) { return false; }
    }
}
