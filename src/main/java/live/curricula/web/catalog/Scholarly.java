package live.curricula.web.catalog;

import java.util.List;

public final class Scholarly {
    private Scholarly() { }
    public record Page<T>(String version, String manifestSha256, int offset, Integer nextOffset, List<T> results) { }
    public record Source(String iri, long assertions) {
        public String displayName() { return sourceLabel(iri); }
    }
    public record SourceGroup(String domain, List<Source> sources) {}
    public static List<SourceGroup> groupSources(List<Source> sources) {
        var groups = new java.util.TreeMap<String, List<Source>>(String.CASE_INSENSITIVE_ORDER);
        for (var source : sources) {
            String domain = "Other recorded identifiers";
            try {
                String host = source.iri() == null ? null : java.net.URI.create(source.iri()).getHost();
                if (host != null) domain = host.toLowerCase(java.util.Locale.ROOT).replaceFirst("^www[.]", "");
            } catch (IllegalArgumentException ignored) {}
            groups.computeIfAbsent(domain, key -> new java.util.ArrayList<>()).add(source);
        }
        return groups.entrySet().stream().map(entry -> new SourceGroup(entry.getKey(), List.copyOf(entry.getValue()))).toList();
    }
    public record Term(String value, String type, String datatype, String language) { }
    public record Citation(String assertionIri, String subjectIri, String subjectSlug, String predicateIri,
                           Term object, String objectSlug, String sourceIri, String graphIri) {
        public String sourceName() { return sourceLabel(sourceIri); }
        public String statementType() { return ConceptArticle.reading(predicateIri); }
    }

    private static String sourceLabel(String iri) {
        if (iri == null) return "Recorded source";
        try {
            var uri = java.net.URI.create(iri);
            String host = uri.getHost();
            if (host == null) return iri;
            String path = uri.getPath();
            String fragment = uri.getFragment();
            String last = fragment == null ? path == null ? "" : path.replaceFirst("/+$", "") : fragment;
            String name = ConceptArticle.label(last);
            return name.isBlank() || name.equals(host) ? host : host + " · " + name;
        } catch (IllegalArgumentException ex) { return iri; }
    }
}
