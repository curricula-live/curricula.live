(() => {
  const section = document.querySelector("#related-concepts");
  if (!section) return;
  const button = section.querySelector("#related-load");
  const results = section.querySelector("#related-results");
  const broader = "http://www.w3.org/2004/02/skos/core#broader";

  button.addEventListener("click", async () => {
    button.disabled = true;
    results.textContent = "Finding nearby concepts…";
    try {
      const url = new URL(section.dataset.graphUrl, location.origin);
      url.searchParams.set("depth", "2");
      url.searchParams.set("kind", "taxonomy");
      url.searchParams.set("graph", "asserted");
      url.searchParams.set("predicate", broader);
      if (url.pathname.startsWith("/graph/")) url.searchParams.set("iri", section.dataset.iri);
      const response = await fetch(url);
      if (!response.ok) throw new Error("Neighborhood unavailable");
      const graph = await response.json();
      const names = new Map((graph.nodeDetails || []).map(node => [node.iri, node.label]));
      const edges = graph.edges || [];
      const direct = new Set(edges.filter(edge => edge.subject === graph.root || edge.object === graph.root)
        .map(edge => edge.subject === graph.root ? edge.object : edge.subject));
      const topics = new Set(edges.filter(edge => edge.subject === graph.root && edge.predicate === broader
        && edge.graph === "asserted").map(edge => edge.object));
      const candidates = new Map();
      for (const edge of edges) {
        if (edge.predicate !== broader || edge.graph !== "asserted" || !topics.has(edge.object)
            || edge.subject === graph.root || direct.has(edge.subject) || !names.has(edge.subject)) continue;
        const count = edges.filter(item => item.predicate === broader && item.object === edge.object).length;
        const current = candidates.get(edge.subject);
        if (!current || count < current.degree) candidates.set(edge.subject, { topic: edge.object, degree: count });
      }
      const rootWords = new Set((names.get(graph.root) || "").toLowerCase()
        .match(/[\p{L}\p{N}]+/gu) || []);
      function sharedWords(iri) {
        const words = new Set((names.get(iri) || "").toLowerCase().match(/[\p{L}\p{N}]+/gu) || []);
        return [...rootWords].filter(word => word.length > 2 && words.has(word)).length;
      }
      const ranked = [...candidates.entries()].sort((a, b) =>
        sharedWords(b[0]) - sharedWords(a[0]) || a[1].degree - b[1].degree
        || names.get(a[0]).localeCompare(names.get(b[0]))).slice(0, 8);
      results.replaceChildren();
      if (!ranked.length) {
        results.textContent = graph.truncated
          ? "The bounded neighborhood was truncated. Try the graph for more results."
          : "No nearby concepts were found in this neighborhood.";
        return;
      }
      const list = document.createElement("ul");
      for (const [iri, context] of ranked) {
        const item = document.createElement("li");
        const link = document.createElement("a");
        link.href = "/concepts/by-iri?" + new URLSearchParams({ iri });
        link.textContent = names.get(iri);
        item.append(link, document.createTextNode(" · shared broader topic: " + (names.get(context.topic) || "recorded topic")));
        list.append(item);
      }
      results.append(list);
      if (graph.truncated) {
        const note = document.createElement("p");
        note.textContent = "The neighborhood reached its limit. Results may be incomplete.";
        results.append(note);
      }
      button.hidden = true;
    } catch {
      results.textContent = "Nearby concepts are temporarily unavailable.";
      button.disabled = false;
    }
  });
})();
