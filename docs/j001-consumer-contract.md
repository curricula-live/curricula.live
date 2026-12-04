# Scientific article consumer contract

The web application uses the private Java API and canonical concept IRIs as its reference keys. A slug identifies a concept within its producer. Existing Formal Sciences slug routes remain valid. Federated links use `/concepts/by-iri?iri=...`; textbooks, notebooks, and curriculum producers can use the same IRI without sharing the web application's database. Stable references may also carry an assertion IRI, declaration revision IRI, and publication digest when exact provenance matters.

## Data rendered today

| Source | Data and semantics |
| --- | --- |
| Concept detail by slug or IRI | Preferred label, canonical IRI, producer-local slug. |
| Documentation by slug or IRI | Language-tagged `skos:definition` and `skos:altLabel`, labeled `skos:inScheme` membership. The API returns at most 20 per field. Unlabeled schemes stay out of breadcrumbs. |
| Relationships and bounded neighborhoods | Exact subject, predicate, object, adjacent label, source graph and graph IRI. The article preserves RDF direction and names the graph layer. SKOS mappings and taxonomic statements keep their original scope. The concept list shows up to 100 results. The graph accepts depths 1–5 and returns at most 200 edges per request. |
| Derived taxonomy | A two-step chain of asserted `skos:broader` triples supports a `skos:broaderTransitive` conclusion by the SKOS subproperty and transitivity axioms. The UI lists both premises and their named graphs. It presents up to 12 destinations from a bounded search. Scientific predicates, alignments, inferred links and reversed triples are excluded from rule inputs. |
| Scholarly evidence and provenance | Existing paginated citation routes retain publication identity. Technical inspection exposes the original assertion, predicate, object, source and witness. The concept provenance route currently lists outgoing witnesses. |
| Formal evidence | Exact reviewed concept-to-revision alignments from a digest-compatible projection. Signatures, dependencies and native lookup remain scoped to the endpoint's published availability and review state. Evidence systems are rendered from the payload rather than an allowlist of brands. |
| Education | Explicitly admitted producers may supply asserted prerequisites, curriculum mappings and teaching notes. An empty category is omitted. Prerequisites point from prerequisite to dependent concept. An optional item label may accompany its value. |

The slug documentation response is extended with optional arrays. The IRI-addressed endpoint uses the same representation. Consumers accept a missing or null array as empty, and old consumers can continue reading `iri` and `definitions`. The following example illustrates the shape with synthetic values.

```json
{
  "iri": "https://example.org/science/concept/example",
  "definitions": [{ "text": "Producer-supplied definition.", "language": "en" }],
  "aliases": [{ "text": "Alternative term", "language": "en" }],
  "subjects": [{ "iri": "https://example.org/science/scheme/subject", "label": "Formal sciences" }]
}
```

Published prose is treated as text. `\(...\)` and `\[...\]` explicitly delimit TeX. Retain the source text and language tag, and mark presentation format without embedding executable HTML. Formal library syntax stays in code blocks.

## Optional fields for future publications

| Family | Minimum data and semantics |
| --- | --- |
| Reviewed scientific statement | Stable ID, predicate or statement type, text and optional expression format, subject IRI, source or assertion reference, publication digest, language and review state. Keep theorem, proposition, example and definition roles explicit. |
| Derivation | Conclusion with exact statement identity or typed expression, ordered premises with resolvable assertion IDs, named rule and version, check status, and derivation scope. Allow a conclusion to cite previously checked derived steps by ID. Path reachability and opaque digests cannot establish proof validity. |
| Educational context | Stable record ID, concept IRI, relationship kind, title, source-specific terminology, language, framework and qualification identity, objective code, source locator, review state and publication digest where available. Progression and prerequisite direction must be explicit. A resource may carry an HTTPS URL, license and recorded locator. Textbook references, worked examples and exercises should have distinct roles. |
| Authored material | Scoped concept reference, author and source, license, language, kind, review state and revision. Keep independently authored explanations separate from producer assertions. |

An example of a future educational input is below. It describes a proposed representation and does not change the existing education endpoint.

```json
{
  "id": "https://example.org/framework/records/12",
  "conceptIri": "https://example.org/science/concept/example",
  "kind": "curriculumObjective",
  "label": "Framework objective 12",
  "language": "en",
  "frameworkIri": "https://example.org/framework",
  "objectiveCode": "12",
  "sourceUrl": "https://example.org/framework/objectives/12",
  "reviewState": "reviewed"
}
```

New optional fields must degrade to omission in existing views. Preserve exact identifiers, graph and publication attribution, language, and typed availability. Add independent paging for potentially large families. Do not silently substitute releases or synthesize evidence when a lookup fails. Bind any future interactive component to an explicitly supported demonstration kind and published concept reference, with validated parameters and an accessible text equivalent.
