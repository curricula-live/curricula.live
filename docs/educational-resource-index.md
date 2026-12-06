# R001 concept-page learning resources

Depends on the API feature branch feat/educational-resource-index. Concept overview uses the bounded concept-IRI resource query and renders a compact learning resources section only for nonempty results. Provider and kind filters and pagination use HTMX with ordinary GET fallback. Article, programming problem and theoretical exercise kinds are visually distinguished. Resource URLs come from the API allowlist; Thymeleaf escapes titles. No changes to ontology, graph, scientific evidence, concept routes or planner storage.

Private preview requires both API and web flags curricula.resources.private-preview=true and server.address=127.0.0.1 on separate local processes without any reverse proxy or tunnel. Public web ignores preview responses. Production defaults to no index. Do not enable private preview on a production server.

No corpus data or screenshots are committed; see the private R001 directory on Tower for the evidence and handoff.
