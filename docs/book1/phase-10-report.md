# Phase 10 · Saves and recovery

The two-episode JVM playthrough reopened at 200 seeded instants. Every visible item, read position and world hash matched. A second pass failed every tenth write and still matched 200 times. Both runs ended with the same world hashes as uninterrupted play.

## Measurements on the integrated checkout

| Check | Result |
| --- | --- |
| CrashConsistencyTest | 420 interruptions across 30 saves. All recovered the current or preceding complete revision. |
| SaveCodecTest | 638 single-byte flips and 638 truncations detected. |
| Episode 1 best route | 36 accepted inputs, 739 bytes. |
| Extended journal | 300 accepted inputs, 919 bytes against a 65,536-byte limit. Before the final input the test alternates saving and dropping a bookmark. Both journals reproduce the original world hashes. |
| LoaderTest | Late Episode 1 load median 11,301 µs over 11 opens. The limit is 40,000 µs. |
| HistoryTest | Median 7,101 µs over 11 fresh histories after warmup. The limit is 10,000 µs. Two threads share one replay. |
| CompactionTest | The first mini episode shrank from 664 to 619 bytes and retained 71 seconds of foreground play. |
| AutosaveTest and InputDurabilityTest | 50 inputs in 1 second, 3 writes, 50 inputs retained. Reveal-only writes were at least 2 seconds apart. Flush has a 500 ms cap. |
| SaveHealthTest | The first 5 writes failed. Retries waited 1, 5, 30, 60 and 60 seconds. The next successful save included all 3 inputs. |
| TitleIsolationTest and SessionLeaseTest | 2 titles, 0 crossed paths, 0 changed bytes in the other slot. A closing session keeps its writer lease until IO drains. |
| SaveLoadLoopTest | 200/200 reopens on 246 write attempts. With injected failures, 200/200 on 267 attempts. |
| SaveDumpTest | 12 fields, first rejected input identified, corrupt files exit 1. |
| PackCacheTest | Concurrent requests share a decode. At 90% the next episode stays cold. At 91% it loads once. A failed transition and a memory warning preserve the active episode. |
| Android storage and settings | 8 JVM checks passed. The instrumented file test APK built. App lint reported 0 backup warnings. |

The first concurrent run measured 93,309 µs for loading and 11,449 µs for history while Android tasks were active. With the virtual play suite running, loading fell below budget and history took 11,152 µs. The history row reflects a separate run with the same budget.

With healthy storage the session publishes each input only once that journal prefix is durable. During a disk failure the session allows play in memory. Closing the app before storage recovers can lose those unsaved inputs. A warning becomes eligible after 30 seconds. A recovered backup of a finished episode repairs the primary without reopening the episode or repeating the notice. All 3 integrated recovery tests passed.

## Integration changes

The host now uses the installed episode index and the shared engine cache for prefetch and memory warnings. Reading previous chats never changes the recovery marker. Sources without an index share one active read per session. [ADR-0020](../decisions/ADR-0020-session-pack-cache.md) records this decision. Unit-test lint and resource merging now both depend on the generated Android test assets.

## Physical checks still pending

ADB reported zero connected devices. The shell script passed syntax validation. No physical round has run.

- P10.06 requires AndroidFileSpaceTest on a phone. It runs the same private-storage checks as the passing Robolectric test.
- P10.18 requires a backup with `adb shell bmgr backupnow`, clearing the disposable test installation's data and restoring its save and settings.
- P10.25 requires `tools/device/kill-test.sh` on an unlocked test phone. All 20 force-stop and restart rounds must match the prior world hash and reveal sequence. Confirm visually that the same chat returns at the same position.

Phase 25 measures the 80 ms load target on the floor device. The phase gate is recorded in the P10.25 ledger entry.

The Phase 10 gate passed in 29 seconds with 737 tasks up to date. The integrated test run measured a late load at 4,129 µs and a fresh history at 2,421 µs. The first table retains the separate pocket measurements.
