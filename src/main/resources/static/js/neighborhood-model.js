/* Shared graph semantics and bounded one-hop neighbourhood selection. */
(function (scope) {
  "use strict";
  const SKOS = "http://www.w3.org/2004/02/skos/core#";
  const vocab = "https://curricula.live/id/formal-sciences/vocab/";
  const readings = new Map([
    [SKOS + "broader", "broader concept"], [SKOS + "narrower", "narrower concept"],
    [SKOS + "related", "related to"], [SKOS + "exactMatch", "exact match"],
    [SKOS + "closeMatch", "close match"], [vocab + "partOf", "part of"],
    [vocab + "implementedBy", "implemented by"]
  ]);
  const predicateLabel = iri => readings.get(iri) || iri.split(/[/#]/).at(-1)
    ?.replace(/([a-z0-9])([A-Z])/g, "$1 $2").replace(/[-_]/g, " ").toLowerCase() || iri;
  const foundations = new Set("uses specializes hasProperty hasConstituentType hasInputStructure hasOperandType requiresPremise requiresAssumption requires subtypeOf containsSymbol hasFormulationComponent hasModelingAssumption hasDiscretization hasApproximation hasWeakFormulation invokesAlgorithm usesReferenceDistribution implementsAlgorithm".split(" "));
  const applications = new Set("includedIn partOf implementedBy propertyOf supportsOperation represents canTarget canDescribe introducesEntityType computes solves guarantees appliesToModel analyzes recognizesExactly producesEstimate isSolutionOf estimates proves".split(" "));
  const inverseReadings = new Map(Object.entries({
    uses:"used by", specializes:"specializations", hasProperty:"property of", hasConstituentType:"constituent type of",
    hasInputStructure:"accepted by", hasOperandType:"operations on this type", requiresPremise:"required as a premise by",
    requiresAssumption:"assumed by", requires:"required by", subtypeOf:"subtypes", containsSymbol:"used as a symbol in",
    hasFormulationComponent:"component of", hasModelingAssumption:"modeling assumption of", hasDiscretization:"discretization of",
    hasApproximation:"approximation of", hasWeakFormulation:"weak formulation of", invokesAlgorithm:"invoked by",
    usesReferenceDistribution:"reference distribution for", implementsAlgorithm:"implemented by", includedIn:"includes",
    partOf:"has part", implementedBy:"implements", propertyOf:"has property", supportsOperation:"supported by",
    represents:"represented by", canTarget:"targeted by", canDescribe:"described by", introducesEntityType:"introduced by",
    computes:"computed by", solves:"solved by", guarantees:"guaranteed by", appliesToModel:"methods applied to this model",
    analyzes:"analyzed by", recognizesExactly:"recognized by", producesEstimate:"estimate produced by",
    isSolutionOf:"has solution", estimates:"estimated by", proves:"proved by"
  }));
  function perspective(edge, focus) {
    const incoming = edge.object === focus;
    const predicate = edge.predicate;
    const name = predicate.startsWith(vocab) ? predicate.slice(vocab.length) : "";
    if ([SKOS+"broader",SKOS+"broaderTransitive"].includes(predicate) || foundations.has(name))
      return incoming ? "applications" : "foundations";
    if ([SKOS+"narrower",SKOS+"narrowerTransitive"].includes(predicate) || applications.has(name))
      return incoming ? "foundations" : "applications";
    return edge.kind === "scientific" ? "other" : "context";
  }
  function relativeLabel(edge, focus) {
    if (edge.subject === focus) return predicateLabel(edge.predicate);
    if ([SKOS+"broader",SKOS+"broaderTransitive"].includes(edge.predicate)) return "narrower concept";
    if ([SKOS+"narrower",SKOS+"narrowerTransitive"].includes(edge.predicate)) return "broader concept";
    if ([SKOS+"related",SKOS+"exactMatch",SKOS+"closeMatch"].includes(edge.predicate)) return predicateLabel(edge.predicate);
    return inverseReadings.get(edge.predicate.startsWith(vocab) ? edge.predicate.slice(vocab.length) : "")
      || "incoming · " + predicateLabel(edge.predicate);
  }
  const layerLabel = edge => edge.kind === "association" || edge.kind === "mapping" ? "Contextual" :
    edge.graph === "inferred" ? "Derived" : edge.graph === "asserted" ? "Asserted" : edge.graph;
  const graphUrl = (iri, params = {}) => "/graph/by-iri/data?" +
    new URLSearchParams({iri, depth:1, graph:"all", kind:"all", ...params});
  const conceptUrl = iri => "/concepts/by-iri?" + new URLSearchParams({iri});
  const MAX_REQUESTS = 12, MAX_RAW_EDGES = 2400, MAX_RAW_NODES = 2401;
  const MAX_VISIBLE = 15, MAX_DRAWN = 24, MAX_RUN_MS = 8500;
  const adjacent = (e, n) => e.subject === n ? e.object : e.object === n ? e.subject : null;
  const recordKey = e => JSON.stringify([e.subject,e.predicate,e.object,e.graph,e.graphIri]);
  const pairKey = e => JSON.stringify([e.subject,e.object].sort());
  // Only documented SKOS inverses/symmetry are normalised. Never infer an inverse
  // for a producer-specific scientific predicate. Keep original statements.
  function semanticKey(e) {
    if (e.predicate === SKOS + "narrower") return JSON.stringify([e.object,SKOS+"broader",e.subject]);
    if ([SKOS+"related",SKOS+"exactMatch",SKOS+"closeMatch"].includes(e.predicate))
      return JSON.stringify([... [e.subject,e.object].sort(),e.predicate]);
    return JSON.stringify([e.subject,e.predicate,e.object]);
  }
  const layerRank = e => e.graph === "asserted" ? 3 : e.graph === "inferred" ? 2 : 1;
  function specificity(e) {
    return ({scientific:12,taxonomy:6,other:4,association:2,mapping:1}[e.kind] || 0) +
      (e.graph === "asserted" ? 2 : 0);
  }
  function deduplicate(records) {
    const groups = new Map();
    for (const e of records) {
      if (e.subject === e.object) continue;
      const key = semanticKey(e);
      if (!groups.has(key)) groups.set(key, new Map());
      groups.get(key).set(recordKey(e), e);
    }
    return [...groups.values()].map(group => {
      const records = [...group.values()].sort((a,b) => layerRank(b)-layerRank(a) ||
        Number(b.predicate === SKOS+"broader")-Number(a.predicate === SKOS+"broader") ||
        recordKey(a).localeCompare(recordKey(b)));
      return {...records[0], records};
    });
  }
  function budgets(width, direct, relationshipCount) {
    const columns = width < 450 ? 2 : width < 670 ? 3 : 4;
    const density = direct ? relationshipCount / direct : 0;
    const dense = density > 2.4 || direct > 30;
    const initial = Math.min(9, columns * 2 + 1,
      direct <= 2 ? columns + 3 : dense ? columns + 3 : columns * 2 + 1);
    return {initial, max:Math.min(MAX_VISIBLE,columns*3+3), columns};
  }
  class Neighborhood {
    constructor(root, fetcher) {
      this.root = root; this.fetcher = fetcher;
      this.details = new Map(); this.raw = new Map(); this.loaded = new Map();
      this.requests = 0; this.apiTruncated = false; this.limitReached = false;
      this.failed = false; this.rootTruncated = false; this.rootOrder = [];
    }
    edges() {
      return deduplicate([...this.raw.values()].filter(e =>
        this.details.has(e.subject) && this.details.has(e.object)));
    }
    direct(n, mode = "all") {
      const neighbours = new Map();
      for (const e of this.edges()) {
        if (mode !== "all" && perspective(e,n) !== mode) continue;
        const other = adjacent(e,n);
        if (!other) continue;
        const best = neighbours.get(other);
        if (!best || specificity(e) > specificity(best)) neighbours.set(other,e);
      }
      return neighbours;
    }
    ranked(n, mode = "all") {
      return [...this.direct(n, mode)].sort(([a,x],[b,y]) => specificity(y)-specificity(x) ||
        // Prefer specific scientific and narrower neighbourhoods over climbing to hubs.
        Number(x.subject === n && x.predicate === SKOS+"broader") -
        Number(y.subject === n && y.predicate === SKOS+"broader") ||
        (this.details.get(a)?.label || a).localeCompare(this.details.get(b)?.label || b) ||
        a.localeCompare(b));
    }
    async load(n, deadline, kind = "all") {
      const key = n + "\n" + kind;
      if (this.loaded.has(key)) return this.loaded.get(key);
      if (this.requests >= MAX_REQUESTS || this.raw.size >= MAX_RAW_EDGES || Date.now() >= deadline) {
        this.limitReached = true; return null;
      }
      this.requests++;
      try {
        const data = await this.fetcher(n,kind,Math.max(1,Math.min(4500,deadline-Date.now())));
        if (!data || data.root !== n || !Array.isArray(data.nodeDetails) || !Array.isArray(data.edges))
          throw Error("Invalid graph response");
        for (const d of data.nodeDetails) {
          if (typeof d.iri !== "string" || typeof d.label !== "string") continue;
          if (!this.details.has(d.iri) && this.details.size >= MAX_RAW_NODES) {this.limitReached=true;continue;}
          this.details.set(d.iri,d);
        }
        // The API's nodeDetails is the canonical membership test, not an IRI heuristic.
        for (const e of data.edges) {
          if (![e.subject,e.object,e.predicate].every(x=>typeof x==="string")) continue;
          if (this.raw.size >= MAX_RAW_EDGES && !this.raw.has(recordKey(e))) {this.limitReached=true;continue;}
          this.raw.set(recordKey(e), e);
        }
        this.apiTruncated ||= Boolean(data.truncated);
        if (n === this.root && kind === "all") this.rootTruncated = Boolean(data.truncated);
        this.loaded.set(key,data);
        return data;
      } catch {
        this.failed = true;
        this.loaded.set(key,null);
        return null;
      }
    }
    orderedDirect(mode = "all") {
      if (mode !== "all") return this.ranked(this.root, mode);
      const current = new Map(this.ranked(this.root));
      const known = new Set(this.rootOrder);
      for (const id of current.keys()) if (!known.has(id)) this.rootOrder.push(id);
      return this.rootOrder.filter(id=>current.has(id)).map(id=>[id,current.get(id)]);
    }
    async prepare(deadline) {
      const root = await this.load(this.root,deadline);
      // A dense result can be consumed by lexicographically early generic edges.
      // A separate bounded scientific query rescues priority relations if needed.
      if (root?.truncated) {
        for (const kind of ["scientific","taxonomy","association","other","mapping"]) {
          if (Date.now() >= deadline || this.requests >= MAX_REQUESTS) {this.limitReached=true;break;}
          await this.load(this.root,deadline,kind);
        }
      }
      const ranked = this.ranked(this.root);
      const firstFoundations = ranked.find(([,e]) => perspective(e,this.root) === "foundations");
      const firstApplications = ranked.find(([,e]) => perspective(e,this.root) === "applications");
      this.rootOrder = [...new Set([firstFoundations,firstApplications,...ranked].filter(Boolean).map(([id])=>id))];
      return root;
    }
    async select({budget,offset=0,expanded=false,mode="all",deadline=Date.now()+MAX_RUN_MS}) {
      budget = Math.max(2,Math.min(MAX_VISIBLE,budget));
      const direct = this.orderedDirect(mode);
      const directIds = new Set(direct.map(([iri])=>iri));
      const picked = new Map([[this.root,{iri:this.root,layer:0,parent:null,pathCost:0}]]);
      const directPage = direct.slice(offset,offset+budget-1);
      for (const [iri,e] of directPage) picked.set(iri,{iri,layer:1,parent:this.root,
        pathCost:e.kind==="scientific"?.25:e.kind==="taxonomy"?.8:1.5});
      let frontier = directPage.map(([iri])=>iri);
      let layer = 1, deferred = false;
      // The display budget, not a hop count, governs breadth-first expansion.
      // Complete each visible frontier before admitting the next layer.
      while (mode === "all" && frontier.length && picked.size < budget) {
        const branches = [];
        for (const parent of frontier) {
          const loaded = await this.load(parent,deadline);
          if (!loaded) {deferred=true;continue;}
          const nowDirect = this.direct(this.root);
          const candidates = this.ranked(parent).filter(([id])=>!picked.has(id) && !directIds.has(id) && !nowDirect.has(id));
          const degree = this.direct(parent).size;
          // Measured degree is a hub penalty; an incomplete adjacency is treated
          // as at least as generic as a high-degree hub. No hub monopolises a layer.
          const hub = Math.max(degree,loaded.truncated ? 80 : 1);
          const parentCost = picked.get(parent).pathCost;
          const score = e => specificity(e) - 2*Math.log2(hub+1) - parentCost;
          const cost = e => parentCost + (e.kind==="scientific"?.25:e.kind==="taxonomy"?.8:1.5) +
            Math.max(0,Math.log2(hub+1)-3)*.65;
          const allowance = Math.max(1,Math.min(6,Math.ceil((budget-1)/(Math.sqrt(hub)+1))));
          branches.push({parent, candidates:candidates.map(([iri,e])=>({iri,score:score(e),pathCost:cost(e)}))
            .filter(c=>c.score>=(expanded?-4:0) || picked.size<3)
            .sort((a,b)=>b.score-a.score || a.iri.localeCompare(b.iri)).slice(0,allowance)});
          if (candidates.length > allowance) deferred = true;
        }
        const next = [];
        // Interleave branches, favouring specificity and low-degree parents.
        while (picked.size < budget && branches.some(b=>b.candidates.length)) {
          const round = branches.filter(b=>b.candidates.length).sort((a,b)=>
            b.candidates[0].score-a.candidates[0].score || a.parent.localeCompare(b.parent));
          for (const branch of round) {
            if (picked.size >= budget) break;
            const candidate = branch.candidates.shift();
            if (picked.has(candidate.iri)) continue;
            picked.set(candidate.iri,{iri:candidate.iri,layer:layer+1,parent:branch.parent,pathCost:candidate.pathCost});
            next.push(candidate.iri);
          }
        }
        if (branches.some(b=>b.candidates.length)) deferred=true;
        frontier=next; layer++;
      }
      // In dense views, a small cross-edge sample enriches the induced graph
      // without expanding past the display budget or traversing every hub.
      for (const node of [...picked.values()].filter(n=>n.layer===1 && !this.loaded.has(n.iri+"\nall")).slice(0,2)) {
        await this.load(node.iri,deadline);
      }
      const allEdges = this.edges().filter(e=>picked.has(e.subject) && picked.has(e.object));
      const primary = new Map();
      for (const edge of allEdges.sort((a,b)=>specificity(b)-specificity(a)||recordKey(a).localeCompare(recordKey(b)))) {
        const key=pairKey(edge);
        if (!primary.has(key)) primary.set(key,edge);
      }
      const treePairs = new Set([...picked.values()].filter(n=>n.parent).map(n=>JSON.stringify([n.parent,n.iri].sort())));
      const drawn = [...primary].sort(([a,x],[b,y])=>Number(treePairs.has(b))-Number(treePairs.has(a)) ||
        specificity(y)-specificity(x)).slice(0,MAX_DRAWN).map(([,e])=>e);
      // All known relations between visible nodes remain available in the inspector.
      const currentDirect = this.orderedDirect(mode);
      const canGrow = picked.size >= budget || deferred || frontier.length > 0;
      return {nodes:[...picked.values()],edges:allEdges,drawn,
        directCount:currentDirect.length,directShown:directPage.length,offset,
        moreDirect:offset+directPage.length<currentDirect.length,
        deferred:canGrow, omittedLines:allEdges.length-drawn.length,
        truncated:this.apiTruncated, limited:this.limitReached, failed:this.failed};
    }
  }
  const api = {predicateLabel,relativeLabel,perspective,layerLabel,graphUrl,conceptUrl,adjacent,deduplicate,specificity,budgets,Neighborhood,
    MAX_REQUESTS,MAX_RAW_EDGES,MAX_VISIBLE,MAX_DRAWN,MAX_RUN_MS};
  if (typeof module !== "undefined" && module.exports) module.exports=api;
  else scope.CurriculaNeighborhood=api;
})(typeof globalThis !== "undefined" ? globalThis : this);
