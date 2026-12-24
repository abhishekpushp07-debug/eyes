# Private route baseline recovery for Session A

**Blocked.** No historical route files or file digests were recovered. The reserved `sim/src/test/golden/` directory in this handoff is empty. No baseline was regenerated, substituted or committed.

## Provenance

P11.10 at `8fa3bb2d6d8bf417e4a0ec800e6c6d7f50e7f894` records six mini and eighteen reference comparisons in `docs/ledger.csv`. Its tracked golden directory contains only a README. That ledger row places the baselines in a private handoff. Across the available refs, the golden directory’s history contains no transcript files.

The following Git blob identifiers agree at P11.10, the checkout used by the fresh gate (P11.24, `af9d4ff8d320bd7a54215e2952b934bc5eb8362f`), and P11.25, `4b2d5cce01cb55127941808233bb1438f4b9c9c5`.

| File | Git blob |
| --- | --- |
| CanonicalWalk.kt | `c604052ef9efce91d393116f45b9d4b9e5730765` |
| Transcripts.kt | `a9279bc8ab61f4e758b823a0bc672485f44084e1` |
| RouteGoldensTest.kt | `4dcc59ab084a648dc95cb68d324f5c1194ab5a35` |
| TranscriptGoldenTest.kt | `8f06a221441593bfe5f730905b368317266b82ca` |
| golden/README.md | `c2c8caaf09444f8f6305afaeca6b0b385e94a391` |

These identifiers establish source identity only. They cannot authenticate output files. The digest used by `CrossJvmTest` identifies the ordered final world states of a campaign. It does not cover route transcript bytes.

## Search and verification

The fresh test run could not open the first mini route file. I checked the available workspace, repository history, checksum manifests, supplied session archives and session B private input archive. None supplied the missing file set or an independent historical digest list for it. The earlier local B bundle stops at P10.13.

Recovery requires the original 24 private files, or the original digest manifest plus exact historical inputs. The three route names are `first_right`, `wrong_first` and `fixed_random`. Each produces `mini-<route>-<episode>.txt` for episodes 1–2 and `reference-<route>-<episode>.txt` for episodes 1–6. The canonical seed is 1. Preserve the bytes, including final LF. Keep all such files private.

When authenticated files are available, restore them only in the private test checkout. Run `./gradlew :sim:test --tests studio.sim.RouteGoldensTest --tests studio.sim.TranscriptGoldenTest` with the verified development packs. Rerun the full gate after both tests succeed. A current simulation by itself cannot supply historical evidence for those assertions.
