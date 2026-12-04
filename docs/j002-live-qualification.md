# J002 live qualification

Verified on 4 December 2026 on the existing Oracle AArch64 VM.

| Component | Deployed identity |
| --- | --- |
| Java web | `f150f751ff22ceba0585b1d4cdc25ec114954603`, ARM64 image `sha256:56bc34abc1732719f652e4c0254fcaa4684eb878148d35b286a2360fa75515b0` |
| Private Java API | `2dda73fc5767f3ec6f01e35864f50293e80eece6`, ARM64 image `sha256:4ebd636d514b9b5885f735d2be7947c18a5f1fe7327a4f9f4e51ee82eb3ac5c7` |
| Canonical publication | Formal Sciences 1.1.0 RC6, `f631e446882003555650bbe5315d76625071b001`, 3,203 concepts |
| Canonical manifest SHA-256 | `d477f0c4f2401d8ddfba21f12f29e204f172cc2a42b72b72a25b8b817b9af13d` |
| Managed receipt SHA-256 | `7eaf63fbb0880dc2dfaa426abf04a37927f0c2dc9bfd45519218213cde017de0` |
| Reviewed projection SHA-256 | `235b48ddc30ca048589784ac508a237328aa0343f01037a221d092f5f4bc94ce` |

The web and API commits are on `feat/rdf-client-integration` and `feat/rdf-release-consumer`. The app uses the existing `curricula-integration-rc5-candidate` Compose project and durable RDF volume, the loopback web origin on port 18284, Nginx, and the existing Cloudflare Tunnel. The API has no published host port. No historical archive, workstation source material or credential was added to the application, the production volume or the public site.

## Verification

- Built the pinned source with the existing Maven packaging and Compose build on Oracle. The final web suite ran 27 tests with no failures and no skips in the fixture-enabled workspace run. The API's fixture-enabled verification passed 36 tests with one PostgreSQL-backed planning test skipped.
- Compared public and Oracle origin CSS byte for byte. Both returned SHA-256 `79b6dd4ea783971a2883304006732f1e2dd51c918f8836c6f662db1f774ca2a0`. Confirmed matching running OCI revision labels.
- Restarted both production containers and compared the canonical and formal status JSON before and afterward. The active RC6 manifest and reviewed-evidence-only receipt were preserved.
- Ran real Chrome from Paradis at 1,440 and 390 CSS pixels. Number, Binary heap and A-star search had one header, one footer and no horizontal overflow. A-star displayed a published definition. Number and Binary heap rendered the available content without a definition placeholder.
- Tested the public graph direction filter and confirmed that depth five returns 200 edges with truncation reported. Followed Kruskal's reviewed HTMX evidence to an exact formal declaration. Probed the public TeX renderer with synthetic text inserted into the test browser only. The review-gated structured notation also passed the synthetic application rendering test.
- The initial J001 deployment returned healthy containers but hit an order-sensitive comparison of JSON object keys. Its rollback brought the previous application images back up. Comparing normalized JSON established identical content, and the subsequent J001 and J002 deployments passed their restart and public checks.

Representative routes: [Number connections](https://curricula.live/concepts/ontomath-pro-e2114?view=connections), [Binary heap](https://curricula.live/concepts/binary-heap), [Binary heap graph](https://curricula.live/concepts/binary-heap/graph), [A-star search](https://curricula.live/concepts/a-star-search), [Kruskal's algorithm](https://curricula.live/concepts/kruskal-s-algorithm).

## Recovery

Oracle retains the stopped-volume RC6 backup at `~/curricula-j002/j001-live/rdf.tar`, SHA-256 `ee6f57daa8f7caabd030805844ced531a7ab820c7055a27d276f6c59b073ba2d`. An isolated ARM64 API container restored it into a disposable volume without a network or published ports and returned the expected canonical manifest, concept count and reviewed receipt. The original backup remains intact.

The immediate application rollback keeps the current RDF volume and API pin, and selects web image `573d13816db80606a70d7e9466a599f69922cd07` in the same project with the persisted-store override. The earlier web and API images also remain available. On Oracle, the deployment checkout is `~/curricula-j002/curricula.live`. Verification logs and image identities are under `~/curricula-j002/j002-live`, with restore evidence in `~/curricula-j002/backup-restore.log`.

## Historical references and publication boundary

The Tower archive and graph checkout were available. The archive index corroborated the historical repository's definitions, algorithms, schema and semantic models. The Paradis research preview demonstrated a definition-led article with a dedicated Formal Structure section and bounded graph. The Architecture Contract separates immutable releases, scoped assertions and educational projections. The Formal Foundation excerpt distinguishes controlled relations, atomic statements and structured instructional objects. Only the presentation and contract patterns informed J002. The optional scientific article projection needs a reviewed, rights-cleared producer mapping before any new entries appear. See [the projection contract](j002-scientific-article.md).
