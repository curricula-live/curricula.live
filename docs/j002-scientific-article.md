# Structured scientific articles

The historical Computing Ontology v1.0.0 import at `0397edf4fcab8fd3340ab8f9799b7602ff2be256` contains 892 formal definitions, 1,433 guarded class definitions, 85 algorithm records and 1,020 semantic models. The definition records specify typed parameters and axiom roles. Guarded classes distinguish necessary conditions from equivalences. Algorithms identify variants, parameters, preconditions, postconditions and executable specification steps. Semantic models preserve scope and interpretation limits. The legacy Django documentation code shows how to present checked premises and a rule application alongside a conditional proposition. [Historical source and formats](https://github.com/curricula-live/ontology/tree/0397edf4fcab8fd3340ab8f9799b7602ff2be256)

## Private documentation projection

The web documentation consumer accepts two optional fields on the existing slug and IRI response. The private API should project them from the active rights-cleared publication in the same read as the concept documentation. The response-level `manifestSha256` is the authoritative active digest. An optional `scientificArticle` object has `profile` value `curricula-scientific-article/v1`, the exact `conceptIri`, matching `manifestSha256`, and `entries`. Missing or mismatched fields omit the section. Producer records require a crosswalk from legacy identity to canonical concept and assertion IRIs before projection.

Each entry carries an HTTPS record `id`, `kind`, `title`, optional `language`, `reviewState` equal to `published-reviewed`, HTTPS `sourceIri`, a `scopeNote` and an appropriate `claimScope`:

| Kind | Scope | Additional fields |
| --- | --- | --- |
| definition | necessary, equivalent, or descriptive | `text`, `expression`, or both. Preserve the role chosen by the publishable review. |
| observation | scoped | `text`, `expression`, or both. Record the model and restriction in the scope note. |
| specification | algorithm-variant | At least one `conditions` record. Its `role` is precondition, postcondition or invariant, with text or expression. Parameter and step records need a future schema before executable presentation. |
| proposition | conditional | `derivation.status` must be checked. Provide `ruleIri`, `ruleLabel` and ordered `premises`, each with `assertionIri` and text or expression. Resolve the premises and run the rule checker at publication time. |

The notation subset uses `op`, optional `value`, and optional `args`. Example synthetic expression: `{"op":"le","args":[{"op":"symbol","value":"x"},{"op":"number","value":"3"}]}`. Operators support comparisons, arithmetic, set membership and composition, and basic propositional logic. At most 40 entries, 12 conditions or premises per entry and 64 nodes per expression are rendered. Token validation and escaped server-rendered Unicode keep the expression readable with JavaScript disabled. Published prose retains the documented explicit TeX delimiters. Unsupported expressions require a reviewed text projection or a future profile version.

Historical statuses such as partial, operational, and curated without independent verification are meaningful but insufficient for this public projection. Production must continue to consume the qualified RC6 publication and existing formal evidence. The article consumer never reads a historical archive or runs embedded algorithms.
