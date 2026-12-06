package live.curricula.web.catalog;

import java.util.List;

public record EducationContext(String conceptIri, boolean available, List<Item> prerequisites,
                               List<Item> curriculumMappings, List<Item> teachingNotes, boolean truncated) {
    public record Item(String value, String language, String graphIri, String label, String sourceIri) {
        public Item(String value, String language, String graphIri, String label) {
            this(value, language, graphIri, label, null);
        }

        public Item(String value, String language, String graphIri) {
            this(value, language, graphIri, null, null);
        }
    }
}
