package live.curricula.web.catalog;

import java.util.List;

public record ConceptDocumentation(String iri, List<Definition> definitions, List<Definition> aliases,
                                   List<Subject> subjects, String manifestSha256, StructuredKnowledge scientificArticle,
                                   List<ContextReference> contextualReferences) {
    public ConceptDocumentation {
        definitions = definitions == null ? List.of() : definitions;
        aliases = aliases == null ? List.of() : aliases;
        subjects = subjects == null ? List.of() : subjects;
        contextualReferences = contextualReferences == null ? List.of() : contextualReferences;
    }

    public ConceptDocumentation(String iri, List<Definition> definitions) {
        this(iri, definitions, List.of(), List.of(), null, null, List.of());
    }

    public ConceptDocumentation(String iri, List<Definition> definitions, List<Definition> aliases,
                                List<Subject> subjects, String manifestSha256, StructuredKnowledge scientificArticle) {
        this(iri, definitions, aliases, subjects, manifestSha256, scientificArticle, List.of());
    }

    public record ContextReference(String id, String kind, String direction, String conceptIri,
                                   String label, String sourceIri, String scopeNote) {}

    public record Definition(String text, String language) { }
    public record Subject(String iri, String label) { }
}
