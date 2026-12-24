# Save implementation recovery review

Canonical base `7f67e18e3919cc45fa71a116aae7e10d54beb8a9`. Reviewed code base `4b2d5cce01cb55127941808233bb1438f4b9c9c5`. Pinned private patch SHA-256 `c8a0025a864090cd1e6de62e2305ad8736ec65e046a8741c09cb3a356f2e4684`.

The branch records 23 blocked and 2 done in P10. Open direct dependencies outside P10 include P09.25. Later pockets directly waiting on blocked P10 work include P11.16, P11.24, P13.02, P13.07, P13.10, P13.12. This inspection updates no ledger entry and runs no build.

## Candidate and evidence boundary

- `source` contains 618 files selected from committed public source plus the P10 recovery changes. This is a disposable source snapshot without Git metadata, title inputs, private test fixtures or generated outputs. Use a proper isolated private clone with restored local inputs for tests.
- `public-p10.patch` contains 92 reviewed P10 paths. Two files are deliberately separate. `after-p10-11.16.patch` contains only the real save fuzz test for P11.16. The historical P10 report is held back because its figures predate integration. Replace it after measurement.
- All 94 recovered paths match the pinned patch and the recovered review tree byte for byte. 85/94 also match the earlier fresh-10 trial files. Earlier test results are historical evidence only. No integrated P10 test was run on this base here.
- `inventory.csv` assigns each path to its first relevant pocket and records SHA-256. The final actor, session state, view, codec, restore code, API dumps and API descriptions span several pockets. File ownership is for review. These are not individually buildable commits. Split shared files by changes and regenerate API inventories per integration step.
- `checks.csv` contains mandatory checks and executable Gradle arguments. `evidence.csv` maps counts to local XML and hashes. No raw stdout, user input, story lines, secrets or private paths belong in public evidence.

## Adjacent evidence

EngineApiTest 2/2 (review-11). SaveFuzzTest 1/1 (review-11), 1000 twin seeds, mini 947/18466, first episode 1888/37043. TareekhE1VirtualPlayTest 1/2 (fresh-10).

The separate P10.07 candidate in phase10/durability needs review and a real InputDurabilityTest run. It has not been overlaid or counted here. The installed app must receive the saved configuration and progress sources after integration.

## Order of work

1. Resolve P10.01 explicitly. Its blocker permits the integration owner to review the save prerequisite independently of pacing. Record any decision to decouple it. Otherwise wait for P09.25. Keep its failed timing checks and thresholds untouched. Neither a successful apply nor a draft automatically changes the dependency.
2. Restore the versioned slot, structure hash, integrity checks, atomic writes and crash tests. Review the existing policy and integrity ADRs under their historical filenames. Recheck the CLI, graph and ADR-0013 together. Preserve both P10.21 and P10.22.
3. Resolve the acceptance boundary in P10.07. The recovered actor publishes an accepted action before its asynchronous save has completed. The persisted count advances only after IO succeeds. The burst, reopen and kill tests cover flushed checkpoints. A kill between a visible action and its write remains a gap. Prove the new boundary with crash injections, delayed writes and disk failures, then repeat P10.08–19 and P10.23–24 as applicable.
4. Rebuild compiler, model, kernel and engine together. Recheck `:kernel:apiCheck :script:model:apiCheck :engine:apiCheck` and `:engine:test --tests '*.EngineApiTest'`. Preserve the provisional API. This recovery has 226 inventory entries. Correct the existing API guide’s ADR reference to the decision indexed as ADR-0015 before publishing. P11.24 still needs the 60-type contract resolved. No freeze.
5. Recheck all targets in `checks.csv` with the restored inputs. Preserve Android backup settings and launcher declarations during the host merge. Merge the app log code and save problem codes, auto-send intent, CLI engine edge and UI graph edges. Rebuild and recheck the final API dumps. Later run P11.16 from its own patch.
6. Retain the earlier gate failure and independently run the integrated fresh-clone gate. Replace the phase report using those results. Leave device requirements unverified until an actual device run. Avoid destructive backup trials on a player installation.

## Local-only material

Keep this directory, historical patches, XML, logs, local inputs, raw or compiled title data, route transcripts, private expectations, book files, signing material, APKs and build outputs private. After review, stage only explicitly named public source paths and new measured public documentation from a proper integration checkout. Do not push recovery history. Never use a wholesale folder copy as the outgoing diff.

## Per-pocket audit

Early denotes saved targeted runs under phase10/evidence. Fresh-10 denotes the earlier eda1ce0 trial, which stopped after a failed engine timing check. Review-11 contains the rebased API and fuzz checks only. A passing archived suite is not credit for the new base.

| Pocket | Ledger | Open direct prerequisites | Historic checks only | Required follow-up |
| --- | --- | --- | --- | --- |
| P10.01 | blocked | P09.25 | branch proposal, 318 words / 3 policy rows, 1 notice line | Review one-page policy, three cases and one restart sentence. File ADR-0004 carries ID 0011. Resolve P09.25 explicitly. |
| P10.02 | blocked | P10.01 | SaveFileTest 2/2 (fresh-10) / StructureHashTest 2/2 (fresh-10) / PackCodecTest 1/1 (early) / DiffTest 1/1 (early) | Round trip, no story sentences, wording versus structural hashes. Rebuild compiler and runtime together. |
| P10.03 | blocked | P10.02 | SaveCodecTest 2/2 (fresh-10), best 36 inputs 739 bytes, stress 300 inputs 819 bytes, 638 mutations and 638 truncations | Reject every flipped byte and strict prefix. Best route and 300-input stress case under 65536 bytes. Stress repeats the 36-input vector. |
| P10.04 | blocked | P10.03 | AtomicStoreTest 4/4 (fresh-10) | Normal load, corrupt primary, both corrupt, interrupted rotation. |
| P10.05 | blocked | P10.04 | CrashConsistencyTest 1/1 (fresh-10), 420 interruptions across 30 saves | All operation boundaries on 30 writes recover only N or N−1. Record case count. |
| P10.06 | blocked | P10.04 | AndroidFileSpaceRoboTest 1/1 (early) / device unverified | Shared file contract. Compile Android tests. DEV AndroidFileSpaceTest on a real phone. |
| P10.07 | blocked | P10.04 | AutosaveTest 2/2 (fresh-10), 50 inputs, 3 writes / pre-IO kill recovery unverified | 50 in 1 s, ≤3 writes, final 50, reveal spacing ≥2 s, awaited flush ≤500 ms. Also test abrupt death between acceptance and IO. |
| P10.08 | blocked | P10.07 | LoaderTest 2/2 (early), median 17345 μs / LoaderTest 2/2 (fresh-10), median 4560 μs | Fresh, late and episode-end reopen. Record median <40000 μs. |
| P10.09 | blocked | P10.08 | UpdatePolicyTest 2/2 (fresh-10) | Four revisions, replay or carry restart, completed rewards retained, one notice. |
| P10.10 | blocked | P10.03 | MigratorTest 2/2 (fresh-10) | 0→1 rename. Refuse version 99 without replacing any bytes. |
| P10.11 | blocked | P10.02 | ViewStateTest 2/2 (fresh-10) | Mark 40 of 45, unread 5, preserve journal and hash. |
| P10.12 | blocked | P10.04 | SettingsStoreTest 2/2 (early) | Missing defaults, update across two stores, corrupt reset. |
| P10.13 | blocked | P10.07 | TitleIsolationTest 1/1 (fresh-10) / SessionLeaseTest 1/1 (fresh-10) | Two titles, zero crossed paths, deleting one preserves other, reject duplicate writers until IO drains. |
| P10.14 | blocked | P10.07 | SlotOpsTest 3/3 (fresh-10) | Restart retains carry, confirmed reset removes both generations, debug transfer restores reveal. |
| P10.15 | blocked | P10.07 | CompactionTest 2/2 (fresh-10), 664 to 619 bytes | One completed result with positive play time, no active journal, smaller file. |
| P10.16 | blocked | P10.15 | HistoryTest 3/4 (early), median 10788 μs / HistoryTest 4/4 (fresh-10), median 1237 μs / HistoryReplayTest 3/3 (fresh-10) | Rising sequence across episodes. Fresh episode history median <10000 μs. Record regressions too. |
| P10.17 | blocked | P10.03 | SaveDumpTest 2/2 (early) | 12 fields, corrupt exits 1. Check CLI engine dependency, ADR-0013 and graph together. |
| P10.18 | blocked | P10.06 | early debug lint XML, 0 backup issues among 1 total / device unverified | :app:lint has zero backup-related warnings. Inspect merged manifest. DEV disposable backup, clear, restore and verify. |
| P10.19 | blocked | P10.07 | SaveHealthTest 1/1 (fresh-10) | Failures 1/5/30/60/60 s. Recover with all inputs and clear warning. |
| P10.20 | blocked | P10.01 | branch proposal, 145 words | Review checksum threat, integrity decision and trigger for revisiting. File ADR-0005 carries ID 0012. |
| P10.21 | done | none | AssetPackSourceRoboTest 3/3 (branch ledger) | Regression only. Two installed titles, first episode and newer local pack win. |
| P10.22 | done | none | PackCacheTest 2/2 (fresh-10) | Regression only. Decode once, prefetch after 90%, trim to current pack. |
| P10.23 | blocked | P10.15 | CatalogLoaderTest 2/2 (fresh-10) / requires P10.15 compaction | Progress across two titles, unreadable save still listed. No episode decode. |
| P10.24 | blocked | P10.08 P10.09 P10.14 P10.16 | SaveLoadLoopTest 1/1 (fresh-10), 200/200 ordinary reopens, 246 writes, 200/200 faulted reopens, 267 attempts | Two mini episodes. 200 matching reopens normally and 200 with every tenth write failing. Both final hashes match control. |
| P10.25 | blocked | P10.24 P10.05 P10.13 P10.18 | fresh-10 engine tests 235, failed 1, errors 0, skipped 0, gate exit 130 / device unverified | Fresh clone gate with private inputs. DEV tools/device/kill-test.sh 20/20. Replace historical report with integrated measurements and DEV list. |
