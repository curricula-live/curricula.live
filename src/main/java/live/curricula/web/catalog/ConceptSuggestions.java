package live.curricula.web.catalog;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import org.springframework.web.client.RestClientException;

/** A bounded, publication-backed pool. Each page load samples independently from the qualified candidates. */
public final class ConceptSuggestions {
    private static final int CANDIDATES = 32;
    private static final int DISPLAY = 4;
    private final CatalogClient client;
    private final ReentrantLock refresh = new ReentrantLock();
    private volatile Pool pool = new Pool(List.of(), 0);

    private record Candidate(ConceptSummary concept, List<String> subjects, int score) {}
    private record Pool(List<Candidate> items, long until) {}

    public ConceptSuggestions(CatalogClient client) { this.client = client; }

    public List<ConceptSummary> select() {
        if (System.currentTimeMillis() >= pool.until() && refresh.tryLock()) {
            try {
                if (System.currentTimeMillis() >= pool.until()) {
                    var items = sample();
                    pool = new Pool(items, System.currentTimeMillis()
                            + Duration.ofMinutes(items.isEmpty() ? 1 : 15).toMillis());
                }
            } finally { refresh.unlock(); }
        }
        var available = new ArrayList<>(pool.items());
        var usedSubjects = new HashSet<String>();
        var result = new ArrayList<ConceptSummary>();
        while (result.size() < DISPLAY && !available.isEmpty()) {
            var varied = available.stream().filter(candidate -> !candidate.subjects().isEmpty()
                    && candidate.subjects().stream().noneMatch(usedSubjects::contains)).toList();
            var options = varied.isEmpty() ? available : varied;
            int total = options.stream().mapToInt(Candidate::score).sum();
            int ticket = ThreadLocalRandom.current().nextInt(total);
            for (var candidate : options) {
                ticket -= candidate.score();
                if (ticket >= 0) continue;
                result.add(candidate.concept());
                usedSubjects.addAll(candidate.subjects());
                available.remove(candidate);
                break;
            }
        }
        return List.copyOf(result);
    }

    private List<Candidate> sample() {
        try {
            var publication = client.publication();
            if (publication == null || !publication.available() || publication.concepts() < 1) return List.of();
            int count = publication.concepts();
            var concepts = new LinkedHashMap<String, ConceptSummary>();
            for (int i = 0; i < Math.min(8, count); i++) {
                int start = i * count / Math.min(8, count);
                int end = (i + 1) * count / Math.min(8, count);
                int offset = ThreadLocalRandom.current().nextInt(start, Math.max(start + 1, end - 3));
                for (var concept : client.browse(offset, Math.min(4, end - offset))) {
                    if (concept != null && concept.iri() != null && concept.slug() != null &&
                            !concept.slug().isBlank() && concept.label() != null && !concept.label().isBlank())
                        concepts.putIfAbsent(concept.iri(), concept);
                }
            }
            try (var executor = Executors.newFixedThreadPool(8, Thread.ofVirtual().factory())) {
                var tasks = concepts.values().stream().limit(CANDIDATES)
                        .<java.util.concurrent.Callable<Candidate>>map(concept -> () -> qualify(concept, publication)).toList();
                var result = new ArrayList<Candidate>();
                for (var future : executor.invokeAll(tasks, 4, TimeUnit.SECONDS)) {
                    if (future.isCancelled()) continue;
                    try {
                        var candidate = future.get();
                        if (candidate != null) result.add(candidate);
                    } catch (java.util.concurrent.ExecutionException ignored) { /* Unavailable candidate. */ }
                }
                return result.stream().sorted(Comparator.comparingInt(Candidate::score).reversed()).limit(16).toList();
            }
        } catch (RestClientException unavailable) {
            return List.of();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return List.of();
        }
    }

    private Candidate qualify(ConceptSummary concept, PublicationStatus publication) {
        var documentation = client.documentation(concept.slug());
        if (documentation == null || !concept.iri().equals(documentation.iri())) return null;
        boolean defined = documentation.definitions().stream().anyMatch(definition -> definition.text() != null
                && definition.text().strip().split("\\s+").length >= 7);
        var article = documentation.scientificArticle() == null ? List.<StructuredKnowledge.Section>of()
                : documentation.scientificArticle().sections(concept.iri(), publication.manifestSha256());
        boolean formal = article.stream().flatMap(section -> section.items().stream())
                .anyMatch(item -> item.notation() != null && !item.notation().isBlank() || "specification".equals(item.entry().kind()));
        if (!defined && article.isEmpty()) return null;
        long relationships = client.relationships(concept.slug(), "asserted").stream()
                .filter(row -> "scientific".equals(row.kind()) || "taxonomy".equals(row.kind())).limit(5).count();
        if (article.isEmpty() && relationships == 0) return null;
        int resources = 0;
        try {
            var page = client.learningResources(concept.iri(), "", "", 0);
            if (page != null && !page.preview() && page.total() > 0) resources = 3;
        } catch (RestClientException unavailable) { /* Optional evidence. */ }
        return new Candidate(concept, documentation.subjects().stream().map(ConceptDocumentation.Subject::iri)
                .filter(iri -> iri != null && !iri.endsWith("/formal-sciences")).toList(),
                4 + (int) relationships + (article.isEmpty() ? 0 : 6) + (formal ? 5 : 0) + resources);
    }
}
