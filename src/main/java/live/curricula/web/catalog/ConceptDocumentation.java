package live.curricula.web.catalog;

import java.util.List;

public record ConceptDocumentation(String iri, List<Definition> definitions, List<Definition> aliases,
                                   List<Subject> subjects) {
    public ConceptDocumentation {
        definitions = definitions == null ? List.of() : definitions;
        aliases = aliases == null ? List.of() : aliases;
        subjects = subjects == null ? List.of() : subjects;
    }

    public ConceptDocumentation(String iri, List<Definition> definitions) {
        this(iri, definitions, List.of(), List.of());
    }

    public record Definition(String text, String language) { }
    public record Subject(String iri, String label) { }
}
