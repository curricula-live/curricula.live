# J001 legacy parity and qualification

## Revisions compared

| Role | Revision |
| --- | --- |
| Java web checkout on arrival | `d1e61bc` on local `work` |
| Java API checkout on arrival | `fa460d4` on local `work` |
| Java web integration baseline | `b192195` from `feat/rdf-client-integration` |
| Java API integration baseline | `e12f7cf` from `feat/rdf-release-consumer` |
| Legacy Next and Django | `web@1d9b3ab`, `api@1785192` |
| Legacy graph and concept engine | `graph@6da9d10`, `concept-engine@8c756da` |
| J001 implementation pins | Java web `5dd7502`, Java API `2dda73f` |

The repository staging runbook describes Cloudflare and Caddy ingress to the Java web service, a private Compose network for the Java API, and a persistent Jena TDB2 volume on Oracle ARM64. The Cloud workspace received HTTP 403 while opening an HTTPS proxy tunnel to the production hostname, leaving the deployed revision and live page content unverified. The three before-and-after comparisons use the locally built integration baseline and the candidate with the same verified RC5 API. The baseline uses the candidate's HTTP/1.1 transport adjustment in isolation to render actual data. Java's default HTTP/2 upgrade timed out against the private local HTTP endpoint while HTTP/1.1 returned the concept.

The legacy Next and Django services ran locally on an isolated synthetic SQLite graph. The fixture supplied two subtype premises and a separate uses edge. Chromium displayed the legacy home, search, concept and connections routes. The legacy overview displayed the graph, observations, one conditional subtype conclusion and its explicit premise trace. All 30 focused legacy Django characterisation and proposition tests passed. The fixture was never imported into the Java API.

## Feature parity

| Area | Legacy implementation | Java candidate |
| --- | --- | --- |
| Homepage | Search-led home, shared brand and links to concepts and Atlas. | Integrated existing Java recovery of the legacy home and wordmark. |
| Search | Categorised concept and connection search with Next server requests. | Existing Java search and HTMX result fragment retained. Connection labels use the article's RDF readings. Legacy UUID filters and producer-scoped identifiers remain different contracts. |
| Concept pages | Next documentation components, tabs, narrative, profile and evidence. | Shared article template for slug and canonical-IRI routes. Definition led where the producer supplies one, with optional aliases and subject classification. One navigation and footer per page. |
| Scientific characterisation | `concept_characterization.py` groups curated outgoing and incoming readings. `concept_documentation.py` emits observations and class conditions. | Direct recorded statements recover sentence readings and exact direction. Scientific statements and classification have separate sections. Unknown predicates use readable local names. |
| Relationship exploration | Source–predicate–target rows, classified relations, incoming and outgoing neighbourhood. | Linked concept statements, explicit assertion layer, technical mappings and a bounded graph explorer. |
| Graph | React SVG viewport with rooted selection, depth, pan, zoom and fit. Atlas has an archive projection. | Reuses the existing Java graph client and API. Supports depth, graph, domain and predicate filters, node expansion, selection, zoom, pan, reset, fit, exact concept navigation and an incoming/outgoing statement list. The static article remains available with scripts disabled. |
| Mathematical and logical rendering | Unicode relation logic and explicit conditional implication traces in Next. | Explicit TeX in producer prose renders through pinned MathJax. Formal declaration signatures keep original library syntax. The derived panel spells out the applied SKOS rule and ordered premises. |
| Derived propositions | `concept_documentation_proofs.py` checks witnessed subtype steps. `formal_propositional_proofs.py` checks structured, scoped proof inputs with a legacy predicate policy. | Two asserted SKOS broader premises yield a SKOS broader-transitive conclusion. Legacy class conditions and the general proposition checker require typed, reviewed premise and rule payloads with exact crosswalks. RC5 and the RC6 canonical package inspected here supply no equivalent Java payload. |
| Evidence and citations | Concept evidence and scholarly source views use recorded release context. | Preserves paginated scholarly citations and exact declaration revisions with review states. Sparse articles omit the formal panel. RDF witnesses live under Sources and concept identity. |
| Education | Legacy tabs, prerequisite traversal, curriculum-facing context. | Article renders published, explicitly admitted prerequisites, mappings and teaching notes. Missing categories remain absent. Future optional payloads are documented in the consumer contract. |
| Navigation and responsive behaviour | Shared navigation, distinct screens and graph viewport. | Fixes fragment selectors whose names collided with HTML element names, causing both standard and legacy headers or footers to render. Uses direct links, a breadcrumb, active view state, bounded content width and responsive graph controls. |

Source inspection covered legacy `app/concepts/[slug]/page.tsx`, `ConceptDocumentation.tsx`, `GraphViewport.tsx`, `recorded-logic.ts`, graph API routing, Django `concept_documentation.py`, `concept_characterization.py`, `formal_propositional_proofs.py`, and the separately versioned semantic preview in concept-engine. The documentation and graph fallback code stays in the legacy repositories.

## Screenshots and reproducibility

See [browser evidence](evidence/j001/) for paired Number, Number connections and Binary heap screenshots at desktop, tablet and mobile widths. It also contains the graph, a formal declaration, the legacy synthetic comparison, viewport checks and accessibility results. The legacy screenshot uses a deliberately synthetic concept label. Candidate screenshots use RC5 canonical and reviewed projection artifacts.

Run the paired test with Python Playwright, Chromium, and two local hosts pointed at the same pinned API.

```sh
python scripts/verify-concept-browser.py \
  --before http://127.0.0.1:3003 --after http://127.0.0.1:3000 \
  --output docs/evidence/j001
```

The formal portion tests actual reviewed alignments and declaration navigation. The TeX portion supplies synthetic text to the renderer only. Chromium relays the pinned MathJax distribution through the configured workspace egress in that test. The accessibility JSON records axe-core 4.10.3 WCAG 2 A/AA and WCAG 2.1 A/AA checks at desktop and mobile widths on the article, connections and graph.

## Release boundaries

- Number and Binary heap have no SKOS definition in the canonical fixture used for the paired comparison. Their articles show recorded concepts and typed relations. The producer owns publication of definitions and educational data.
- Mathematical proof parity remains dependent on a checked scientific proposition contract. The current trace establishes a taxonomic consequence. Formal coverage remains scoped to compatible, reviewed formal-library supplements.
- Local tests exercise repository builds and published artifact compatibility. Live production content and native Oracle runtime behaviour require qualification in the integrated release environment.
- Demonstration components and curriculum resource types beyond the existing educational feed remain outside this candidate. The consumer contract records the input semantics for later releases.

## Build and artifact record

The repository's `deploy/package.sh` built the two pinned Git archives with Java 25.0.5.1 and Maven 3.10.1. The existing Compose build produced Linux ARM64 images and the image inspector confirmed both architecture metadata and revision labels.

| Service | Pinned JAR SHA-256 | Local ARM64 image ID |
| --- | --- | --- |
| API | `445822c4f3a8797e934ff5f42fc9692c5989dd4027a46339466324a36de48e8c` | `sha256:a37858e21c49189a29f487b3266ce611d9bdc979d9961dfaff5d36677dd43025` |
| Web | `8c0ec88d9b1606741de469a5bfe9ce60b7b1790aa9ff3a3ac9c28e274e1a3faf` | `sha256:cdbb4ec191d00dff84714e83679afcebeb1308175d3fc8b91ff51537fabb6799` |

The x86-64 workspace returned an executable format error on a direct ARM64 runtime probe. Native Oracle execution remains a release-environment check.

The Java web suite passed 26 tests with the checked computing archive. The legacy Django suite passed 30 focused tests. Chromium verified nine representative concepts, an exact reviewed formal declaration, the in-place HTMX evidence swap, TeX, provenance, derivation and graph controls. The audited routes returned zero axe violations under the specified tags. JavaScript-disabled Chromium could read the connections and expand the HTML derivation details.

The same web build was also checked against the checksum-verified RC6 rights-excluded canonical branch `f631e446882003555650bbe5315d76625071b001`. The [RC6 smoke record](evidence/j001/rc6-smoke.json) captures slug and IRI documentation equivalence and a depth-five Binary heap graph bounded at 200 edges. RC6 was exercised without a compatible reviewed supplement. The RC5 paired comparison used the matching reviewed projection.

The Java API verification ran 37 cases with zero failures and one skipped PostgreSQL-backed planning test. The run included the versioned RDF releases, RC5 canonical and reviewed formal projection, and a checksum-verified native TCSlib shard. The synthetic multi-producer test also verified additive aliases, definitions and subject labels across publication changes.

The separate amd64 Compose smoke attempt ran out of Docker storage while copying the pinned JARs into the base image. The Java processes and browser checks completed against the real API locally. The ARM64 image builds completed before the amd64 attempt.
