package live.curricula.web.catalog;

import static live.curricula.web.catalog.ConceptArticle.BROADER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ConceptArticleTests {
    private static final String A = "https://example.test/concept/a";
    private static final String B = "https://example.test/concept/b";
    private static final String C = "https://example.test/concept/c";
    private static final String D = "https://example.test/concept/d";
    private static final ConceptSummary CONCEPT = new ConceptSummary(A, "a", "Root concept");

    @Test
    void derivesOnlyFromTwoAssertedBroaderPremisesInTheirRecordedDirection() {
        var first = edge(A, BROADER, B, "asserted");
        var second = edge(B, BROADER, C, "asserted");
        var inferred = edge(B, BROADER, D, "inferred");
        var incoming = edge(D, BROADER, B, "asserted");
        var association = edge(B, "https://example.test/uses", D, "asserted");
        var neighborhood = new Neighborhood(A, List.of(A, B, C, D),
                List.of(first, second, inferred, incoming, association), 2, false, List.of());
        var derivations = ConceptArticle.derive(CONCEPT, neighborhood);
        assertEquals(1, derivations.size());
        var conclusion = derivations.getFirst();
        assertEquals(C, conclusion.broader());
        assertEquals(first, conclusion.first().assertion());
        assertEquals(second, conclusion.second().assertion());
        assertTrue(ConceptArticle.derive(CONCEPT, new Neighborhood(A, List.of(A, B, C),
                List.of(first, second, edge(A, BROADER, C, "asserted")), 2, false, List.of())).isEmpty());
    }

    @Test
    void derivesNarrowerTaxonomyWithPremisesInTheirAssertedOrder() {
        var first = edge(C, BROADER, B, "asserted");
        var second = edge(B, BROADER, A, "asserted");
        var contextual = edge(D, "http://www.w3.org/2004/02/skos/core#related", B, "asserted");
        var neighborhood = new Neighborhood(A, List.of(A, B, C, D),
                List.of(first, second, contextual), 2, false, List.of());
        var result = ConceptArticle.derive(CONCEPT, neighborhood);
        assertEquals(1, result.size());
        assertTrue(result.getFirst().narrower());
        assertEquals(C, result.getFirst().broader());
        assertEquals(first, result.getFirst().first().assertion());
        assertEquals(second, result.getFirst().second().assertion());
    }

    private static Relationship edge(String subject, String predicate, String object, String layer) {
        return new Relationship(subject, predicate, object, layer, "outgoing", "taxonomy", object,
                "https://example.test/graph/" + layer);
    }
}
