# Phase 06 closeout

## Verification

- Gate recorded `BUILD SUCCESSFUL in 2m 23s`.
- Ledger check recorded `BUILD SUCCESSFUL in 5s`.
- Pack compilation task recorded `> Task :compileTitles`.

The recorded pocket runs contain 39 passed, 0 failed and 0 skipped JVM tests.

| Pocket | Passed | Failed | Skipped |
| --- | ---: | ---: | ---: |
| P06.01 | 1 | 0 | 0 |
| P06.02 | 1 | 0 | 0 |
| P06.03 | 1 | 0 | 0 |
| P06.04 | 1 | 0 | 0 |
| P06.05 | 1 | 0 | 0 |
| P06.06 | 1 | 0 | 0 |
| P06.07 | 1 | 0 | 0 |
| P06.08 | 1 | 0 | 0 |
| P06.09 | 1 | 0 | 0 |
| P06.10 | 1 | 0 | 0 |
| P06.11 | 1 | 0 | 0 |
| P06.12 | 1 | 0 | 0 |
| P06.13 | 1 | 0 | 0 |
| P06.14 | 2 | 0 | 0 |
| P06.15 | 1 | 0 | 0 |
| P06.16 | 1 | 0 | 0 |
| P06.17 | 1 | 0 | 0 |
| P06.18 | 1 | 0 | 0 |
| P06.20 | 2 | 0 | 0 |
| P06.21 | 1 | 0 | 0 |
| P06.22 | 1 | 0 | 0 |
| P06.23 | 2 | 0 | 0 |
| P06.25 | 14 | 0 | 0 |

## Episode pack budgets

The JVM median includes decompression, decoding, integrity and instruction checks.
Each episode gets 25 warmups and 25 timed reads. Limits are 61440 bytes and under 15 ms.

| Episode | Ops | Interactions | JSON bytes | Pack bytes | Median ms |
| ---: | ---: | ---: | ---: | ---: | ---: |
| 1 | 253 | 18 | 81288 | 19446 | 14.564 |
| 2 | 142 | 14 | 57908 | 14985 | 6.714 |
| 3 | 117 | 16 | 55872 | 14476 | 5.643 |
| 4 | 158 | 15 | 65891 | 17652 | 6.605 |
| 5 | 189 | 15 | 66572 | 17434 | 7.896 |
| 6 | 159 | 12 | 55879 | 15714 | 5.382 |

## Determinism

Two consecutive full title compiles produced matching SHA-256 lists for 8 files.

### First compile

```text
f14fff2d191f443003f58431c4af57fdb6814317eb9d6009c447c503dce87c52  tareekh/index.json
a8c11102037482b62adcb3104f1520f0beced6af63f87c26395e41bb2e9b82ed  tareekh/s1/e01.pack
6207246ecbcc313c4adcb804c4b01a1339a556c928db819e9515346467c976cb  tareekh/s1/e02.pack
c95fe465c6417f63e80d04a5419e33563e123fa8ba8c3669cdb3f9991c052755  tareekh/s1/e03.pack
adcae2cff9e76e3cdb81d8060dda324627938b7d8fdada221996d8332c94ffe4  tareekh/s1/e04.pack
347f46d465de4139910c155da76c6b86f0f63cf88408acc521bf7562d5f97543  tareekh/s1/e05.pack
dbc8340364d6f905b53ac1835b3040f354098cb9575a0fde8e88c70b6cc1fc1d  tareekh/s1/e06.pack
acfa5f67556c0088e69c0b46f83007c5df76862e81cfc2d7d601b73430c37fe5  tareekh/title.pack
```

### Second compile

```text
f14fff2d191f443003f58431c4af57fdb6814317eb9d6009c447c503dce87c52  tareekh/index.json
a8c11102037482b62adcb3104f1520f0beced6af63f87c26395e41bb2e9b82ed  tareekh/s1/e01.pack
6207246ecbcc313c4adcb804c4b01a1339a556c928db819e9515346467c976cb  tareekh/s1/e02.pack
c95fe465c6417f63e80d04a5419e33563e123fa8ba8c3669cdb3f9991c052755  tareekh/s1/e03.pack
adcae2cff9e76e3cdb81d8060dda324627938b7d8fdada221996d8332c94ffe4  tareekh/s1/e04.pack
347f46d465de4139910c155da76c6b86f0f63cf88408acc521bf7562d5f97543  tareekh/s1/e05.pack
dbc8340364d6f905b53ac1835b3040f354098cb9575a0fde8e88c70b6cc1fc1d  tareekh/s1/e06.pack
acfa5f67556c0088e69c0b46f83007c5df76862e81cfc2d7d601b73430c37fe5  tareekh/title.pack
```

## Level 0 compilation

Compiling the scratch title copy with binding files renamed to `.off` produced 6 episode packs.

## Episode 1 binding coverage

The Episode 1 binding test verified 100% choices, 100% targets, 100% pin sources and 100% assets with development placeholders allowed.

## Spoiler scan

Spoiler-scan tests recorded 2 passed, 0 failed and 0 skipped cases.

## Owner reports

These counts refer to private build reports. The brief text and review entries stay in the handoff files.

| Report | Entries |
| --- | ---: |
| Art briefs | 16 |
| Art regions | 4 |
| Voice briefs | 3 |
| Voice casting | 3 |
| Writing items | 60 |
| Choice review | 90 |
| Foreign-speaker review | 14 |

## Doctor outputs

### `tareekh`

```text
Tareekh (tareekh) · version 1, engine API 1
Episodes compiled 6/6
Diagnostics 0 errors, 15 warnings
Rules passed 94/94
Coverage 16% choices, 16% targets, 16% pins, 16% assets
Assets 0 present, 13 missing, 0 over limit
Newer emoji 2
Writing brief 60 items
Compressed episodes 99707 bytes
Reports /workspace/eyes/build/reports/titles/tareekh
```

### `mini`

```text
The Return Slot (mini) · version 1, engine API 1
Episodes compiled 2/2
Diagnostics 0 errors, 1 warnings
Rules passed 17/17
Coverage 0% choices, 0% targets, 0% pins, 0% assets
Assets 0 present, 0 missing, 0 over limit
Newer emoji 1
Writing brief 3 items
Compressed episodes 4337 bytes
Reports /workspace/eyes/build/reports/titles/mini
```

### `_template`

```text
The Last Lift (starter) · version 1, engine API 1
Episodes compiled 1/1
Diagnostics 0 errors, 0 warnings
Rules passed 10/10
Coverage 0% choices, 0% targets, 0% pins, 0% assets
Assets 0 present, 0 missing, 0 over limit
Newer emoji 0
Writing brief 3 items
Compressed episodes 1184 bytes
Reports /workspace/eyes/build/reports/titles/starter
```

The separate ledger task checked 150 rows. The four Episode 1 coverage figures refer to the binding test. The budget table records the final gate run with 25 warmups and 25 timed reads. An earlier build running Android dex generation and coverage concurrently measured 16.481 ms for Episode 1. The final reader uses a bounded output buffer and caches escaped field names locally during canonical serialization. The 15 ms threshold and all verification steps are unchanged.

## Integration notes

- The release scan decoded the title and six episodes using test-only media records. Actual release media are still missing. The scan distinguishes a verbatim choice prompt from a branch description repeated inside it. Inserting that same description into a lexicon fails the scan.
- Episode 1 covers 18 choices, 43 options, six pin cards, six photos and four regions. Writer review is required for inferred presentation and media. Season percentages in the doctor output average six episodes.
- The editable starter sample needed a second proof option and an eight-word or longer hook. The original scripts and all builder materials are unchanged.
- The compiler exposes the model types used in its public API. The CLI depends directly on the compiler. Hotspot overlap uses pure Kotlin geometry and the pack test uses a fixed project RNG seed.
- The Gradle task reads a quoted root identifier before the first TOML table for selection. The title compiler validates the manifest. The Android unit tests require generated assets, so the gate runs title compilation before the tests.
- The debug APK is a platform build. The generated packs do not establish a playable UI or real-device performance.
