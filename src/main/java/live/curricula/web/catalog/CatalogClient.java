package live.curricula.web.catalog;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Service;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Service
public class CatalogClient {
    private final RestClient client;

    public CatalogClient(@Value("${curricula.api.base-url:http://localhost:8081}") String origin) {
        var http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(2)).build();
        var requests = new JdkClientHttpRequestFactory(http);
        requests.setReadTimeout(Duration.ofSeconds(7));
        client = RestClient.builder().baseUrl(origin).requestFactory(requests).build();
    }

    public LearningResources.Page learningResources(String iri, String provider, String type, int offset) {
        return learningResources(iri, provider, type, "", "", offset);
    }
    public LearningResources.Page learningResources(String iri, String provider, String type, String language, String difficulty, int offset) {
        return client.get().uri(builder -> builder.path("/api/v1/concepts/by-iri/resources")
                .queryParam("iri", "{iri}").queryParam("offset", offset).queryParam("limit", 6)
                .queryParamIfPresent("provider", provider.isBlank() ? Optional.empty() : Optional.of("{provider}"))
                .queryParamIfPresent("type", type.isBlank() ? Optional.empty() : Optional.of("{type}"))
                .queryParamIfPresent("language", language.isBlank() ? Optional.empty() : Optional.of("{language}"))
                .queryParamIfPresent("difficulty", difficulty.isBlank() ? Optional.empty() : Optional.of("{difficulty}"))
                .build(Map.of("iri", iri, "provider", provider, "type", type,"language",language,"difficulty",difficulty)))
                .retrieve().body(LearningResources.Page.class);
    }

    public List<ConceptSummary> browse(int offset, int limit) {
        var result = client.get().uri(builder -> builder.path("/api/v1/concepts")
                .queryParam("offset", offset).queryParam("limit", limit).build())
                .retrieve().body(new ParameterizedTypeReference<List<ConceptSummary>>() {});
        return result == null ? List.of() : result;
    }

    public SearchResults search(String query) {
        return client.get().uri(builder -> builder.path("/api/v1/search")
                .queryParam("q", "{query}").build(query)).retrieve().body(SearchResults.class);
    }

    public ConnectionSearchResults searchConnections(String query) {
        return client.get().uri(builder -> builder.path("/api/v1/relationships/search")
                .queryParam("q", "{query}").build(query)).retrieve().body(ConnectionSearchResults.class);
    }

    public ConceptSummary concept(String slug) {
        return client.get().uri("/api/v1/concepts/{slug}", slug).retrieve().body(ConceptSummary.class);
    }

    public List<Relationship> relationships(String slug, String layer) {
        var result = client.get().uri(builder -> builder.path("/api/v1/concepts/{slug}/relationships")
                .queryParam("graph", layer).build(slug))
                .retrieve().body(new ParameterizedTypeReference<List<Relationship>>() {});
        return result == null ? List.of() : result;
    }

    public List<Relationship> relationshipsByIri(String iri) {
        var result = client.get().uri(builder -> builder.path("/api/v1/concepts/by-iri/relationships")
                .queryParam("iri", "{iri}").build(iri)).retrieve()
                .body(new ParameterizedTypeReference<List<Relationship>>() {});
        return result == null ? List.of() : result;
    }

    public List<Evidence> provenanceByIri(String iri) {
        var result = client.get().uri(builder -> builder.path("/api/v1/concepts/by-iri/provenance")
                .queryParam("iri", "{iri}").build(iri)).retrieve()
                .body(new ParameterizedTypeReference<List<Evidence>>() {});
        return result == null ? List.of() : result;
    }

    public List<Evidence> provenance(String slug) {
        var result = client.get().uri("/api/v1/concepts/{slug}/provenance", slug)
                .retrieve().body(new ParameterizedTypeReference<List<Evidence>>() {});
        return result == null ? List.of() : result;
    }

    public List<Evidence> edgeProvenance(String slug, String predicate, String object) {
        var result = client.get().uri(builder -> builder.path("/api/v1/concepts/{slug}/provenance")
                .queryParam("direction", "outgoing")
                .queryParam("predicate", "{predicate}")
                .queryParam("adjacent", "{object}")
                .build(Map.of("slug", slug, "predicate", predicate, "object", object)))
                .retrieve().body(new ParameterizedTypeReference<List<Evidence>>() {});
        return result == null ? List.of() : result;
    }

    public Neighborhood neighborhood(String slug, int depth, String graph, String kind,
                                     String domain, String predicate) {
        return client.get().uri(builder -> builder.path("/api/v1/concepts/{slug}/neighborhood")
                .queryParam("depth", depth)
                .queryParam("limit", 200)
                .queryParam("graph", graph)
                .queryParam("kind", kind)
                .queryParamIfPresent("domain", domain.isEmpty() ? Optional.empty() : Optional.of("{domain}"))
                .queryParamIfPresent("predicate", predicate.isEmpty() ? Optional.empty() : Optional.of("{predicate}"))
                .build(Map.of("slug", slug, "domain", domain, "predicate", predicate)))
                .retrieve().body(Neighborhood.class);
    }

    public ConceptSummary conceptByIri(String iri) {
        return client.get().uri(builder -> builder.path("/api/v1/concepts/by-iri")
                .queryParam("iri", "{iri}").build(iri)).retrieve().body(ConceptSummary.class);
    }

    public SearchResults searchAcross(String query) {
        return client.get().uri(builder -> builder.path("/api/v1/search").queryParam("producer", "all")
                .queryParam("q", "{query}").build(query)).retrieve().body(SearchResults.class);
    }

    public Neighborhood neighborhoodByIri(String iri, int depth, String graph, String kind, String domain, String predicate) {
        return client.get().uri(builder -> builder.path("/api/v1/concepts/by-iri/neighborhood")
                .queryParam("iri", "{iri}").queryParam("depth", depth).queryParam("limit", 200)
                .queryParam("graph", graph).queryParam("kind", kind)
                .queryParamIfPresent("domain", domain.isEmpty() ? Optional.empty() : Optional.of("{domain}"))
                .queryParamIfPresent("predicate", predicate.isEmpty() ? Optional.empty() : Optional.of("{predicate}"))
                .build(Map.of("iri", iri, "domain", domain, "predicate", predicate)))
                .retrieve().body(Neighborhood.class);
    }

    public List<Evidence> edgeProvenanceByIri(String iri, String predicate, String object) {
        var result = client.get().uri(builder -> builder.path("/api/v1/concepts/by-iri/provenance")
                .queryParam("iri", "{iri}").queryParam("direction", "outgoing")
                .queryParam("predicate", "{predicate}").queryParam("adjacent", "{object}")
                .build(Map.of("iri", iri, "predicate", predicate, "object", object)))
                .retrieve().body(new ParameterizedTypeReference<List<Evidence>>() {});
        return result == null ? List.of() : result;
    }

    public EducationContext education(String iri) {
        return client.get().uri(builder -> builder.path("/api/v1/education").queryParam("iri", "{iri}").build(iri))
                .retrieve().body(EducationContext.class);
    }

    public ConceptDocumentation documentation(String slug) {
        return client.get().uri("/api/v1/concepts/{slug}/documentation", slug)
                .retrieve().body(ConceptDocumentation.class);
    }

    public ConceptDocumentation documentationByIri(String iri) {
        return client.get().uri(builder -> builder.path("/api/v1/concepts/by-iri/documentation")
                .queryParam("iri", "{iri}").build(iri)).retrieve().body(ConceptDocumentation.class);
    }

    public Scholarly.Page<Scholarly.Source> sources(int offset, String publication) {
        return client.get().uri(builder -> builder.path("/api/v1/scholarly/sources")
                .queryParam("offset", offset)
                .queryParamIfPresent("publication", Optional.ofNullable(publication)).build())
                .retrieve().body(new ParameterizedTypeReference<Scholarly.Page<Scholarly.Source>>() {});
    }

    public Scholarly.Page<Scholarly.Citation> citations(String source, String slug, int offset, String publication) {
        return client.get().uri(builder -> {
            builder.queryParam("offset", offset).queryParamIfPresent("publication", Optional.ofNullable(publication));
            if (slug != null) return builder.path("/api/v1/concepts/{slug}/evidence").build(slug);
            return builder.path("/api/v1/scholarly/assertions").queryParam("source", "{source}").build(source);
        }).retrieve().body(new ParameterizedTypeReference<Scholarly.Page<Scholarly.Citation>>() {});
    }

    public Scholarly.Page<Scholarly.Source> sources(String producer, int offset, String publication) {
        return client.get().uri(builder -> builder.path("/api/v1/scholarly/sources")
                .queryParam("producer", "{producer}").queryParam("offset", offset)
                .queryParamIfPresent("publication", Optional.ofNullable(publication)).build(producer))
                .retrieve().body(new ParameterizedTypeReference<Scholarly.Page<Scholarly.Source>>() {});
    }

    public Scholarly.Page<Scholarly.Citation> citationsByProducer(String producer, String source, int offset, String publication) {
        return client.get().uri(builder -> builder.path("/api/v1/scholarly/assertions")
                .queryParam("producer", "{producer}").queryParam("source", "{source}").queryParam("offset", offset)
                .queryParamIfPresent("publication", Optional.ofNullable(publication))
                .build(Map.of("producer", producer, "source", source)))
                .retrieve().body(new ParameterizedTypeReference<Scholarly.Page<Scholarly.Citation>>() {});
    }

    public Map<String, PublicationStatus> publications() {
        return client.get().uri("/api/v1/knowledge/publications")
                .retrieve().body(new ParameterizedTypeReference<Map<String, PublicationStatus>>() {});
    }

    public PublicationStatus publication() {
        return client.get().uri("/api/v1/knowledge/publication")
                .retrieve().body(PublicationStatus.class);
    }

    // Decode the typed scientific response even for expected availability statuses.
    // Unknown error bodies are never exposed to the presentation layer.
    private <T> T formal(String endpoint,String key,String value,int offset,
                         ParameterizedTypeReference<T> type) {
        try {
            return client.get().uri(builder -> {
                builder.path("/api/v1/knowledge/formal/" + endpoint).queryParam(key,"{value}");
                if(offset>=0)builder.queryParam("offset",offset).queryParam("limit",25);
                return builder.build(value);
            }).retrieve().onStatus(status -> status.value()==404 || status.value()==409 || status.value()==503,
                    (request,response) -> {}).body(type);
        } catch(RestClientException ex) { return null; }
    }

    public FormalKnowledge.Scoped<FormalKnowledge.Summary> formalSummary(String concept) {
        return formal("summary","concept",concept,-1,new ParameterizedTypeReference<>(){});
    }
    public FormalKnowledge.Scoped<FormalKnowledge.Page<FormalKnowledge.Evidence>> formalEvidence(String concept,int offset) {
        return formal("evidence","concept",concept,offset,new ParameterizedTypeReference<>(){});
    }
    public FormalKnowledge.Scoped<FormalKnowledge.DeclarationResult> formalDeclaration(String revision) {
        return formal("declaration","revision",revision,-1,new ParameterizedTypeReference<>(){});
    }
    public FormalKnowledge.Scoped<FormalKnowledge.Page<FormalKnowledge.Dependency>> formalDependencies(String revision,int offset) {
        return formal("dependencies","revision",revision,offset,new ParameterizedTypeReference<>(){});
    }
    public FormalKnowledge.NativeResult nativeDeclaration(String revision) {
        return formal("native-declaration","revision",revision,-1,new ParameterizedTypeReference<>(){});
    }
}
