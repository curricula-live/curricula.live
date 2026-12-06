package live.curricula.web.catalog;

import java.util.List;
import java.util.Objects;

public record ConceptDocumentation(String iri, List<Definition> definitions, List<Definition> aliases,
                                   List<Subject> subjects, String manifestSha256, StructuredKnowledge scientificArticle,
                                   List<ContextReference> contextualReferences) {
    public ConceptDocumentation {
        definitions = definitions == null ? List.of() : definitions;
        aliases = aliases == null ? List.of() : aliases;
        subjects = subjects == null ? List.of() : subjects;
        contextualReferences = contextualReferences == null ? List.of() : contextualReferences.stream()
                .limit(40).filter(Objects::nonNull).filter(ContextReference::valid).toList();
    }

    public ConceptDocumentation(String iri, List<Definition> definitions) {
        this(iri, definitions, List.of(), List.of(), null, null, List.of());
    }

    public ConceptDocumentation(String iri, List<Definition> definitions, List<Definition> aliases,
                                List<Subject> subjects, String manifestSha256, StructuredKnowledge scientificArticle) {
        this(iri, definitions, aliases, subjects, manifestSha256, scientificArticle, List.of());
    }

    public record ContextReference(String id, String kind, String direction, String conceptIri,
                                   String label, String sourceIri, String scopeNote) {
        private boolean valid() {
            boolean outgoing = "outgoing".equals(direction);
            boolean validKind = "scientific-cross-reference".equals(kind) && (outgoing || "incoming".equals(direction))
                    || "recommended-learning-context".equals(kind) && outgoing;
            return validKind && StructuredKnowledge.httpsReference(id)
                    && StructuredKnowledge.httpsReference(conceptIri) && StructuredKnowledge.httpsReference(sourceIri)
                    && label != null && !label.isBlank() && scopeNote != null && !scopeNote.isBlank()
                    && scopeNote.length() <= 2000;
        }
    }

    public record Definition(String text, String language) { }
    public record Subject(String iri, String label) { }
}
