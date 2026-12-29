# Survey · build-gate

Read-only, at `0b7fc8f42`. [V] or VERIFIED was read in the code, [I] or INFERRED is advice. Where it differs from `../CONTRACT.md`, the contract wins.

## summary

Read-only survey of the gate machinery and pack integrity at the base tree (0b7fc8f42). No Gradle task was run.

- **Gradle is blocked here.** build-logic needs AGP and bundletool from dl.google.com, which returns 403. JDK 17 and the Android SDK are also missing. Until fixed, crews can only compile pure code outside Gradle.
- **The gate is strict and currently red per docs.** Limits include 300-line files, 40-line functions, no magic numbers, and no unwired file.
- **The engine is at its cap:** exactly 90 of 90 public top-level types. World, Selectors, BindingFile and SoundsBinding are within 10 lines of the file limit. New work needs new files plus one-line hooks.
- **The ledger knows only Book 1's 625 ids.** Book 3 rows in docs/ledger.csv would break ledgerCheck, sliceCheck and the audit. Union the indexes and give each phase its own ledger file.
- **Phase 57 starts from zero.** Packs have plain SHA-256 self-checks, with no signature, encryption or tester mark. The release scan rejects any sealed pack or detached signature today.
- **Phase 75 can copy** sliceCheck, finalCampaign, the size budget and the audit.
- **Book 2 is unwired.** Its branches contain proposals only, so Book 3 cannot compile against Book 2 types.

One integrator should own the shared build files.

## seams

### build-logic/convention/src/main/kotlin/LedgerCheckTask.kt
- **what**: VERIFIED. Reads docs/ledger.csv (id,status,commit,date,checks,notes; done|pending-device|blocked|waiting) and one index, docs/book1/pockets.json. Unknown id fails. A done row needs its deps done or pending-device, and each named test class must have a non-skipped, non-failed JUnit XML in its module.
- **howToExtend**: One integrator turns index into a file collection over docs/book*/pockets.json and ledger into docs/ledger.csv plus docs/book3/ledger/phase-NN.csv, and extends LedgerCheckTaskTest. P26.02 already specifies the index union, LIVE and pending-live; an unwired draft is on origin/book2/work-h under proposals/book2/H/P26.02. Agree the shape with Book 2 so it is done once.

### docs/architecture/modules.toml + build-logic/convention/src/main/kotlin/CheckModuleGraphTask.kt
- **what**: VERIFIED. Each module needs a [":path"] section with projects and external lists covering every production edge. Pure modules see only pure modules; :kernel is stdlib only; :ui:kit cannot see :engine; apps and surfaces cannot see each other; Material is banned. Test edges are not checked.
- **howToExtend**: New module: settings.gradle.kts include, build.gradle.kts, Module.kt with MODULE, toml section, ADR. If pure, also add it to pureModules (line 27). New library: pin in gradle/libs.versions.toml, toml external entry, ADR.

### build-logic/convention/src/main/kotlin/CheckPurityTask.kt:191-301
- **what**: VERIFIED. Pure sources (tests included) may not import android, androidx, java.awt or kotlin.random; engine also may not read the clock. Android modules may use studio.engine.vm.* and studio.engine.world.* only if listed in androidNames per source set. engine.query, session and director are free.
- **howToExtend**: A new Android module has no entry, so its first such import fails. Prefer query/session types; otherwise add an exact name for that source set.

### build-logic/convention/src/main/kotlin/StudioGatePlugin.kt:87-135
- **what**: VERIFIED. Gate order: ktlintCheck, detekt, checkModuleGraph, checkPurity, checkGenericity, checkSecrets, compileTitles, composeReportCheck, apiCheck, checkBuildLogic, test, clockTest, verifyShots, koverVerify, ledgerCheck, simTitles, mountCheck.
- **howToExtend**: Add a root check to both the guards list and the stages map. gateFast falls back to the full gate if any changed file is outside a module, docs/ or titles/.

### engine/src/test/kotlin/studio/engine/EngineApiTest.kt:38-88
- **what**: VERIFIED. Every public engine class must be listed identically in engine/api/engine.api, docs/engine-api.md and docs/decisions/ADR-0006-engine-api-v1.md. MAX_TYPES = 90 and the document states exactly 90 are used.
- **howToExtend**: Keep new engine types internal, nest them in an existing sealed family, or put pure data in :script:model or a new pure module. Otherwise raise the cap once through an ADR for all of Book 3, then run :engine:apiDump and update both documents.

### build-logic/src/main/kotlin/studio/build/SeamCheck.kt + docs/seams.sha256 + docs/seams.md
- **what**: VERIFIED. 38 files across 20 frozen seams plus 3 API dumps are byte-hashed. Any change needs a new hash row, a compatibility test and one reason line. seamCheck is separate from gate.
- **howToExtend**: Batch seam edits per file through the integrator, because parallel edits always conflict on the hash row. New seams get a contracts entry and rows.

### build-logic/convention/src/main/kotlin/StudioTitlePackPlugin.kt:142-160
- **what**: VERIFIED. The accepted patterns decide which title files Gradle tracks: title, cast, lexicon, files, seeds, rules and clues toml, stories and bindings, img webp, cue ogg, voice ogg and peaks, model glb, doc toml. No video, endings, places, social or paper files. sounds.toml is used by a title but absent from the list.
- **howToExtend**: Each new title file kind needs a pattern here plus a reader through the compiler's TitleWalker, the only allowed file walker.

### config/genericity/{seed,allow}.txt + build-logic/convention/src/main/kotlin/CheckGenericityTask.kt
- **what**: VERIFIED. Forbidden words are a seed list plus words derived from every title.toml and cast.toml. Whole-word, case-insensitive, over all src including tests and resources, except src/test of :script:compiler and :sim. Dots separate words; CamelCase does not.
- **howToExtend**: Rename first. If a word is truly generic, add 'word # reason' to allow.txt. Every new title or cast name grows the list automatically.

### build-logic/convention/src/main/kotlin/CheckMountTask.kt + config/unmounted-allow.txt
- **what**: VERIFIED. A src/main file whose top-level non-private declarations are not named in another main file, kts or xml fails. testkit, ui/testkit, benchmark and build-logic are exempt.
- **howToExtend**: Wire the caller in the same change, or add 'path reason' naming the pocket that will mount it. Expect many entries while Book 2 is unwired.

### config/detekt/detekt.yml + build-logic/convention/src/main/kotlin/StudioRules.kt
- **what**: VERIFIED. Zero issues allowed: function 40 lines, complexity 10, 5 parameters (data classes too), nesting 3, file 300 lines, no magic numbers including 0, 1 and 2, even in tests. Custom rules ban !!, public Any, Dispatchers in src/main, mutable stable API, literal UI text, spring/tween literals and indication overrides.
- **howToExtend**: Named constants, *Tokens.kt files, lexicon keys and kit Motion. Wide data classes use @Suppress("LongParameterList") as existing code does (59 uses).

### config/compose-allow.txt + config/compose_stability.conf
- **what**: VERIFIED. composeReportCheck fails non-skippable composables unless listed as 'module.symbol | reason'. An unstable parameter fails even when listed.
- **howToExtend**: Use immutable collections and stable state holders. The allow list only excuses non-skippable functions.

### build-logic/convention/src/main/kotlin/StudioClocks.kt
- **what**: VERIFIED. Wall-clock tests must be registered in clockMethods; they are excluded from test and run serially in clockTest.
- **howToExtend**: Prefer virtual time. Add an exact class and method entry for any real timing budget.

### build-logic/convention/src/main/kotlin/StudioCoveragePlugin.kt
- **what**: VERIFIED. koverVerify line floors: kernel 90, script:model 85, script:compiler 90, engine 90, sim 70.
- **howToExtend**: Add a floor for any new pure module; new code in existing modules must carry its own tests.

### app/src/main/kotlin/studio/app/PluginWiring.kt
- **what**: VERIFIED. Single place where apps and tools register: install for playback and build for the catalog. pendingApps and pendingTools list kinds without a UI. Guides: docs/handbook/add-an-app.md and add-a-surface.md.
- **howToExtend**: Implement AppPlugin or SurfacePlugin in its own module, register it in both lists, and extend PluginWiringTest.

### script/model/src/main/kotlin/studio/script/model/pack/{PackCodec,PackHeader,PackReader}.kt
- **what**: VERIFIED. Pack = STPK magic, version byte 1, one canonical gzip member of JSON, 4 MB cap, contentHash and structureHash. PackReader.readTitle and read return Outcome with PACK_* codes. This is self-consistency, not authenticity.
- **howToExtend**: Leave V1 bytes alone. Put sealing in a separate outer envelope opened before PackReader. Optional pack fields follow the existing @IntroducedAt pattern with hidden compatibility constructors.

### platform/src/main/kotlin/studio/platform/{AssetPackSource,PackIndex}.kt
- **what**: VERIFIED. The phone reads index.json, then each file is checked for size and SHA-256 against it. The higher index.version wins between bundled assets and filesDir/titles/<id>. Nothing authenticates index.json, so whoever writes that directory controls the content.
- **howToExtend**: Verify a signature over the exact index.json bytes before parsing, in the private read(id, installed) path. That one check covers every listed file.

### build-logic/convention/src/main/kotlin/{ReleaseTitleMetadata,ReleasePackEnvelope,CheckReleaseContentsTask}.kt
- **what**: VERIFIED. Release archives accept only title.pack, catalog.days, <season>/eNN.pack and assets/<sha256>, and the listed files must equal the observed files. Every .pack must be the canonical STPK envelope with a release header and no placeholder media. Classes in debug or gallery packages and any playtest path are rejected.
- **howToExtend**: Phase 57 must teach these files the signature file and sealed extension, with tests in CheckReleaseContentsTaskTest and ReleaseDexTest. Until then a sealed build fails its own release check.

### script/compiler/src/main/kotlin/studio/script/compiler/emit/Emitter.kt and script/cli/src/main/kotlin/studio/script/cli/Main.kt
- **what**: VERIFIED. Emitter writes the packs, digest-named assets, index.json and catalog.days. studioc has check, compile, stats, art-brief, voice-brief, writing-brief, explain, doctor, scan-bundle, diff, story check, save, sim and step.
- **howToExtend**: Add sign, seal and trace as separate studioc commands that post-process an emitted directory, so ordinary compilation stays deterministic and keyless.

### build-logic/src/main/kotlin/studio/build/SliceCheck.kt + tools/slice_check.py + docs/book1/slice.toml
- **what**: VERIFIED. sliceCheck reads finished reports and fails on missing evidence: story facts, required suites and methods, documents, budgets, campaign numbers and ledger count = 625.
- **howToExtend**: Add docs/book3/slice.toml and a sibling book3Check task. Parameterise the reader's spec path rather than copying the script.

### sim/src/test/kotlin/studio/sim/FinalCampaignTest.kt and sim/src/main/kotlin/studio/sim/{Campaign,EndingRules,SeasonRules,Stuck}.kt
- **what**: VERIFIED. :sim:finalCampaign plays 24,000 carried seasons from release packs and writes build/reports/campaign-final.json and .md. Its episode count and ending rule are Book 1 constants. simTitles runs 400 per title by default (-Pstudio.sim.runs=N).
- **howToExtend**: Add a second campaign test for the Book 3 season with its own report name and constants. Keep the Book 1 proof unchanged.

### tools/ledger_audit.py and .github/workflows/focus-e.yml:44
- **what**: VERIFIED. The audit compares ids with a fixed Book 1 set, and focus-e asserts 625 rows and 625 index entries. Each non-device check needs a measured value, written KIND#n=value when there are several.
- **howToExtend**: Leave both on Book 1 files. Parameterise the audit by index and ledger path for Book 3.

### .github/workflows/{gate,nightly}.yml
- **what**: VERIFIED. gate.yml runs on main, gate/** and manual dispatch with JDK 17+21, SDK 37.2 and ffmpeg (120 minute limit). nightly.yml is manual dispatch only; despite the name there is no schedule.
- **howToExtend**: Add book3.yml on book3/** with per-module jobs. INFERRED: GitHub runs a schedule only from the default branch, so a true nightly needs main.

### build-logic/convention/src/main/kotlin/studio/build/SizeBudget.kt
- **what**: VERIFIED. sizeBudget checks the arm64 base, the 3D delta and each episode pack from a release bundle and writes build/reports/size-budget.json. Media has written limits in docs/assets.md (season average 8 MB per episode); I found no automatic season sum.
- **howToExtend**: Phase 75 adds a per-episode media sum from index.json sizes as a new pure class with its own test, not inside this 281-line file.

### kernel/src/main/kotlin/studio/kernel/Problem.kt
- **what**: VERIFIED. ProblemCode is one closed enum in a public API module. BIND_* codes must appear in docs/bindings.md, BindingFile.keys must equal the guide's keys, and DiagnosticsCorpusTest iterates the codes.
- **howToExtend**: Reserve all Book 3 codes in one integrator change with kernel apiDump, then crews add the documentation and corpus case with the code that raises them.

### docs/decisions/
- **what**: VERIFIED. ADR numbers 0000-0022 are used, several twice, plus 2020 and 2024 and docs/adr/0008-0010. Book 2 plans 0011-0022, colliding with existing files.
- **howToExtend**: Use phase-based numbers, for example ADR-5701 for Phase 57, and list each one in docs/decisions/README.md.


## hotFiles

### settings.gradle.kts
- **why**: One include line per new module; 22 modules now. Book 2 also adds seven that do not exist yet.
- **phases**: Any phase that adds a module, including 57 if panel code gets its own

### docs/architecture/modules.toml
- **why**: Every new production dependency edge must be declared here
- **phases**: Any phase with a new edge, module or library

### build-logic/convention/src/main/kotlin/CheckPurityTask.kt
- **why**: androidNames allowlist for engine vm/world types, per source set
- **phases**: Every phase with new Android screens that touch world or vm types

### build-logic/convention/src/main/kotlin/CheckModuleGraphTask.kt
- **why**: Hard-coded pureModules set
- **phases**: Any phase adding a pure module

### build-logic/convention/src/main/kotlin/LedgerCheckTask.kt
- **why**: Must accept more than one index and ledger before any Book 3 pocket can be recorded
- **phases**: All 51-75; do it once, first, with Book 2

### build-logic/convention/src/main/kotlin/StudioTitlePackPlugin.kt
- **why**: Tracked title inputs; also the natural hook for a signing step after compileReleaseTitles
- **phases**: 57 and every phase with a new title file kind

### build-logic/convention/src/main/kotlin/StudioGatePlugin.kt
- **why**: guards and stages lists for new root checks
- **phases**: 57, 75 and any phase adding a check

### build-logic/convention/src/main/kotlin/StudioClocks.kt
- **why**: Registry of wall-clock tests
- **phases**: Any phase with a measured time budget

### config/compose-allow.txt
- **why**: Exceptions for non-skippable composables
- **phases**: Every UI phase

### config/unmounted-allow.txt
- **why**: Temporary excuse for code whose caller is not wired yet
- **phases**: All 51-75 while Book 2 is unwired

### docs/seams.sha256
- **why**: Hash row for each frozen file; guaranteed merge conflict when two crews edit the same seam
- **phases**: Any phase touching a seam file

### engine/api/engine.api
- **why**: API dump checked byte for byte, together with docs/engine-api.md and ADR-0006
- **phases**: Any phase changing the engine's public surface

### script/compiler/src/main/kotlin/studio/script/compiler/bind/BindingFile.kt
- **why**: 295 of 300 lines and a frozen seam. Split it before anyone adds a binding key. (Directory inferred; find by file name.)
- **phases**: Every phase adding authoring keys

### engine/src/main/kotlin/studio/engine/query/Selectors.kt
- **why**: 296 of 300 lines and a frozen seam. New selectors need their own files.
- **phases**: Every phase adding a screen

### engine/src/main/kotlin/studio/engine/world/World.kt
- **why**: 297 of 300 lines; WorldHash.kt is 295. New world state needs a nested holder type and a hash entry.
- **phases**: Every phase adding saved story state

### script/model/src/main/kotlin/studio/script/model/pack/EpisodePack.kt
- **why**: 243 lines, frozen seam, serialized shape
- **phases**: Every phase adding pack data

### app/build.gradle.kts
- **why**: The app must depend on every new app module; release and signing tasks hang from it
- **phases**: 57 and every phase with a new app module

### app/src/main/kotlin/studio/app/PluginWiring.kt
- **why**: Both registration lists for apps and surfaces
- **phases**: Every phase adding an app or tool

### build-logic/convention/src/main/kotlin/ReleaseTitleMetadata.kt
- **why**: Closed list of files allowed in a released title
- **phases**: 57 and any phase shipping a new asset type (video, for example)

### docs/ledger.csv
- **why**: Do NOT add Book 3 rows here; three tools assert exactly the 625 Book 1 ids
- **phases**: All 51-75 must use their own files


## phases

### 57 Sealed, signed test builds and the panel
- **exists**: VERIFIED: SHA-256 self-checks (PackCodec, PackReader, PackIndex); immutable digest-named assets; SpoilerScan and studioc scan-bundle for leaked author text; release content audit; APK signing through STUDIO_KEYSTORE, STUDIO_KEYSTORE_PASSWORD, STUDIO_KEY_ALIAS and STUDIO_KEY_PASSWORD; tools/release/build-internal.sh; a debug-only playtest log in app/src/debug. The app has no network permission.
- **missing**: Signature on packs or index; episode encryption; per-episode keys; tester mark and trace tool; key rotation; panel record, consent, cap and leave-with-data; stop and miss counts per line; 'this lost me' tap and three questions; writer's page; key custody document. A search for the common signature and AES-GCM API names in the nine Book 2 proposal branches found none. The Phase 43 checks the plan wants to extend exist only as hash-based proposals. P46.17 and P46.18 specify a signed config document; share one signature primitive with them.
- **placeNewCode**: Pure seal types and verifier: script/model/src/main/kotlin/studio/script/model/seal/. Signer, sealer, marker, tracer: new files in :script:cli. Phone-side opening: new files in :platform called by AssetPackSource. Panel counts and rules: a small pure module (:panel) or :services:core once Book 2 lands. Screens in :ui:hub and :ui:settings. Writer's page: a studioc report command. Never name a shipping package playtest, debug or gallery.
- **editsToExisting**: AssetPackSource.kt (verify before PackIndex.read), PackIndex.kt, ReleaseTitleMetadata.kt, ReleasePackEnvelope.kt, CheckReleaseContentsTask.kt with tests, StudioTitlePackPlugin.kt (sign after compileReleaseTitles), Problem.kt (new codes plus apiDump), cli Main.kt, tools/release/build-internal.sh, docs/release.md.
- **sharedTypes**: PROPOSED
  @JvmInline value class KeyId(val value: String)
  class PackSignature(val key: KeyId, val bytes: ByteString) // over exact index.json bytes, stored as index.sig
  sealed interface SealVerdict { data class Trusted(val key: KeyId, val mark: TesterMark?) : SealVerdict; data class Refused(val reason: SealProblem) : SealVerdict }
  enum class SealProblem { UNSIGNED, UNKNOWN_KEY, BAD_SIGNATURE, WRONG_TITLE, WRONG_EPISODE, KEY_NOT_RELEASED }
  @JvmInline value class TesterMark(val value: String)
  fun interface EpisodeKeys { suspend fun keyFor(key: EpisodeKey): Outcome<ByteString> }
  sealed interface PanelEvent { Stopped(line); Missed(question, kind); HintUsed(question); LostMe(line); Answered(episode, question, choice) } // no person id
  INFERRED: with minSdk 26 use ECDSA P-256 with SHA-256 and AES-256-GCM; the platform only gained Ed25519 around API 33. Note EpisodeKey lives in :engine world, so :script:model needs its own title/season/episode triple.
- **dependsOn**: Phase 43 delivery (key and file arrival), Phase 46 consent and outbound rules, Phase 44 or whichever Book 2 phase adds the network, P50.16 local beta snapshots. All are proposals only. Seal, sign, refuse, mark and trace can be built and tested now; key download, sending and human panel evidence cannot. Three household players are owner evidence, never to be simulated.

### 75 Season gate and handoff
- **exists**: VERIFIED: sliceCheck reader and slice.toml pattern; :sim:finalCampaign (24,000 seasons, JSON and Markdown reports); simTitles; Stuck, EndingRules, SeasonRules, DeadContent and Coverage in :sim; sizeBudget; AssetRef.placeholder with release refusal in ReleaseTitleMetadata; studioc doctor and art-brief; tools/ledger_audit.py; tools/device/run-all.sh and phone checks; docs/book1/exit-report.md and docs/book2-handoff.md formats.
- **missing**: Book 3 slice file and task; season campaign that proves each planned ending is reachable; per-episode and season media sum; one count of placeholders across a title; explicit fallback season with 3D off and the light tier; three-tier device evidence; panel completion figure; Book 3 handoff ledger. INFERRED: ending support depends on the earlier Book 3 ending phase.
- **placeNewCode**: docs/book3/slice.toml; build-logic/src/main/kotlin/studio/build/Book3Check.kt; sim/src/test/kotlin/studio/sim/SeasonCampaignTest.kt with a Gradle task beside finalCampaign; debt list as a new :script:cli command reading compiled packs; media sum as a new file in build-logic/convention/src/main/kotlin/studio/build/.
- **editsToExisting**: tools/slice_check.py (spec path as an argument), tools/ledger_audit.py (index and ledger paths), :sim build file (second campaign task), StudioCoveragePlugin.kt and its test (exclude the new campaign from coverage like finalCampaign), cli Main.kt.
- **sharedTypes**: PROPOSED
  data class DebtItem(val kind: DebtKind, val asset: String, val episode: Int, val pocket: String)
  enum class DebtKind { PICTURE, VOICE, VIDEO, MODEL, TEXT, DEVICE, LIVE, OWNER }
  data class EndingReach(val ending: String, val robotRuns: Long, val playedByHand: Boolean)
  data class SeasonGateReport(val seasons: Long, val stuck: Long, val endings: List<EndingReach>, val mediaBytesByEpisode: List<Long>, val debt: List<DebtItem>)
  Report ids only, never titles or prose.
- **dependsOn**: All of 51-74, Phase 57 panel counts, Book 2 with an owner GO, a finished season text and real phones. The plan marks 55, 56, 60, 66, 69, 74 and 75 as waiting for story. Tooling can be built now against the mini fixture title; the gate itself must stay waiting.

### 51-74 shared gate groundwork (do before any crew starts)
- **exists**: VERIFIED: everything above works for Book 1 ids and modules only.
- **missing**: docs/book3/phase-NN.md files, docs/book3/pockets.json, Book 3 ledger files, multi-index ledgerCheck, book3 workflow, a decision on the engine type cap, reserved ProblemCodes, ADR numbering rule.
- **placeNewCode**: docs/book3/ (phase files, pockets.json, ledger/phase-NN.csv, pending-device.md, pending-live.md), .github/workflows/book3.yml.
- **editsToExisting**: LedgerCheckTask.kt with test, EngineApiTest cap with ADR, Problem.kt. Split BindingFile.kt, Selectors.kt, SoundsBinding.kt and World.kt first so crews have room to add hooks.
- **sharedTypes**: pockets.json entry, same keys as Books 1 and 2: {id, phase, title, tier: U|S, module, deps: [], files: [], tests: [SimpleClassName], checks: [{kind: JVM|SHOT|BUILD|SIM|DOC|DEV|LIVE, text}]}
- **dependsOn**: Agreement with the Book 2 lead, since P26.02 plans the same LedgerCheckTask change.


## risks

- No Gradle task has run in this environment: attempts ended in plugin resolution failure, Maven Central 429, then dl.google.com 403. Even :kernel:test fails because build-logic depends on AGP. Unless the host is allowed and JDK 17 plus SDK 37.2 are installed, Android code from 15 crews would be written uncompiled.
- The base is already red. Per docs the last full hosted gate failed 3 tasks, later focus runs failed detekt, accessibility, media screenshots and ledgerCheck, and the ledger audit I ran reports 67 issues. New failures will be hard to tell from old ones without a recorded baseline list.
- Book 2 is proposals only: seven planned modules (recorder, calls, stream, services core/net/play, media video) do not exist in the base. Book 3 code written against guessed Book 2 types will need rework.
- The engine public type cap is full at 90 of 90. Every phase that wants a public engine type fails EngineApiTest, and separate crews would each raise the number and conflict.
- mountCheck fails unwired library code, so additive crews either wire app code (conflicts) or fill the allow list, which weakens the check.
- Fifteen crews editing seams.sha256, modules.toml, API dumps, Problem.kt, compose-allow and PluginWiring would conflict constantly. Use one integrator and a short wiring list per pocket.
- The hosted gate has a 120 minute limit and runs everything. Fifteen crews pushing gate/** branches will queue; use per-module jobs.
- Phase 57 security claim: a key stored in the APK cannot hide an episode that also ships in the APK. 'Unreleased bytes never ship' must mean the bytes are absent, or the key arrives only at release.
- Signing keys: checkSecrets rejects private key blocks even in fixtures. Tests must generate keys at run time, and real keys must never pass through an agent session.
- Several proofs need people or phones: household players, cold players, panel completion, three device tiers. Agents must record waiting, pending-device or pending-live, never done.
- Screenshot goldens must be recorded on the pinned toolchain. Goldens cannot be recorded here today, so UI pockets will arrive without them and verifyShots will fail until a hosted run records them.
- The plan says Book 3 opens after the Phase 50 GO and that seven phases wait for story. Work started now is preparation; the owner should be told that plainly.

## mustKnow

- POCKET TEMPLATE (VERIFIED format, same in Books 1 and 2):
## P57.04 [U] :script:model: Plain title

Depends on: P57.03, P06.20

Files:
- `script/model/src/main/kotlin/studio/script/model/seal/X.kt`
- `script/model/src/test/kotlin/studio/script/model/XTest.kt`

One paragraph: outcome, rules, failure cases, limits.

Contract: (optional short kotlin block)

Done when:
- [JVM] XTest: concrete numbers and named failures
- [SHOT|BUILD|SIM|DOC|DEV|LIVE] measurable result
- PHASE FILE: '# Phase NN: Title', then bold Goal, After this phase, Exit gate (bullets), Owner, Reads, then exactly 25 pockets. Pocket 25 is the phase gate with report and ledger rows. Tier U = strongest effort, S = standard. Every pocket is mirrored in pockets.json, where tests are simple class names.
- Commit subject must be 'P57.04: title' or 'chore: text' (hook regex ^(P[0-9]{2,3}\.[0-9]{2}|chore): .+). One commit per pocket: the audit looks the pocket up by subject and needs exactly one match.
- LEDGER ROW: id,status,commit,date,checks,notes. commit is ':/^P57.04:' or a SHA. checks uses KIND#n=measured value separated by ; or |, for example JVM#1=XTest 12/12;DOC#1=file.md. A blocker needs docs/blockers/P57.04.md with what, why and two options.
- COMMANDS (not run here): ./gradlew :engine:test --tests 'studio.engine.LoaderTest' | ./gradlew :apps:files:testDebugUnitTest --tests '*.X' | ./gradlew :apps:files:recordShots --tests '*.X' | ./gradlew :build-logic:convention:test --tests LedgerCheckTaskTest | ./gradlew :engine:apiDump | ./gradlew compileTitles -Pstudio.titles=mini
- NO SDK NEEDED in principle (INFERRED, once AGP resolves): ktlintCheck, checkGenericity, checkPurity, checkSecrets, mountCheck, ledgerCheck, seamCheck, apiCheck, compileTitles, simTitles, checkBuildLogic and tests of the 7 pure modules. SDK NEEDED: detekt, checkModuleGraph, composeReportCheck, Android tests, screenshots, size and release checks.
- LOCAL ROUTE WITHOUT GOOGLE MAVEN (INFERRED, not run): a separate plain kotlin-jvm Gradle build outside the repository over kernel, script/model, script/compiler, script/cli, engine, sim and testkit. All their dependencies are on Maven Central; ktlint-cli and detekt-cli are there too. Only JDK 21 is installed; the toolchain asks for 17.
- PURE MODULES are :kernel, :script:model, :script:compiler, :script:cli, :engine, :sim, :testkit. Put logic there first; it is the only code crews can compile and test here today.
- GENERICITY TRAPS (list from my re-implementation of the task): 'radio' (Phase 65), 'judge' (Phase 70), 'answer.' at the end of a sentence even in a comment, 'starter', 'instagram', 'unlogged', and short Hindi words as identifiers: mat, par, ho, ji, ki, ka, ke, ko, na, se, tha, thi, bas, ek, kal, kab, tum, khata, talaash. RadioBurst passes; package a.radio.b fails. A scan of part of this list over the current source found zero hits.
- PACKAGE NAMES: release checks reject classes under a debug or gallery package and any path containing playtest. Phase 58 must not use a package called gallery, nor Phase 57 playtest.
- SECRETS REGEX (tested on samples): a name `secret` or `password` followed by an equals sign and a plain word fails, `null` and `key.encoded` included; a function call after the sign passes, and so does another name such as `sealKey`. Applies to tests, docs and fixtures too.
- FILES WITH NO ROOM (limit 300): ComparePlugin 300, ConversationSearch 300, NativeViewer 299, MessengerTimeline 299, TitleSound 299, Lowering 298, InstalledSurfaces 298, World 297, Lexicons 297, MessengerScreen 297, Selectors 296, BindingFile 295, WorldHash 295, SoundsBinding 294, HubScreen 294, SessionActor 293, EpisodeFiles 293.
- MagicNumber has no exceptions: 0, 1, -1 and 2 are flagged outside constants, tests included. Existing code uses names such as FIRST or ZERO and calls such as inc().
- User-visible text comes only from lexicon keys (LexKeys.kt is a frozen seam). Animation uses kit Motion, not spring or tween. No Dispatchers or runBlocking in src/main outside :app and :platform; inject them.
- explicitApi and warnings-as-errors are on in every module. Android libraries have BuildConfig disabled.
- Never put Book 3 rows in docs/ledger.csv: docs/book1/slice.toml count = 625, focus-e.yml and tools/ledger_audit.py all assert the Book 1 set.
- docs/laws.md has 12 laws. Book 2's laws 13 to 15 (story never waits for network, nothing leaves the phone without yes, real time serves story) are not in the base file yet; Phase 57 must follow 13 and 14 anyway.
- Current versions: EngineApi 1, PackFormat 1, SaveFormat 2 in Versions.kt, a frozen seam. A pack or save shape change needs a bump or an optional @IntroducedAt field plus a migration test.
- Author material under titles/*/builders is private. SpoilerScan blocks any normalised line of 24+ characters from it or from author notes inside packs. Do not copy it into code, docs, reports, commits or prompts.
- The repository skill .agents/skills/studio-lean/SKILL.md tells workers to read one pocket at a time, never open docs/ledger.csv or pockets.json whole, and leave a hand-over note of at most 40 lines in docs/hand/<letter>.md. No fact in this report came from stored memory.
