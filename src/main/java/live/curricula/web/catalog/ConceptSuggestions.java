package live.curricula.web.catalog;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import org.springframework.web.client.RestClientException;

/** Uniform sampling without replacement from the current canonical catalog. */
public final class ConceptSuggestions {
    private final CatalogClient client;
    public ConceptSuggestions(CatalogClient client) { this.client = client; }
    public List<ConceptSummary> select() { return select(4); }
    public List<ConceptSummary> select(int count) {
        try {
            var publication = client.publication();
            if (publication == null || !publication.available() || publication.concepts() < 1) return List.of();
            int size = publication.concepts();
            var offsets = new HashSet<Integer>();
            var result = new ArrayList<ConceptSummary>();
            while (offsets.size() < Math.min(count, size)) {
                int offset = ThreadLocalRandom.current().nextInt(size);
                if (!offsets.add(offset)) continue;
                var page = client.browse(offset, 1);
                if (!page.isEmpty()) result.add(page.getFirst());
            }
            return List.copyOf(result);
        } catch (RestClientException unavailable) { return List.of(); }
    }
}
