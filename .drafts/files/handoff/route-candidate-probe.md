# Private route comparison experiment

**Historical verification remains blocked.** The original 24 private baselines and their historical file digests remain unavailable. This isolated experiment explains the two missing-file failures. It supplies no historical approval of changed deliveries.

## Isolation and inputs

A private detached sparse clone used P11.10, `8fa3bb2d6d8bf417e4a0ec800e6c6d7f50e7f894`. The generator invoked the compiled `CanonicalWalk.transcripts` implementation directly for each canonical policy and episode list. No replacement simulation or transcript formatter was used.

The existing compiled classes and ten development pack files came from the fresh gate checkout at P11.24, `af9d4ff8d320bd7a54215e2952b934bc5eb8362f`. Byte comparisons checked the P11.10 sources for CanonicalWalk, Transcripts, CompiledInputs, Policy, VmBot, VmMoves, RouteGoldensTest, TranscriptGoldenTest and the catalog ID fixture. The LocalSimulation helper also matched. Runtime dependencies came from the gate build and included later changes such as API visibility, an invalid-page guard and optional trace evidence. These checks establish the provenance of this experiment only.

## Results

JUnit 4.13.2 ran both real test classes in a separate Java 17.0.21.1 process before and after generation.

| Stage | Tests | Passed | Failed |
| --- | ---: | ---: | ---: |
| Without private files | 4 | 2 | 2 |
| With provisional candidates | 4 | 4 | 0 |

Both initial failures were missing fixture reads. The post-generation run took 13.595 seconds. It exercised all 24 route comparisons and the targeted mini outcome-removal check. The six mini and eighteen reference candidates had valid five-field records and LF endings. All 24 SHA-256 checks passed again after JUnit. The aggregate checksum of the newly created private candidate manifest was `4e3107058ab055173b6bf25b3b46ec12e151f78a9540702ffa3c24231ff39655`. This checksum was first calculated during this experiment and cannot authenticate the historical fixtures.

The candidate files remain outside the handoff, in the disposable private clone only. Both index and tracked worktree comparisons were clean. No public fixtures, repository edits or full-gate success are implied. See `route-golden-recovery.md` for the historical evidence still required.
