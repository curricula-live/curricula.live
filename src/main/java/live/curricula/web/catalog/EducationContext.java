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

        public PlacementLabel placementLabel() {
            if (label == null) return new PlacementLabel(value, null);
            // Formal Sciences records the course, edition, stage, section and page in this order.
            String[] parts = label.split(" \\| ", -1);
            if (parts.length != 5 || java.util.Arrays.stream(parts).anyMatch(String::isBlank)) {
                return new PlacementLabel(label, null);
            }
            return new PlacementLabel(parts[3], String.join(" · ", parts[0], parts[1], parts[2], parts[4]));
        }
    }

    public record PlacementLabel(String title, String detail) {}
}
