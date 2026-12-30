# Phase 60: A round of testers: six episodes, twelve strangers, and what became of every remark

**Goal.** On the day the final Episodes 4 to 6 lie in their folder, one command says whether the season can be given to strangers, one
makes the build, and one page says afterwards what happened to them, which phase of this plan it belongs to and whether the correction helped.

**After this phase.** The owner writes one small file for a round: which title, through which episode, for how many people, for how long. He
is told everything that still stands in the way at once, not one thing a day. The build holds the round and nothing else, and he gets a letter
for each person. A tester who stands in the middle of an episode when a corrected build arrives finishes the evening he began. A remark never
gets lost: it has a place, a phase, a state, and the person who made it reads what became of it. The writer sees beside a corrected line whether
fewer people are lost there than before.

**Exit gate**

- 10,000 robot seasons through the last episode of the round: zero stuck, every passage entered, or the passage is named (`SIM`, on the fixture; `STORY`)
- 10,000 more that put the phone down once in every episode end in the same world as those that did not
- A corrected build costs nobody his evening: a save from the middle of every episode of the old build goes on to its end in the new one
- From folder to checked build on the fixture with one command, with keys made and thrown away in the run; the finished file is searched, and holds no
  other title, no later episode and no line in clear
- Twelve outside testers finish Episode 1 and six of them Episode 6, or the reason is written down; no crash, no lost save (`LIVE`)

**Reads.** `CONTRACT.md` decisions 10 to 12 and section 8, `docs/release.md`, `docs/book3/phase-57.md`, laws 4, 8, 9 and 10.

**Stands on.** `Campaign`, `CarryMatrix`, `Coverage` (`:sim`); `restoreCurrent`, `CurrentEpisode` (`:engine`, UpdatePolicy.kt); `CrashGuard`, `AssetPackSource`
(`:platform`); from Phase 57 `PanelReport`, `PanelLine`, `PanelReply`, `GroupCounts`, `TitleCut`, `sealCommand`, `invitationText`.

**Gives.** `ThroughEpisode` (`:sim`, also for P69.11 and P75.03), `Round`, `Remark`, `PhaseOf` (`:panel`), the earlier edition of an episode in `PackSource`.

**What is robot and what is human.** A robot plays to find mistakes of ours. It never counts as a person: a panel file made by a program carries the
word `robot`, and the gate of a round leaves it out. Nobody in this repository invents a tester, a number of testers or a sentence of one.

**Where a round lives.** Outside every repository, in a folder of the owner. It holds codes, marks and people's sentences. The repository has the
machinery and a fixture round.

## P60.01 [U] :panel: A round is one small file

Files:
- `panel/src/main/kotlin/studio/panel/round/Round.kt`
- `panel/src/test/kotlin/studio/panel/round/RoundTest.kt`

`round.json`: its number, the title, the season, the last episode, the first and last day, the languages, how many people it is for, how many of them
should finish the first and the last episode, and the owner's yeses to placeholders (P60.09). Read strictly: an unknown name, a day before the first or
an episode zero is refused with the name of the field. A round after another one names it, and may not end earlier in the season than that one did.

Done when:
- [JVM] RoundTest: read and written again it is the same; ten broken files are refused, each with its field; round 2 that ends before round 1 is refused

## P60.02 [U] :sim: Seasons through episode N

Files:
- `sim/src/main/kotlin/studio/sim/ThroughEpisode.kt`
- `sim/src/test/kotlin/studio/sim/ThroughEpisodeTest.kt`

The campaign stops after an episode that is named. For each episode: how many seasons came in and out, where one stood still with the seed that plays
it again, which passages nobody entered, which answers nobody gave, and which of these only a later episode can open. A passage that is closed on purpose is
named and does not count. It says how many seasons it played, never "all".

Contract:
```kotlin
public class ThroughEpisode(title: String, public val through: Int, public val seasons: Int, public val episodes: List<EpisodeThrough>)
public data class EpisodeThrough(val episode: Int, val entered: Int, val ended: Int, val stuck: List<StuckSeason>, val unseen: List<LineSpan>, val unanswered: List<Int>)
```

Done when:
- [SIM] ThroughEpisodeTest: 10,000 seasons of the fixture through its second episode of three: zero stuck, nothing of the third counted, the time in the ledger row
- [JVM] a passage nobody can enter, an answer nobody can give and a place without a way out are each found and named by their lines; the same seed gives the same report

## P60.03 [U] :sim: The phone is put down in every episode

Depends on: P60.02

Files:
- `sim/src/main/kotlin/studio/sim/PutDown.kt`
- `sim/src/test/kotlin/studio/sim/PutDownTest.kt`

People do not play to the end of an evening. Each season is played twice with the same answers: once through, and once put down in every episode at a place the
seed chooses, saved to bytes, read back and played on, sometimes twice in a row and sometimes in the middle of a timed question. Both must end in the
same world and the same journal.

Done when:
- [SIM] 10,000 pairs on the fixture are equal; places are spread over questions, waits and proofs, with the numbers of each
- [JVM] PutDownTest: a save that forgets one meter is found with its seed and its line

## P60.04 [U] :sim: What a day changes in the days after

Depends on: P60.02

Files:
- `sim/src/main/kotlin/studio/sim/CarriedOver.kt`
- `sim/src/test/kotlin/studio/sim/CarriedOverTest.kt`

For everything an episode writes down (a flag, a meter, a pin, a bond): where it is read again inside the round, where only after it, and where never. A
player who plays six evenings should meet his first one again. So the list begins with the choices that change nothing any more inside this round, with their
lines, for the writer to look at. It is a list and not a failure: some choices are meant to be small.

Done when:
- [JVM] CarriedOverTest: read next day, read after the round, never read and overwritten before it was read are four different things

## P60.05 [S] :script:cli: `studioc sim --through`

Depends on: P60.02, P60.03, P60.04

Files:
- `script/cli/src/main/kotlin/studio/script/cli/SimCommand.kt`
- `script/cli/src/main/kotlin/studio/script/cli/round/ThroughReport.kt`
- `script/cli/src/test/kotlin/studio/script/cli/round/ThroughReportTest.kt`

`studioc sim <title> --through 6 --runs 10000` prints a page of at most forty lines and writes the same as `through.json` with the digest of what was played,
so that nobody can hold up a report of another build.

Done when:
- [JVM] ThroughReportTest: the page of the fixture; a report whose digest is another one is refused by P60.11; `--episode` and `--through` together are refused

## P60.06 [U] :script:cli: What a correction costs whoever stands in the middle

Files:
- `script/cli/src/main/kotlin/studio/script/cli/round/BuildStep.kt`
- `script/cli/src/test/kotlin/studio/script/cli/round/BuildStepTest.kt`

Two builds of one title side by side. For each episode: unchanged, only words changed, or built differently, and then what that means for a player who is in the
middle of it. Today such a player starts the episode again. Also what is gone although a save may hold it: a pin, a flag, a person, a picture.

Done when:
- [JVM] BuildStepTest: a corrected spelling costs nothing; a new answer is "built differently" and names the episode; a pin that a player may hold and the new build does not know is refused

## P60.07 [U] :engine: He finishes the evening he began

Depends on: P60.06

Files:
- `engine/src/main/kotlin/studio/engine/session/PackSource.kt`
- `engine/src/main/kotlin/studio/engine/session/Loader.kt`
- `engine/src/main/kotlin/studio/engine/session/PackCache.kt`
- `engine/src/test/kotlin/studio/engine/EarlierEditionTest.kt`

A save holds the fingerprint of the episode it was made in. When the build holds that edition too, the session goes on in it, to the end of the episode, and
the next one is the new one. When it does not, everything stays as today. He notices nothing, because there is nothing he could do about it. What he
carries on is read by the new episodes as before, so P60.06 stands guard over names that disappear.

Contract:
```kotlin
/** The episode as an earlier build had it, for a save that was made in it. Most sources have none. */
public suspend fun earlier(key: EpisodeKey, structure: String): EpisodePack? = null
```

Done when:
- [JVM] EarlierEditionTest: at every operation of an episode a save of the old build is opened in the new one, goes on at the same line with the same journal, ends in the
  same world, and the following episode is the new edition; without the old edition the episode starts again and says so; an old edition that is damaged is as good as none

## P60.08 [U] :script:cli :platform: A build carries the evenings that are still open

Depends on: P60.07

Files:
- `script/cli/src/main/kotlin/studio/script/cli/round/OpenEvenings.kt`
- `script/cli/src/test/kotlin/studio/script/cli/round/OpenEveningsTest.kt`
- `platform/src/main/kotlin/studio/platform/AssetPackSource.kt`
- `platform/src/test/kotlin/studio/platform/EarlierEditionSourceTest.kt`

`studioc round build --after <previous build>` takes over every episode that was built differently, as `earlier/1/s1/e02/<structure hash>.pack`, and what lay under
`earlier/1` before as `earlier/2`, sealed under the key of its own episode. Two builds back at most; it says what they weigh. The new title file must still know every name such an
episode uses (P60.06), so a picture or a person may leave the title one round later than the episode that shows it. A tester who has not opened anything for more than two builds starts his
episode again, and is told so in one sentence.

Done when:
- [JVM] OpenEveningsTest: unchanged episodes are not taken over; the fourth build no longer holds the first; an episode that names a picture the new title does not know stops the build; the size is said
- [JVM] EarlierEditionSourceTest: opened sealed and unsealed; a file in `earlier/` that the seal does not know is refused

## P60.09 [U] :panel :script:cli: A yes to each thing that is not the real one

Depends on: P60.01

Files:
- `panel/src/main/kotlin/studio/panel/round/StandIns.kt`
- `panel/src/test/kotlin/studio/panel/round/StandInsTest.kt`

Every picture, voice and clip of the round that is a placeholder, by episode, in the order in which a player meets them, each with the owner's yes or without. The
yes is given to one asset by its name and its digest. When the file changes, the yes is gone: he said it to what he saw. No yes to "all".

Done when:
- [JVM] StandInsTest: a yes counts for its file only; one for an asset that is no longer a placeholder is said to be done with; an asset after the round is not listed

## P60.10 [S] :script:cli: A language is whole or it is not there

Depends on: P60.01

Files:
- `script/cli/src/main/kotlin/studio/script/cli/round/RoundLanguages.kt`
- `script/cli/src/test/kotlin/studio/script/cli/round/RoundLanguagesTest.kt`

For each language of the round: how many lines of its episodes have words, and how many a second person has read. A language with a gap does not go to a stranger: it is
left out of the build and named on the page, instead of falling back to another one in the middle of a sentence. The language the story is written in is always there.

Done when:
- [JVM] RoundLanguagesTest: one missing line leaves the language out, with that line; a gap after the last episode of the round does not

## P60.11 [U] :script:cli: Everything that stands in the way, at once

Depends on: P60.05, P60.06, P60.09, P60.10

Files:
- `script/cli/src/main/kotlin/studio/script/cli/round/RoundCheck.kt`
- `script/cli/src/test/kotlin/studio/script/cli/round/RoundCheckTest.kt`

`studioc round check <round folder> <title folder>`: robots, corrections, placeholders, languages, later episodes, doors, days. Each line says who can clear it: the
owner, the writer, a translator, us. It never stops at the first. What was not run is "not run" and not "fine". Exit zero only when nothing is left.

Done when:
- [JVM] RoundCheckTest: a title with five faults gives five lines and four names; the same without them gives none and exit zero; without a robots' report it says so

## P60.12 [U] tools: From folder to build in one line

Depends on: P60.08, P60.11

Files:
- `tools/release/build-round.sh`
- `script/cli/src/main/kotlin/studio/script/cli/round/RoundCommand.kt`
- `script/cli/src/test/kotlin/studio/script/cli/round/RoundCommandTest.kt`

`build-round.sh <round folder> <empty private folder>`: a clean checkout, check, cut, seal, app with this one title, search of the finished file, letters. It says what it is
doing in one line a step, and starts nothing when the check is red. No key on a command line, none in the output. `--rehearse` takes the fixture and keys of the moment, and
stamps the build with the word `rehearsal`, so that it can never be mistaken for a round.

Done when:
- [BUILD] the rehearsal here, from folder to a file that can be installed, with its minutes and its size in the ledger row
- [JVM] RoundCommandTest: no step runs after a red one; a folder inside a repository, a folder that is not empty and an unclean checkout are refused

## P60.13 [U] :script:cli: The finished file is opened and searched

Depends on: P60.12

Files:
- `script/cli/src/main/kotlin/studio/script/cli/round/RoundFile.kt`
- `script/cli/src/test/kotlin/studio/script/cli/round/RoundFileTest.kt`

Not the folder it was made from, but the file a stranger installs: one title, no episode after the round, no practice story, no line in clear, no name of a source file, the
statement signed by a key that this very app trusts, as many doors as the round has people, no permission that a story does not need. Another person's build can be checked too.

Done when:
- [JVM] RoundFileTest: nine files with one thing wrong each are refused with that thing; the good one is not

## P60.14 [S] :script:cli: A letter for each door

Depends on: P60.12

Files:
- `script/cli/src/main/kotlin/studio/script/cli/round/RoundLetters.kt`
- `script/cli/src/test/kotlin/studio/script/cli/round/RoundLettersTest.kt`

One text a door, in the language of that person, ready to be pasted into a message: what this is, the code, until when, that nothing is sent by itself, how to say "this lost me", how
to leave. From the second round on: what was changed since. The owner's list says which letter is whose, by the short sign he chose, and warns when one lies there without a sign.

Done when:
- [JVM] RoundLettersTest: twelve doors, twelve letters, each code in exactly one of them; the door finds the code in the whole letter in three languages; no letter names another person

## P60.15 [S] docs: What the owner does himself

Files:
- `docs/book3/round-store.md`

One page: the closed track, the list of invited addresses, twelve people for fourteen days, what the store asks for and what we answer (no data leaves the phone), the order of the steps
with the minutes each takes, and what to do when somebody passes his code on. It says which steps are the owner's alone: his account, his key, his invitations.

Done when:
- [DOC] walked by somebody who did not write it, with the rehearsal build, as far as the store's door; the rest is `LIVE`

## P60.16 [U] :panel :app: What broke, and where

Depends on: P57.11, P57.23

Files:
- `panel/src/main/kotlin/studio/panel/PanelRecord.kt`
- `panel/src/test/kotlin/studio/panel/BrokenTest.kt`
- `app/src/main/kotlin/studio/app/book3/PanelHost.kt`
- `app/src/test/kotlin/studio/app/book3/PanelScreensTest.kt`

When the app fell over, or an episode had to start again, or a save came back from its copy, that stands on the player's page with the line and the day, and nothing else: no message of the program,
no name of a phone, no trace. Those are often the only sentences a tester never writes. Only with his yes to the counts, and he can read it like the rest.

Done when:
- [JVM] BrokenTest: three kinds, each once for one event, also after two starts; a file of Phase 57 without them is still read
- [JVM] PanelScreensTest: a crash with a sentence of the story in its message leaves the line and not the sentence

## P60.17 [U] :panel: Which phase a place belongs to

Files:
- `panel/src/main/kotlin/studio/panel/round/PhaseOf.kt`
- `panel/src/test/kotlin/studio/panel/round/PhaseOfTest.kt`

A remark is about a place, and the place knows what was on the screen: a chat, a proof, a tool, a call, a room. A table of the plan's phases says who built that. So every remark proposes
its phase by itself, and the person who reads it says yes or takes another. Words that nobody understood are the writer's, whatever tool stood beside them.

Contract:
```kotlin
public data class PhaseOf(val phase: Int, val by: Hands)   // the plan's number, and whether the words or the building are to be changed
public enum class Hands { WRITER, BUILDER, BOTH }
```

Done when:
- [JVM] PhaseOfTest: every kind of question and every tool of the registry has a phase that stands in the plan; a kind nobody entered makes the test red; "who is that" goes to the writer

## P60.18 [U] :panel: A remark, and what became of it

Depends on: P60.17

Files:
- `panel/src/main/kotlin/studio/panel/round/Remark.kt`
- `panel/src/test/kotlin/studio/panel/round/RemarkTest.kt`

`remarks.jsonl`, only ever added to: the place, the phase, what it stands on (a count of at least five, or a sentence somebody ticked), and then its life: open, changed in round n, kept on purpose with the
reason, or not understood. A remark is closed by a sentence for the person who made it, and that sentence is what he reads in the next build (P57.14). "Kept on purpose" needs one as well: he should not
think that nobody heard him.

Done when:
- [JVM] RemarkTest: states in every order that makes sense and none that does not; closing without a sentence is refused; a remark that stands on fewer than five and on no ticked sentence cannot be made
- [JVM] the closed ones of a round are exactly the replies of the next build

## P60.19 [U] :panel: Did it help?

Depends on: P60.18

Files:
- `panel/src/main/kotlin/studio/panel/round/DidItHelp.kt`
- `panel/src/test/kotlin/studio/panel/round/DidItHelpTest.kt`

The same place in two builds: of those who came there before, how many it lost, and now. Only people who came there for the first time in the new build count, because whoever has seen the place knows
it. Under five on either side there is no number, and with twelve people the page says "too few to tell" far more often than "better". It never says "better" for a difference of one person.

Done when:
- [JVM] DidItHelpTest: 6 of 10 and then 1 of 9 is better; 3 of 10 and 2 of 9 is too few to tell; a person who plays the place a second time is not counted; a line that has moved in the script is found again

## P60.20 [U] :panel: The page of the round

Depends on: P60.18, P60.19

Files:
- `panel/src/main/kotlin/studio/panel/round/RoundPage.kt`
- `panel/src/test/kotlin/studio/panel/round/RoundPageTest.kt`

One local page without a script from elsewhere. First three sentences in words: how far people came, where most of them were lost, what broke. Then the phases of the plan that have an open remark, the
one that lost most people first; under each its places with the line of the script, what was said, its state, and whether the last correction helped. Then what was kept on purpose. A phase without a
remark is not listed as "good": nobody said anything about it.

Done when:
- [JVM] RoundPageTest: every remark is under exactly one phase; a page over four people holds no number; the file asks for nothing from outside; looked at in a browser, light and dark, at 360 px and wide

## P60.21 [U] :script:cli: The gate of a round

Depends on: P60.16, P60.20

Files:
- `script/cli/src/main/kotlin/studio/script/cli/round/RoundGate.kt`
- `script/cli/src/test/kotlin/studio/script/cli/round/RoundGateTest.kt`

`studioc round gate`: the lines of the exit gate, each `passed`, `not passed`, `waiting` or `not passed, and why` with the owner's written reason. Finished episodes, crashes and lost saves come from the panel's files; a
person who does not want to be counted is "one more, not counted" and never a failure. Files that a program made do not count. The seven days in which a person may still come back are waited for.

Done when:
- [JVM] RoundGateTest: 12 and 6 pass; 12 and 5 is not passed until the reason stands there; 11 files of 12 are waiting; a robot's file changes nothing; one crash is one line with its place

## P60.22 [STORY] Episodes 4 to 6 are a season

Depends on: P60.11

Taken in by the road of Phase 55, bound, the days joined, each held to the standard of Phase 56, every word in every language of the round. Waits for the final text.

Done when:
- [STORY] `studioc round check` on the real six episodes gives nothing that is ours or the writer's

## P60.23 [LIVE] Twelve strangers, fourteen days

Depends on: P60.13, P60.15, P60.21, P60.22

People, their own phones, the store's closed track. Nobody here plays them. Waits for the owner's invitations.

Done when:
- [LIVE] `studioc round gate` on their files says passed, or not passed with the reason

## P60.24 [U] The walk

Files:
- `app/src/test/kotlin/studio/app/book3/RoundWalkTest.kt`
- `docs/book3/phase-60-walk.md`

Somebody who built none of it goes the whole way on the fixture: writes a round, clears what stands in the way, makes the build, comes in with a letter, plays half an evening, says "this lost me", gets a corrected
build in the middle of the episode, finishes the evening he began, reads the answer, and finds his remark on the page under its phase. `docs/book3/phase-60-walk.md`: what he saw, step by step, and what he stumbled over.

Done when:
- [JVM] RoundWalkTest (`app/src/test/kotlin/studio/app/book3/RoundWalkTest.kt`): the walk through the real screens is green
- [DOC] every stumble is mended or stands in the report

## P60.25 [S] The gate and the report

Every check once more on the joined tree, then `docs/book3/phase-60-report.md`: what is there, the measured numbers, what waits and for whom.

Done when:
- [BUILD] the checks of all pockets that are not `STORY`, `LIVE` or `DEV` ran in one go; the page holds no number that no run gave
