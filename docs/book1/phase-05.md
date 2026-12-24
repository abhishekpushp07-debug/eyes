# Phase 05: Script compiler II: meaning, instructions and story checks

**Goal.** Give every parsed line a precise meaning the engine can execute: system lines become typed events, outcomes become sequences of messages and narration, choices get a way to be shown and a rule for wrong answers, and the whole episode becomes one flat list of instructions. Then re-run, in Kotlin, the story checks the owner already trusts.

**After this phase.** Each Tareekh episode compiles to an instruction list with zero errors. The inferred meaning matches the shipped reference tables exactly: 131 events (72 typed in 29 kinds, 59 narration), 407 outcome segments, 90 choices (29 reply, 26 card, 14 proof, 21 tool; 56 commit, 21 retry, 13 patience). The owner's 149 script checks all pass when run by the compiler.

**Exit gate**

- Event classification equals `events.tsv` for 131 of 131 lines
- Outcome segmentation equals `beats.tsv`
- Presentation, resolve mode and say mode equal `choices.tsv` for 90 of 90 choices
- All checks that `check.py` runs on Episodes 1 to 6 are reproduced and pass
- The instruction verifier accepts every compiled episode of Tareekh and mini

**Reads.** Part 7.5 (events), 7.6 (beats), 7.7 (choices), 7.8 (branches), Part 4.5 (instruction set)

## P05.01 [U] :script:compiler: Event grammar: ordered patterns, title extensions

Depends on: P04.13, P03.09

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/sem/EventGrammar.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/EventGrammarTest.kt`

A system line (`* ...`) is classified by an ordered list of named regular expressions; the first match wins, and a line that matches nothing is narration. Before matching, an optional `HH:MM · ` prefix is removed and kept as the event's time. The list is built as: title card-series patterns, then title event patterns from the manifest, then the engine defaults of Part 7.5 with the placeholders `{ledger}`, `{recorder}` and `{externalApps}` filled from the title's app labels. `EventGrammar.classify(text)` returns `EventDef(kind, fields, clock)` where `fields` are the named groups. Kinds are strings from an open set; the engine's own kinds are constants in `EventKinds`. Patterns are compiled once per title.

Contract:
```kotlin
class EventGrammar(title: TitleManifest) { fun classify(text: String): EventDef }; data class EventDef(val kind: String, val fields: Map<String, String>, val clock: StoryClock?)
```

Done when:
- [JVM] EventGrammarTest: a title pattern beats a default one; `21:00 · Reminder · "Tablet"` yields kind `reminder`, field `label=Tablet`, clock 21:00; an unmatched line yields `narration` with the full text

## P05.02 [U] :script:compiler: The default grammar, proved on every real event

Depends on: P05.01

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/sem/DefaultGrammar.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/DefaultGrammarTest.kt`
- `titles/_fixtures/golden/tareekh/events.tsv`

Implement the 29 default kinds exactly as tabulated in Part 7.5 (typing start and stop; presence seen and online; group created, joined, added, removed, left; message deleted, private, media, delayed; call missed, dialing, ended; reminder; draft deleted; ride shared and update; ledger open and synced; permission request; recorder on and off; app notice; banners; email; location). The actor and target of the group patterns must not contain sentence punctuation, so that a narration sentence containing the word "added" is not mistaken for a membership change. `events.tsv` ships with this book: every one of the 131 system lines of Episodes 1 to 6 with its expected kind, produced by the reference implementation in `tools/reference/ref_semantics.py`.

Done when:
- [JVM] DefaultGrammarTest classifies 131 of 131 lines as in `events.tsv`: 72 typed across 29 kinds (including the 7 rule cards from the title's card series) and 59 narration
- [JVM] `Instagram · kunalsethi added to his story` is `app.notice`, not `group.added`

## P05.03 [S] :script:compiler: Narration and places

Depends on: P05.02, P02.08

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/sem/Narration.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/NarrationTest.kt`

A narration line is what happens off the phone and is shown as a short sequence of beats. Split its text with `Split.outsideQuotes`; each part is one beat; quoted speech inside a beat stays inside it. A `location` event (`You are at <place> · ...`) opens a scene: the place name is slugged into a `PlaceId` and registered once per title with its display name, and the rest of the line becomes the scene's first narration beats. The place registry is what later lets a title attach a sound bed, a backdrop image or a 3D scene to a place without touching scripts.

Done when:
- [JVM] NarrationTest splits the 59 narration events of Episodes 1 to 6 into 160 beats in total and registers the 7 locations (Juhu sangeet, Dadar mandir, Crime Branch Unit 9, Mahim Causeway, Hormuz Mansion, The Loom Shed, Papdy church) with stable ids

## P05.04 [U] :script:compiler: Outcome segments: who says what after a choice

Depends on: P05.03, P04.15

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/sem/Beats.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/BeatsTest.kt`
- `titles/_fixtures/golden/tareekh/beats.tsv`

An option's outcome is split into beats, and each beat into segments, by the six ordered forms of Part 7.6. (1) `Alias: "text"` with an optional unquoted tail is a message from that contact (or from the player when the alias is `You`) followed by narration. (2) A bare `"text"` with optional tail is another message from the same speaker as the previous message of this outcome. (3) An unquoted lead that ends a sentence, then `Alias: "text"`, is narration followed by a message. (4) A lead containing the word `later`, then a quote, is a delayed message from the previous speaker. (5) A line matching one of the beat-level system kinds (typing, presence, ride) is that event. (6) Anything else is narration, with any quotes left inside. If the alias in form 1 or 3 is not allowed to speak in the current context (not this chat's contact, and the context is not a group), the whole beat is narration and is listed for review: it is either face-to-face speech or a reply that belongs in another chat.

Done when:
- [JVM] BeatsTest reproduces `beats.tsv` exactly: 173 messages, 23 continuations, 6 delayed, 22 player lines, 11 system, 158 narration, 14 foreign-speaker narrations (407 segments from 254 outcomes)
- [JVM] `Ratan Bhatia: "Nahi. Yash mujhse kuch nahi chhupata tha." He has said it now.` yields one message and one narration

## P05.05 [S] :script:compiler: Delay hints from the writer's words

Depends on: P05.04

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/sem/DelayHints.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/DelayHintsTest.kt`

Writers mark time passing in plain words, and pacing should honour it. Recognise: a delayed-message lead (`A minute later`, `Twenty minutes later she sends it`), a narration beat that is only a statement of passing time (`Four minutes pass.`, `Nothing for a long minute.`, `Nobody types for a full minute.`), and a count of seconds or minutes in digits. Convert to `DelayHint(storyMinutes)` using number words one to sixty; an unrecognised amount defaults to one minute. The word lists live in the engine lexicon under `pacing.*` so another language can supply its own. Hints never change story time shown on messages; they only tell the director to hold.

Done when:
- [JVM] DelayHintsTest reads 1, 20, 4 and 1 minutes from the four examples above and returns null for `Later she will regret it.`

## P05.06 [U] :script:compiler: How a choice is presented

Depends on: P05.04, P03.08

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/sem/Present.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/PresentTest.kt`

Decide the presentation of each choice with no hints from bindings (Part 7.7a). In order: any option that requires a pin makes it `PROOF`; a prompt that starts with one of the title's tool keywords followed by space, middle dot, space makes it `TOOL(kind)`; a choice in an app or scene context is `CARD`; in a thread it is `REPLY` when the prompt is one of the title's `replyPrompts` (Tareekh: `Reply`, `Answer.`) or when every label reads as something said (next pocket), and otherwise `CARD`. `CARD` is the universal fallback the game can always show: the prompt and the options as a decision sheet. This inference is what makes an unbound episode playable.

Done when:
- [JVM] PresentTest matches the `present` column of `choices.tsv` for all 90 choices: 14 proof, 21 tool (7 clock, 3 compare, 8 search, 3 cross), 29 reply, 26 card

## P05.07 [U] :script:compiler: Whether a label is spoken

Depends on: P05.06

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/sem/SayMode.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/SayModeTest.kt`

When the player picks an option, the label may be a line the player sends (`Bolo. Kaun tha?`), a quoted line inside an instruction (`Pehle poochho: "August 2026 mein ..."`, where only the quoted part is sent), or an action that is never sent (`Open "Yash Bhatia".`, `Say nothing.`). `SayMode` is `Quoted(text)` when the label contains a colon followed by a double-quoted segment; `Label` when the choice is a `REPLY`, or is a `CARD` in a thread and the label scores as said; `None` otherwise. A label scores as said when it contains more of the title's `saidWords` than `actionWords` after `Fold.tokens`. The word lists for Tareekh ship as a fixture and are copied into its `title.toml` in P03.13. This is a guess by design; the review report of P05.24 lists every guess for the writer to confirm or override in bindings.

Done when:
- [JVM] SayModeTest matches the `say` column of `choices.tsv` for all 254 options: 168 none, 83 label, 3 quoted

## P05.08 [U] :script:compiler: What a wrong answer does

Depends on: P05.06

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/sem/ResolveMode.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/ResolveModeTest.kt`
- `titles/_fixtures/golden/tareekh/choices.tsv`

The scripts do not say whether a misstep is final. The rule (Part 7.7b) reads it from how the story is written. A `PROOF` choice is `PATIENCE`: the player may show pins until the contact's patience runs out, and may walk away; except when an option that is not the right pin (a near miss or a wrong pin) sets a real flag, which means the story records what was shown: then it is `COMMIT`, the first listed pin shown settles it, and it cannot be set aside. Any other choice is `COMMIT` when every option is a legitimate alternative (no option marked wrong), or when some option that is not wrong sets a real flag (the story records which way the player went and handles both). Otherwise it is `RETRY`: a wrong pick plays its outcome, applies its own flags (for example a penalty flag), and the question stays open until a right option is picked. Meter tokens do not count as real flags for this rule. With these rules a flag-level simulation of 4,000 random seasons ends Episode 5 with exactly one of its three ending flags every time, as the owner's own measurement requires; with a simpler rule it does not.

Done when:
- [JVM] ResolveModeTest matches `choices.tsv`: 56 commit, 21 retry, 13 patience
- [JVM] the console COMPARE of Episode 1 is commit (the right option sets RIG and the story branches on it), the first JIRAH of Episode 3 is retry (only wrong options set a flag), and the last proof of Episode 5 is commit (its near-miss and wrong pins set a flag)

## P05.09 [U] :script:compiler: Where a proof is aimed

Depends on: P05.04

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/sem/ProofAnchor.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/ProofAnchorTest.kt`

A proof prompt names the line to swipe on. If the prompt contains a quoted fragment (`Swipe on Meera's "Abhi tak nahi maange." and attach a pin.`), the anchor is `ByText(thread, foldedFragment)`: at run time the latest delivered message in that thread whose folded text contains the fragment. If it has no quote (`Swipe on his answer and attach a pin.`), the anchor is `LastFromContact(thread)`: the latest message not sent by the player. At compile time, verify that a candidate can exist: a main-path message or an outcome message of an earlier choice in the same thread contains the fragment; otherwise `SEMANTIC_PROOF_ANCHOR_MISSING`. One real anchor (`Yash mujhse kuch nahi chhupata tha`) lives only inside an outcome of the previous choice, so outcomes must be searched.

Contract:
```kotlin
sealed interface Anchor { data class ByText(val thread: ThreadId, val fragment: String) : Anchor; data class LastFromContact(val thread: ThreadId) : Anchor }
```

Done when:
- [JVM] ProofAnchorTest resolves all 14 proof prompts of Episodes 1 to 6: 4 by text (one found only in an outcome) and 10 by last message, 0 missing

## P05.10 [S] :script:compiler: Effects of an option

Depends on: P04.21, P05.08

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/sem/Effects.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/EffectsTest.kt`

Collect what picking an option changes: the flags it sets, the meter deltas from meter tokens, and the pins it requires. Order is the order written. An option may set several flags. A flag set by an option marked wrong inside a `RETRY` choice is applied each time that option is tried (it is how the story counts slowness), but setting a flag that is already set changes nothing. No effect may be attached to a `PARTIAL` proof result except meter deltas: a near miss must leave the story where it was, as the script legend promises.

Done when:
- [JVM] EffectsTest extracts `{RIG}`, `{M-}` and `{VERB}` cases from real options; a fixture with a real flag on a near-miss option yields `SEMANTIC_PARTIAL_HAS_FLAG`

## P05.11 [U] :script:model: Instruction set: ops, bodies, contexts

Depends on: P03.24

Files:
- `script/model/src/main/kotlin/studio/script/model/ir/Op.kt`
- `script/model/src/main/kotlin/studio/script/model/ir/Body.kt`
- `script/model/src/test/kotlin/studio/script/model/OpSerialTest.kt`

Define the small, closed instruction set every episode compiles to (Part 4.5). `Op` is a serializable sealed interface: `Enter(context)`, `Say(from, body, at, meta)`, `Sys(event, at)`, `Narrate(beats, at)`, `Scene(place, beats, at)`, `Grant(pin, mode)`, `Ask(interaction)`, `Page(page)`, `Lock(text, endsEpisode, at)`, `Hold(storyMinutes)`, `Jump(to)`, `JumpUnless(expr, to)`. `Body` is `Text`, `Media(kind, count, seconds, caption, transcript, assets)`, `Forward(what)` or `Doc(name, asset)`. `Say.meta` carries the forwarded label and delayed-typing time. Twelve ops and four bodies are the whole language; a new mechanic should be expressed through `Sys` kinds, interactions and plugins before anyone adds an op.

Contract:
```kotlin
@Serializable sealed interface Op { @Serializable data class Say(val from: ContactId, val body: Body, val at: StoryInstant? = null, val meta: SayMeta = SayMeta()) : Op; ... }
```

Done when:
- [JVM] OpSerialTest round-trips one instance of every op and body through `CanonicalJson`; the test fails to compile if a new member is added without a case (exhaustive `when`)

## P05.12 [U] :script:model: Interactions, options, targets, pages, the episode pack

Depends on: P05.11

Files:
- `script/model/src/main/kotlin/studio/script/model/ir/Interaction.kt`
- `script/model/src/main/kotlin/studio/script/model/ir/Target.kt`
- `script/model/src/main/kotlin/studio/script/model/ir/Page.kt`
- `script/model/src/main/kotlin/studio/script/model/ir/EpisodePack.kt`
- `script/model/src/test/kotlin/studio/script/model/PackSerialTest.kt`

Complete the compiled form. `InteractionDef(present, tool, resolve, prompt, anchor, options, closesAt)`; `OptionDef(label, say, result, pins, targets, flags, meters, outcome: List<Op>)`. `Target` is what a player can point at to answer: `Pick(index)`, `Message(thread, fragment)`, `Pin(id)`, `Hotspot(asset, region)`, `Time(from, to)`, `File(id)`, `Thread(id)`, `App(id)`, `Text(folded)`, `Sequence(items)`. `PageDef(lines, bank)` with each line a list of text parts and blanks. `EpisodePack(header, ops, interactions, pages, pins, places, assets)` where `PackHeader` holds title, season, episode number, name, date, logline, format version, engine API and content hash. Everything is immutable and serializable; indexes into lists are plain integers validated by P05.18.

Done when:
- [JVM] PackSerialTest round-trips a hand-built pack with two interactions, one page and every target kind; decoding a pack with an unknown `present` value fails with `PACK_UNKNOWN_ENUM`, not an exception

## P05.13 [U] :script:compiler: Lowering I: the main line

Depends on: P05.12, P04.19, P04.23

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/lower/Lowering.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/LoweringTest.kt`

Walk the resolved items of one episode in file order and emit ops. Emit `Enter` whenever the context of the next emitted item differs from the last emitted context (so an `@` followed by nothing visible emits nothing). Messages become `Say` with their body from the media stage; typed events become `Sys`; narration events become `Narrate`; location events become `Scene`; pins become `Grant(AUTO)`; a choice becomes `Ask(index)` after its `InteractionDef` is appended; consecutive ledger lines become one `Page`; a notification becomes `Lock`. Notes emit nothing. Each op records the source line in a side table (`OpSourceMap`) kept beside the pack for diagnostics and never packaged in release.

Done when:
- [JVM] LoweringTest lowers the first 60 lines of Episode 1 and matches a committed golden listing of ops (kinds and indexes only, no story text in the golden)
- [JVM] no `Note` text appears in any emitted op for the mini title

## P05.14 [U] :script:compiler: Lowering II: branches become jumps

Depends on: P05.13, P04.22

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/lower/Branches.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/BranchesTest.kt`

A branch block `% IF expr ... % END` lowers to `JumpUnless(expr, afterBlock)` followed by the block's ops. Jump targets are op indexes resolved in a second pass. Context is re-established after a block: if the block changed context and the following item was written under a different one, emit `Enter` for it, so the engine never guesses the context from which branch ran. A jump may not land inside another block or inside an outcome. Because blocks never nest in this language, no stack is needed at run time.

Done when:
- [JVM] BranchesTest lowers the three consecutive blocks at Episode 1 lines 229 to 255 (`RIG`, `WHY`, `RIG-WHY`) and proves by direct execution over the eight flag combinations that exactly the expected items are reached each time

## P05.15 [U] :script:compiler: Lowering III: outcomes and the player's line

Depends on: P05.13, P05.07, P05.05

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/lower/Outcomes.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/OutcomesTest.kt`

Lower each option's outcome segments to a short op list stored in the option: messages to `Say` (continuations and delayed lines resolved to their speaker), player lines to `Say(from = me)`, narration to `Narrate`, beat-level system lines to `Sys`, delay hints to `Hold`. When the option's `SayMode` is `Label` or `Quoted`, put a `Say(from = me)` with that text first, so that the player's own bubble appears before the reply. Outcomes run in the context of the choice. Messages inside outcomes have no clock time of their own: they take the story instant of the choice. An outcome may not contain `Ask`, `Page`, `Lock` or jumps.

Done when:
- [JVM] OutcomesTest: the outcome of `Pehle poochho: "August 2026 mein Yash ne tumse kisi ajeeb message ka zikr kiya tha?"` lowers to a player bubble with only the quoted text, then Ratan's message, then one narration
- [JVM] every lowered outcome of Episodes 1 to 6 contains only `Say`, `Narrate`, `Sys`, `Hold`

## P05.16 [S] :script:compiler: Ledger pages

Depends on: P05.13, P02.07

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/lower/LedgerPages.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/LedgerPagesTest.kt`

Consecutive `K |` lines form one day page. Each line becomes text parts and blanks; a blank's answer is the bracket content. The page's word bank is the set of all answers on the page, plus the title's `unknownToken` if not already present, plus distractors: for each answer, up to two other values of the same sort (a contact first name for a name, a time for a time, a place for a place, a number for a number) drawn from the same episode's cast, clock times and places with a seeded `Rng` forked by episode and page, so the bank is identical on every build. Sort is detected by simple patterns (time, number) and by lookup in the cast and place registries; anything else gets distractors from the page's other answers. Bindings may replace a bank outright (P06.03).

Done when:
- [JVM] LedgerPagesTest builds 5 pages from the 14 ledger lines of Episodes 1 to 6 (Episode 2 has none); every answer is in its bank; `nahi pata` is in every Tareekh bank; two builds give identical banks

## P05.17 [S] :script:compiler: Cards and episode endings

Depends on: P05.13

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/lower/Endings.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/EndingsTest.kt`

A card-series event (`Jay ka niyam 3 · "Kaagaz ke peeche dekho."` for Tareekh) lowers to `Sys(kind = card, series, n, text)`; card numbers within a series must be unique across the season and are reported if they skip. The last item of an episode must be a notification: it lowers to `Lock(endsEpisode = true)`. A notification elsewhere is a mid-episode lock-screen beat with `endsEpisode = false`. An episode that does not end on a notification is `SEMANTIC_EPISODE_NO_ENDING`, because the lock-screen line is the cliffhanger the next episode depends on.

Done when:
- [JVM] EndingsTest finds 7 cards numbered 1 to 7 in Episodes 1 to 6 and exactly one ending `Lock` per episode; a fixture episode ending on a message yields the problem

## P05.18 [U] :script:compiler: Instruction verifier

Depends on: P05.14, P05.15, P05.16, P05.17

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/lower/IrVerifier.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/IrVerifierTest.kt`

Check every compiled pack before it is emitted, and again when the app loads it (the verifier therefore has a twin entry point in `:script:model`). Invariants: jump targets are within range and never inside an outcome; every `Ask` and `Page` index exists and is referenced exactly once; every `Grant` names a registered pin and no pin is granted twice on any single path (checked per branch block); every option's pins exist; outcomes contain only allowed ops; the op list ends with the ending `Lock`; every `Say` sender is in the cast; the first visible op is preceded by an `Enter`. Violations are compiler bugs, reported as `PACK_INVARIANT` with the invariant's name.

Done when:
- [JVM] IrVerifierTest accepts all compiled episodes of Tareekh and mini and rejects eight hand-broken packs, one per invariant, each with the right invariant name

## P05.19 [U] :script:compiler: Structure checks every title gets

Depends on: P05.18

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/check/StructureChecks.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/StructureChecksTest.kt`

Port the generic half of the owner's `check.py` as rules that apply to any title: no unparsed lines; episodes numbered from 1 without a gap; each episode has a hook line of at least eight words (warning); ends on a lock-screen notification; every proof moment gives the player at least two options (a way to be wrong); every pin is on the phone before it is needed; every branch flag is set by some choice; the clock runs forward on the main path. Each rule is a small object with an id, a severity and a function from `SeasonTree` to problems, registered in one list, so the report can print PASS or FAIL per rule and per episode exactly as the owner's script does.

Done when:
- [JVM] StructureChecksTest: all structure rules pass on Episodes 1 to 6; six small fixtures each break one rule and fail only that rule

## P05.20 [S] :script:compiler: Title rules as data

Depends on: P05.19

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/check/TitleRules.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/TitleRulesTest.kt`
- `titles/tareekh/rules.toml`

Some checks belong to one story and must not live in Kotlin. `rules.toml` supports five rule types: `require-message` (speaker and time, every episode, with exceptions), `require-text` (a literal that must appear in the raw script of every episode, with exceptions), `min-per-episode` (minimum count of proof moments, of ledger pages), `min-average` (tool prompts per episode across the season) and `count-cards` (expected number of cards after N episodes). Write Tareekh's file from `check.py`: the judge's 06:00 message every episode except 3; the 21.00 tablet reminder every episode except 2; at least two proof moments per episode; a ledger page every episode except 2; tool prompts at least three per episode on average; seven rule cards after six episodes.

Done when:
- [JVM] TitleRulesTest runs Tareekh's rules and every one passes; removing the reminder line from a copied episode makes exactly that rule fail with the episode number

## P05.21 [S] :script:compiler: The clue ledger

Depends on: P05.20

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/check/ClueLedger.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/ClueLedgerTest.kt`
- `titles/tareekh/builders/clues.toml`

A mystery depends on clues being where the plan says they are. `clues.toml` lists entries of episode number, exact text fragment and a short label; the check asserts each fragment occurs in that episode's raw script. Port the 41 entries of the owner's `check.py` ledger unchanged. The file lives under `builders/` because its labels are spoilers; the check reads it from there, reports only the entry number and episode on failure, and never prints the label or the fragment in any report that leaves the build machine.

Done when:
- [JVM] ClueLedgerTest: 41 of 41 entries found on Episodes 1 to 6; a failing entry is reported as "clue 17: not found in episode 4" with no fragment text

## P05.22 [S] :script:compiler: Character guards

Depends on: P05.21

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/check/Guards.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/GuardsTest.kt`
- `titles/tareekh/builders/guards.toml`

Writers sometimes need a promise about a character to hold across episodes, checked by machine. A guard names a character and a range of episodes and asserts one of: the name appears at least once in player-visible lines; a given set of speakers never mentions the name; no tool prompt mentions the name; the character's own messages never match a word list; none of several literal phrases occurs. Port the five checks per episode that `check.py` applies to one character in Episodes 4, 5 and 6 into `guards.toml` under `builders/`, with the same word lists. The Kotlin code knows only the five guard types.

Done when:
- [JVM] GuardsTest: all 15 guard checks (5 types over 3 episodes) pass on the real scripts; a fixture line that breaks the "never asks" list fails that guard only

## P05.23 [U] :script:compiler: Check report and parity with the owner's 149

Depends on: P05.22

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/CheckReport.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/CheckParityTest.kt`
- `titles/_fixtures/golden/tareekh/check-output.txt`

Produce `build/reports/titles/<id>/checks.md` and a machine-readable `checks.json`: one line per rule and episode with PASS or FAIL. The shipped `check-output.txt` is the output of the owner's own `check.py` on Episodes 1 to 6: 149 PASS lines and 0 FAIL. The parity test maps every PASS line of that file to a rule result of the compiler and asserts each one passes; a PASS line with no counterpart fails the test and names the line, so no owner check is silently dropped. The compiler may run more checks than the owner's script; it may not run fewer.

Done when:
- [JVM] CheckParityTest maps 149 of 149 owner checks to compiler results, all passing
- [SIM] `checks.md` generated for Tareekh; total rule results and failures recorded in the ledger

## P05.24 [S] :script:compiler: The review sheet for the writer

Depends on: P05.08, P05.07, P05.04

Files:
- `script/compiler/src/main/kotlin/studio/script/compiler/report/ReviewSheet.kt`
- `script/compiler/src/test/kotlin/studio/script/compiler/ReviewSheetTest.kt`
- `docs/review-sheet.md`

Everything the compiler guessed must be visible to the person who can correct it. Write `build/reports/titles/<id>/review.csv` with one row per choice: episode, line, context, inferred presentation, resolve mode, each option's say mode; and a second sheet `beats-review.csv` listing every outcome beat kept as narration because its speaker cannot speak in that context (14 in Episodes 1 to 6). Rows contain line numbers and the first six words of the prompt only. The writer confirms or overrides each row through bindings in Phase 06; the sheet shows which rows are already overridden.

Done when:
- [JVM] ReviewSheetTest: 90 choice rows and 14 foreign-speaker rows for Tareekh; no cell is longer than 60 characters
- [DOC] `docs/review-sheet.md` explains each column in one line

## P05.25 [S] :script:compiler: Phase 05 gate

Depends on: P05.23, P05.24

Files:
- `docs/book1/phase-05-report.md`
- `docs/ledger.csv`

Report the parity tables beside their expected values from Part 7.9: events by kind, outcome segments by kind, presentation, resolve and say counts, structure rules, title rules, clue ledger, guards and the 149-check mapping. Report compile time for the whole season and the number of ops, interactions and pages per episode. Any mismatch with the shipped reference tables is a blocker to be written up, not adjusted away: either the reference implementation or the Kotlin one is wrong, and the difference must be understood before Phase 06 builds on it.

Done when:
- [BUILD] `gate` green
- [JVM] compiling Tareekh season 1 through Check takes under 400 ms median on the JVM, measured value recorded
- [DOC] report shows every reference count matched
