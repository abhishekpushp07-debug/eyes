# Ground truth, 29 December 2026

What Books 1 and 2 really left behind, which versions we stand on, and what would travel to another system.
Counted from `docs/ledger.csv` and from the nine pinned commits in `CONTRACT.md` section 1. Nothing here is remembered.

## Book 1: 625 pockets, 551 done, 27 wait for a phone, 47 wait

"Waiting" means that a check is open or that the pocket stands on one that waits. The chain hangs on one nail: the gate of
Phase 23 (row P23.25). In its last run, on `c6a4cd05`, five tests failed: three of accessibility and two of pictures. All of Phase 24
and most of Phase 25 wait behind it. So the object viewer and the whole of Episode 1 on a phone are code to build on, and not yet proof.

| Phase | What | Done | Waits for a phone | Waiting |
| --- | --- | --- | --- | --- |
| 01 | Repo, toolchain and guardrails | 24 | 06 | · |
| 02 | Kernel: the small typed vocabulary everything shares | 25 | · | · |
| 03 | The studio spine: titles, seasons, episodes as data | 25 | · | · |
| 04 | Script compiler I: read the writer's files exactly | 25 | · | · |
| 05 | Script compiler II: meaning, instructions and story checks | 25 | · | · |
| 06 | Bindings, packs and the studio command line | 25 | · | · |
| 07 | Story engine I: the world, the journal and pure execution | 25 | · | · |
| 08 | Story engine II: choices, proof, tools and what a wrong answer costs | 25 | · | · |
| 09 | The director: time, typing, silence and attention | 25 | · | · |
| 10 | Saves, settings and where packs live | 22 | 06, 18, 25 | · |
| 11 | The robot player and the simulation harness | 25 | · | · |
| 12 | The look and feel kit: tokens, motion, haptics and components | 23 | 19, 25 | · |
| 13 | The app shell and the Studio hub | 21 | 01, 03, 13, 25 | · |
| 14 | The phone itself: status bar, home screen, apps and navigation | 25 | · | · |
| 15 | Lock screen and notifications: where suspense lives | 23 | 22, 25 | · |
| 16 | Chat I: the list of conversations, headers and info pages | 25 | · | · |
| 17 | Chat II: the conversation timeline, built for 120 frames a second | 23 | 21, 25 | · |
| 18 | Chat III: the composer, sending, and a conversation that feels alive | 24 | 25 | · |
| 19 | Chat IV: photographs, voice notes, documents and other attachments | 23 | 08, 25 | · |
| 20 | Choices, pins and proof: the core loop | 23 | 22, 25 | · |
| 21 | Tools I: search the phone, open the files, read the clock | 24 | 24 | · |
| 22 | Tools II: compare, cross-examine, the day page, rule cards | 23 | 24, 25 | · |
| 23 | Sound, touch and light: audio, haptics and 2D effects | 23 | 24 | 1 |
| 24 | 3D core: Filament and the object viewer | 0 | 23, 24 | 23 |
| 25 | The vertical slice: Episode 1 on a phone | 0 | 07, 19 | 23 |

## Book 2: 625 pockets, 0 in the tree, 281 drafted

A draft is a folder under `proposals/book2` on a crew's branch. None is in our modules and none passed a gate.
Calls, email, live alerts, delivery, accounts, purchases, video: none of it exists for a player today.

| Phase | What | Crew | Drafted | Not begun |
| --- | --- | --- | --- | --- |
| 26 | Ground truth, the practice story, four more ways to answer | F/G/H | 8 | 17 |
| 27 | Recorder app and recorded speech | D | 4 | 21 |
| 28 | Calls: ringing, call screen, call log | D | 10 | 15 |
| 29 | Messages app, unknown numbers, a channel that cannot be read | F | 18 | 7 |
| 30 | Scene layer II: places, off-the-record staging | F | 18 | 7 |
| 31 | Documents engine: judgments, scans, registers, logs, email | G | 18 | 7 |
| 32 | Photo forensics, list matching and the board | G | 13 | 12 |
| 33 | Real time: a live broadcast, parallel roads, a countdown | C | 14 | 11 |
| 34 | Building a case: paper against paper | G | 14 | 11 |
| 35 | Carry-forward ledger, recap, consequences across episodes | A | 18 | 7 |
| 36 | Art pipeline: photographs, depth maps, region authoring tool | H | 7 | 18 |
| 37 | 3D evidence set and viewer II | H | 6 | 19 |
| 38 | Voice and sound production, mixing, subtitles | H | 1 | 24 |
| 39 | Live mode: real notifications, daily cadence | D | 8 | 17 |
| 40 | Onboarding and hints | C | 17 | 8 |
| 41 | Settings and accessibility II | C | 17 | 8 |
| 42 | Languages: Hinglish, Hindi, English | · | 0 | 25 |
| 43 | Episode delivery: Play Asset Delivery or CDN | J | 11 | 14 |
| 44 | Accounts and cloud saves | J | 8 | 17 |
| 45 | Purchases and entitlements | L | 15 | 10 |
| 46 | Analytics, crash reporting, remote config | L | 16 | 9 |
| 47 | Performance II: low-end mode, memory limits | K | 10 | 15 |
| 48 | Video I: clips as evidence, video messages, the opening film | K | 10 | 15 |
| 49 | Authoring tools I: live preview, hot reload | K | 10 | 15 |
| 50 | Beta-ready gate: six episodes, everything on | A | 10 | 15 |

## Versions

Read on 29 December 2026 from Maven Central's own lists, services.gradle.org, developer.android.com and the projects' release pages.
**We stand on the newest stable version of everything but one, so nothing moves today.**

| Library | Ours | Newest stable | Next, not stable | What a move would bring and cost |
| --- | --- | --- | --- | --- |
| Kotlin, its Compose and serialization plugins | 2.5.0 | 2.5.0 | 2.5.20-Beta1, planned for March 2027 | A tooling release. Wait for it. |
| Gradle | 9.9.4 | 9.9.4 | · | · |
| Android Gradle plugin | 9.5.3 | 9.5.3 | · | · |
| Android platform | 37.2 | 37.2 | first beta of Android 18 | Nothing before it is stable. `minSdk` 26 stays. |
| Compose, by its list 2026.12.00 | 1.13.1 | 1.13.1 | 1.14.0-alpha03 | Alpha. No. |
| Activity | 1.13.1 | 1.13.1 | 1.14.0-alpha03 | Alpha. No. |
| Emoji2 | 1.7.0 | 1.7.0 | · | · |
| Metrics | 1.0.0 | 1.0.0 | · | · |
| Media3 | 1.11.2 | 1.11.2 | 1.12.0-rc02 | For S04: repairs of early renderer starts between clips, of black Compose backgrounds behind a video surface up to Android 11, faster wake on decoder errors. Move when 1.12.0 is stable, before Phase 54 measures joins. |
| Filament | 1.82.0 | 1.82.0 | · | · |
| Coil | 3.7.0 | 3.7.0 | · | · |
| Coroutines | 1.11.0 | 1.11.0 | 1.12.0-rc01 | Repairs of missed `SharedFlow` values and of `runTest` with background work; some renames. Move when stable, with all engine tests. |
| Serialization | 1.13.0 | 1.13.0 | · | · |
| Immutable collections | 0.5.2 | 0.5.2 | · | · |
| Okio | 3.19.0 | 3.19.0 | · | · |
| tomlj | 2.2.0 | 2.2.0 | · | · |
| Bundletool | 1.18.3 | 1.18.3 | · | · |
| JUnit 4 | 4.13.2 | 4.13.2 | · | The line is finished. Robolectric and Compose tests still stand on it. |
| Turbine | 1.2.1 | 1.2.1 | · | · |
| Robolectric | 4.18.1 | 4.18.1 | 4.19-beta-1 | Beta. No. |
| Roborazzi | 1.83.0 | **1.84.0** | · | No change of its interface; only pictures with the accessibility legend must be taken again. Not moved: pictures cannot be made here while Google's Maven is closed, and a picture tool moves only where every picture can be compared the same hour. For S11, on the first computer that builds Android. |
| Macrobenchmark | 1.5.0 | 1.5.0 | 1.6.0-alpha04 | Alpha. No. |
| UI Automator | 2.4.1 | 2.4.1 | · | · |
| Android test runner | 1.7.0 | 1.7.0 | · | · |
| detekt | 1.23.8 | 1.23.8 | 2.0.0-alpha.8 | The only old one: 1.23.8 was built for Kotlin 2.0, we write 2.5. Version 2 reads 2.5, but our own rules in `StudioRules.kt` must be written again for its new interface. About one pocket, when it is stable. |
| ktlint | 1.8.0 | 1.8.0 | · | · |
| Kover | 0.9.11 | 0.9.11 | · | · |
| Binary compatibility validator | 0.18.2 | 0.18.2 | · | · |

## The door kept open

`tools/book3/second/run.sh` compiles `:kernel`, `:script:model` and `:engine` a second time, for Kotlin/JS: the same source files, not a copy. It takes
seconds. Nothing runs; it only proves that the three modules need no more of Java than what stands in `tools/book3/second/standin/`. A new Java import there
fails with its file and line. Then the question is: does the engine need it? If yes, add the type to the stand-in in the same commit, and
it is on the list of what another system must bring.

That list today, all of it small:

- SHA-256, GZIP with its CRC-32 and a bounded inflater: packs and saves
- day numbers and the length of a month: `StoryTime`, `VisibleClock`
- text folding (NFKD, NFC), code points and whole signs (`\\X`): search and previews
- patterns with named groups and `region`: event lines and rule cards
- decimal numbers written out plainly: canonical JSON
- locks, `@Volatile`, an atomic reference, a weak reference, a set of bits, maps shared by threads and maps by identity: caches and search
- strict `atan2`, degrees and rounding, the very same numbers on every device: who sees whom on a floor plan
- AES-GCM, HMAC, PBKDF2, ECDSA over P-256 with its curve arithmetic, Base64: sealed packs, invitations and signatures
