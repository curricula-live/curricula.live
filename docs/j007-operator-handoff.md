# J007 production acceptance and recovery

D001/OPS001 owns the serialized Oracle activation. The main public site still served P003 when checked from Tower. Four public planner assets matched commit `00fa61697107433667c44fe2aba9e2bc3ecbafb8` byte for byte. Public Binary search contained a structured algorithm section and showed no exercise section. This identifies the public web baseline and observed resource visibility. The active private API image, mounted file digests, and current rollback receipt require inspection on Oracle.

The existing `oracle-vm` alias did not resolve from Paradis Kali WSL or Tower with strict host-key checking. The production API is private. The public API hostname returned HTTP 404 for the Java publication route. No production service, DNS record, authorization file or volume was changed during J007 qualification.

## Immutable artifacts

| Artifact | Verified identity |
| --- | --- |
| Formal Sciences Pass 6 commit | `8be281e8e6c544128176d6fa344fce9f1755c053` |
| Formal Sciences canonical manifest SHA-256 | `e5b133d4f6ab984725599aac21a866b4017ba62e4d3195acdd23b73351b9c401` |
| Exercise Bank 0.2.0 owner-approved proposal SHA-256 | `6f3586c4877da6bb3baa5abd4934cb46bd1fc2308a7c360899062009459367f7` |
| Exercise Bank owner authorization SHA-256 | `7f47e6ff1a7fa33314bf84f35b733472cb7bebfc719c8417f9a35f80a27ba8cd` |
| Exercise Bank publication manifest SHA-256 | `01a46893add116dcfde7ca4b31b14dd4de8341cbdc1d01eba197263a2349542f` |
| Exercise Bank deployable index SHA-256 | `8a22dfc43ee2074b7ce96966e72758cef107df09a2dd332509cf49834d5bb91c` |
| Exercise Bank rights ledger SHA-256 | `04e27ee400493ef94f7cfca30121d2ec6a1f07ab2b5358edb670c2122ffbcc96` |

The Bank manifest reports 499 references, 635 mappings, and 106 covered concepts. It preserves 56 prior approvals and adds 443 references. The major providers are PbInfo (154), Codeforces (131), USACO (89), and CSES (69). The release assets and the authorized R008 handoff record the publication provenance. [Exercise Bank 0.2.0 release](https://github.com/curricula-live/exercisebank-formal-sciences/releases/tag/v0.2.0)

## Stage and activate

1. On Oracle, acquire the same production and UI deployment locks used by the guarded P003 rollout (`~/.curricula-production-deploy.lock` and `~/curricula-j002/.ui-rollout.lock`). Inspect the actual Compose project, active release environment, images and digests, read-only authorization mounts, installed receipt, and all persistent mounts. Record the current web and API revisions as the rollback pair. Compare to the existing production receipt before proceeding. [Guarded P003 rollout](../scripts/rollout-p003-web.sh)
2. Verify the Pass 6 publication reports exactly 4,252 concepts. Record the existing article authorization ledger digest and verify the 70 published-reviewed entries with the other 69 withheld. Record the formal installation receipt and confirm two native shards and 1,056 indexed declarations. Keep the existing active RDF selection and article authorization files. Capture and verify the established stopped-volume or consistent backup and retain the prior images and complete Compose/environment inputs. Verify off-host copy and rollback readiness using the existing activation runbook.
3. In sibling `curricula.live` and `api.curricula.live` checkouts, fetch the exact tested full revisions recorded on the J007 PRs. Pin `WEB_REVISION` and `API_REVISION` to those revisions and run `deploy/package.sh`. Build the existing `api` and `web` service images for Oracle ARM64 with the exact existing production project, Compose overlays and a candidate revision environment. Inspect the built images and rendered Compose configuration before any promotion. [Deployment procedure](deployment.md)
4. Verify the candidate with the exact approved index and the current Pass 6 authorization and native receipts. For production, use the same Compose project and existing overlays. Include `deploy/compose.exercisebank.yaml` after the persisted and article-authorization overlays and set `EXERCISEBANK_INDEX_HOST_FILE` to the verified operator path and `EXERCISEBANK_INDEX_SHA256` to the deployable index digest above. Verify the mount is read-only and preview is disabled. Start only the affected `api` and `web` services with Compose `up --no-build --no-deps -d --wait --wait-timeout 120 api web` under the existing guarded promotion procedure. Use the existing proxy and volume configuration. The J007 rollout changes application images and the approved index binding. It requires no RDF activation or schema migration.
5. Confirm the running image identities and call `/api/v1/knowledge/publication`, `/api/v1/knowledge/formal/publication`, both documentation routes, and the scoped resources route from the trusted deployment network. Compare the canonical and native receipts to the preflight and confirm authorization still selects 70 entries. Check the public URLs and run the acceptance script below. Qualify an independent API restart and a web restart through the guarded procedure and repeat the receipt and health checks before recording the new active revisions. Keep the previous pair and verified backup.

Run from an authorized workstation with Python Playwright, Chromium and Poppler:

```sh
python3 scripts/verify-j007-browser.py https://curricula.live j007-production --require-reviewed
```

The acceptance script checks mapped and unmapped pages by canonical identity. Expected Exercise Bank totals are Binary search 28, Prime number 7, One-dimensional array 112, Matrix 3, Iteration 22, Selection 15, Sorting problem 54, and Divisibility 9. Stack (data structure), Sorting algorithm, and Dijkstra's algorithm have no mappings in this exact publication. A missing card for an unmapped concept is expected. Check live access to external PbInfo, Codeforces, CSES and USACO links separately from catalog discovery. Provider HTTP or rate-limit responses do not justify expanding the approved index.

## Rollback and textbook routing

If validation fails, restore the saved revision environment and the previous API and web images and overlays under the same locks. Bring up the previous pair without rebuilding and recheck the public site, active manifest, authorization, formal receipt and API image. Recover a damaged store only through the verified backup procedure with its owning service stopped. Keep the failure evidence with the deployment receipt.

Cloudflare's authoritative nameservers returned NXDOMAIN for `textbook.curricula.live`. Coordinate with the textbook owner to stage the separate loopback service against the private API, then add only the dedicated hostname and tunnel route using the approved Cloudflare configuration. Qualify HTTPS, reading, presentation and import before recording the route as live. Textbook rollback removes only its dedicated route and service. [Textbook deployment handoff](https://github.com/curricula-live/textbook.curricula.live/blob/7ad99d620becdd7937eda3b5b994f1f754063555/deploy/README.md)
