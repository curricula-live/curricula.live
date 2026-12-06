# J004 — Pass 6 integration and D001 deployment handoff

The existing final scientific article branches are the integration base.
Use the paired full Git revisions recorded in the J004 qualification
receipt. Do not select or activate an ontology from this runbook.

## Publication and review boundaries

- Ontology commit: `8be281e8e6c544128176d6fa344fce9f1755c053`
- Canonical manifest: `e5b133d4f6ab984725599aac21a866b4017ba62e4d3195acdd23b73351b9c401`
- 4,252 canonical concepts, 139 candidate records across 116 concepts.
- S001: 70 proposed acceptances; 64 corrections; five existing holds.
  **Proposal only; no owner authorization.** Do not promote the
  independent review roster or test projections as authorization.

The API's J004 consumer contract in `docs/rdf-consumer.md` governs the
final authorization file. Set `CURRICULA_RDF_EDUCATION_PRODUCERS=formal-sciences`
for qualified curricular placements. Until the owner approves exact
entries, omit the authorization environment variables and overlay.
Scientific article context and ordinary canonical documentation remain
available; unapproved structured sections remain absent.

After explicit owner authorization of the exact selected entries, D001
may add `deploy/compose.article-authorization.yaml` **after**
`deploy/compose.persisted.yaml` (or mount the same read-only file and pass
the two environment values in the existing managed service). Use
`ARTICLE_AUTHORIZATION_HOST_FILE` for the absolute operator-approved
host path and `ARTICLE_AUTHORIZATION_SHA256` for its independently
verified digest. Do not set these from the RDF or S001 proposal.
Restart only the coordinated API service. Check the active manifest and
article counts; a stale authorization digest or a rollback must withhold
structured content for that release.

## Reproducible build

Run `deploy/package.sh` from the web checkout with API_REVISION and
WEB_REVISION pinned to the paired full Git commits. The script archives
those trees and runs Maven verify. Keep the existing managed RDF store,
formal shards and rollback receipts. The application build is independent
of canonical activation. Do not run `knowledge-activate` from J004.

To validate on an isolated local store, install the pinned Pass 6
canonical publication and (when available) its reviewed formal supplement.
Verify /api/v1/knowledge/publication, both documentation routes, source
links, curriculum placement, graph, sparse concepts and the planner
workflow. Test the default-deny path without any authorization. Test-only
projection approvals must remain inside test processes; do not generate
a deployable approval file.

The resource index remains release-bound. Existing PbInfo private
preview data cannot be silently promoted or relabelled to the Pass 6
manifest; absence of a qualified compatible resource index is expected.
