# Phase 57: The private panel: sealed builds, marked testers, play that teaches

**Goal.** From here on strangers hold the story. A build goes to invited players sealed, signed and marked, and holds no episode
that is not released. With a player's yes the writer sees, line by line, where they stopped and what defeated them. And a player
who is lost can say so with one tap, and finds an answer to it in the next build.

**After this phase.** The owner invites a person: he gets sixteen characters to pass on. The build opens with them and with nothing
else, needs no network for it, and carries that person's mark. An episode that is not released is not in the build at all. "This
lost me" is one tap in the status bar of every screen, never in the way of the story. After an episode, not on top of its last
line, come three short questions. The player can look at everything that was written down about his play, save it, and leave. The
writer opens one local page: counts over players, never over fewer than five, and beside each line what was said there.

**Exit gate**

- A script scans the installed files and finds no line of an unplayed episode in clear, and no byte of an unreleased one
- Ten seeded tamperings are all refused before play
- A seeded leak is traced to its tester four ways: by the build, by a picture of the screen, by an invitation code, by a panel file
- The stops of three household players stand on the writer's page within a minute of reading their files (people: `pending-live`)
- A rotated key is accepted, the retired one refused, rehearsed end to end with keys made and thrown away in the run
- Goldens match; the tap costs no frame on a phone (`pending-device`)

**Reads.** `CONTRACT.md` decisions 10 to 12 and 14, `docs/security.md`, `docs/release.md`, law 9, law 10.

**Stands on.** `PackIndex`, `AssetPackSource` (`:platform`); `PackReader`, `TitlePack`, `CanonicalJson` (`:script:model`); `Emitter`'s
folder layout (P05.18); `scan-bundle` (P25); the debug play log of P23 (`PlaytestLog`), whose rules for a prompt, a miss and a hint
are taken over; `SessionState` (`:engine`).

**Gives** (frozen once published, package `studio.script.model.seal`): `BuildMark`, `SealedPack`, `PackSignature`, `TrustedKeys`,
`SealStatement`, `KeyRing`, `Invitation`. Package `studio.panel`: `GroupCounts` (counts over players), `PanelYes`, `PanelRecord`.

**The idea in one paragraph.** The invitation is the key. Every episode file and every asset is sealed with the key of its episode
(AES-256-GCM). The keys lie in the build only wrapped, once for each invited tester, under a key that is made from that tester's
sixteen characters. So a build that leaks without a code opens nothing, a build that leaks with a code names its tester, and no
server is needed. Everything stands under one ECDSA P-256 signature over one small statement, which holds the digest of the index,
which holds the digest of every file. Another crew's pack becomes a sealed one without a change to its code, because the seal lies
below `PackReader`.

**What this does not stop**, and what every page about it says plainly: a tester who has the code and wants to copy the story can. He can
photograph the screen, or read the memory of a phone he has rooted. The mark makes him traceable, not harmless. A person who changes the
app itself is stopped by the app's signature on a normal phone, not by ours.

## P57.01 [U] :script:model: The mark, and counts that never point at one person

Depends on: none

Files:
- `script/model/src/main/kotlin/studio/script/model/seal/BuildMark.kt`
- `script/model/src/test/kotlin/studio/script/model/seal/BuildMarkTest.kt`
- `panel/src/main/kotlin/studio/panel/GroupCounts.kt`
- `panel/src/test/kotlin/studio/panel/GroupCountsTest.kt`

A build mark is eight signs of an alphabet without I, L, O and U, written `K7QF-2M9X`. It is random and means nothing: the name behind
it stands only in the owner's private book. What a person types is read kindly: small letters, spaces, dashes, O for 0, I and L for 1.
`GroupCounts` is the only way a number about players leaves this module: made from one set of answers for each player, it gives nothing at
all when fewer than five players stand under it, and splits it (by language, by phone) only when every part has five.

Contract:
```kotlin
@JvmInline value class BuildMark(val value: String) { val shown: String; companion object { fun of(raw: String): BuildMark? } }
class GroupCounts<K : Any> { val players: Int; fun of(answer: K): Int; companion object { fun <K : Any> over(answers: Collection<Set<K>>): GroupCounts<K>? } }
```

Done when:
- [JVM] BuildMarkTest: kind reading gives the same mark, seven, nine and forbidden signs are refused, `toString` is the shown form
- [JVM] GroupCountsTest: four players give nothing, five give counts, a player counts once however often he answered, a split with one
  part of four is refused as a whole and says nothing about that part

## P57.02 [U] :script:model: One sealed file

Depends on: P57.01

Files:
- `script/model/src/main/kotlin/studio/script/model/seal/SealedPack.kt`
- `script/model/src/test/kotlin/studio/script/model/seal/SealedPackTest.kt`

Four magic letters, a version, the name of the key slot, a nonce of twelve bytes, then the AES-256-GCM body with its tag of sixteen
bytes. The header, the title and the path of the file are authenticated with it, so a file that was moved, renamed or carried over from
another title does not open. The name of the slot is `title` or the path of the episode without its ending, `s1/e03`. The caller brings the
nonce, because a pure module makes no randomness. The plain bytes of a wrong or broken file are never given out, in part or as a whole.

Contract:
```kotlin
class SealedPack { val slot: String; fun open(key: ByteArray, title: TitleId, path: String): ByteArray?
    companion object { const val OVERHEAD: Int; fun read(bytes: ByteArray): SealedPack?; fun seal(plain: ByteArray, slot: String, key: ByteArray, nonce: ByteArray, title: TitleId, path: String): ByteArray } }
```

Done when:
- [JVM] SealedPackTest: 0 bytes, 1 byte and 3 MB come back unchanged; each single flipped byte of a small file is refused; another path,
  title, slot or key is refused; every shorter prefix is refused without an exception; no word of the plain text stands in the sealed bytes

## P57.03 [U] :script:model: The signature and the keys a phone trusts

Depends on: P57.01

Files:
- `script/model/src/main/kotlin/studio/script/model/seal/PackSignature.kt`
- `script/model/src/test/kotlin/studio/script/model/seal/PackSignatureTest.kt`

ECDSA over P-256 with SHA-256, from the platform's own crypto. A key's name is the first sixteen hex signs of the SHA-256 of its public
bytes, so a name cannot lie. A phone trusts a short list, normally two: the key in use and the next one, whose private half has never signed
anything. That is how a key is rotated without a day on which nothing opens. A public key of any other curve or shape is refused when the
list is read, and an empty list is a fault, not "trust everybody".

Contract:
```kotlin
class TrustedKeys { fun trusts(signature: PackSignature, statement: ByteArray): Boolean; companion object { fun read(text: String): TrustedKeys? } }
class PackSignature(val key: String, bytes: ByteArray) { fun encode(): ByteArray; companion object { fun read(bytes: ByteArray): PackSignature?; fun sign(statement: ByteArray, key: KeyPair): PackSignature } }
```

Done when:
- [JVM] PackSignatureTest: with two keys made in the test, the current and the next are trusted, a third is not; one changed bit of the
  statement or the signature is refused; a signature that names one key and was made by another is refused; P-384 and RSA are refused

## P57.04 [U] :script:model: The invitation is the key

Depends on: P57.02, P57.03

Files:
- `script/model/src/main/kotlin/studio/script/model/seal/Invitation.kt`
- `script/model/src/main/kotlin/studio/script/model/seal/SealStatement.kt`
- `script/model/src/main/kotlin/studio/script/model/seal/KeyRing.kt`
- `script/model/src/test/kotlin/studio/script/model/seal/InvitationTest.kt`

Sixteen signs in four groups: two for the number of the door, thirteen that are secret (65 bits), one that finds a slip of the
finger. PBKDF2 with HMAC-SHA-256, 100,000 rounds and a salt of the door stretches the secret into the door key; it runs once, when the
player comes in, and the phone keeps the door key, not the code. So the next build opens by itself. The door holds the mark and the ring of
episode keys, wrapped with AES-256-GCM and bound to title, door and mark. A slip of the finger, a code for another build and a door that was
closed are three different answers, because they need three different sentences.

The statement `seal.json` holds: title, version, digest of the index, the episodes in this build, whether files are sealed, and the
doors. `seal.sig` is the signature over its exact bytes.

Contract:
```kotlin
class Invitation { val door: Int; val shown: String; fun doorKey(door: Door): ByteArray; companion object { fun of(raw: String): Invitation?; fun create(door: Int, random: ByteArray): Invitation } }
@Serializable data class Door(val number: Int, val mark: String, val salt: String, val ring: String)
class KeyRing(keys: Map<String, ByteArray>) { fun wrap(...): Door; companion object { fun open(door: Door, key: ByteArray, title: TitleId): KeyRing? } }
```

Done when:
- [JVM] InvitationTest: the right code opens its door and only its door out of thirty; every single wrong sign and every swap of two
  neighbours is called a slip; the mark of another door in the same statement does not open; a ring names exactly the episodes of the build

## P57.05 [U] :script:model: A sealed folder is opened below the reader

Depends on: P57.04

Files:
- `script/model/src/main/kotlin/studio/script/model/seal/SealedFolder.kt`
- `script/model/src/test/kotlin/studio/script/model/seal/SealedFolderTest.kt`

The one road on the phone, and pure, so that it can be tried without one. From a way to open a path, the trusted keys and the stored door
key it gives the same way to open a path, but in clear: signature first, then the digest of the index, then each file when it is asked for.
With trusted keys an unsigned folder is refused, so nobody can get round the seal by deleting two files. Without a list of trusted keys, as in
every build until now, a folder opens as it does today, byte for byte. A folder may be signed and not sealed: that is the ordinary release.

Contract:
```kotlin
sealed interface SealVerdict { data class Open(val statement: SealStatement?, val read: (String) -> ByteArray) ; data class Locked(val statement: SealStatement) ; data class Refused(val why: SealFault) }
enum class SealFault { UNSIGNED, UNKNOWN_KEY, BAD_SIGNATURE, WRONG_TITLE, WRONG_INDEX, BROKEN_FILE }
```

Done when:
- [JVM] SealedFolderTest: every fault is reached by its own tampering; a plain folder without trusted keys is untouched; a signed but unsealed
  folder opens without a code; a locked folder gives out its statement and nothing else

## P57.06 [U] :script:cli: `studioc seal`: what is not released is not there

Depends on: P57.05

Files:
- `script/cli/src/main/kotlin/studio/script/cli/SealCommand.kt`
- `script/cli/src/main/kotlin/studio/script/cli/ReleasedTitle.kt`
- `script/cli/src/test/kotlin/studio/script/cli/ReleasedTitleTest.kt`

`studioc seal <compiled-title-dir> --through s1/e03 --out <dir>` works on a folder the compiler has written, so compilation stays
deterministic and without keys. Episodes after the named one are left out, and so is everything only they name: their row in the catalog and the
manifest with name and logline, their day, their files in the directory, their places, their old messages, their pictures. What belongs to whom is
found by walking every word of every pack, never by a list of known fields, so a table another crew adds next month is covered without a
change here. An asset that only a left-out episode names goes; one that nobody names is refused by name. People of the cast whom no kept episode names
are counted for the writer and printed as a warning.

Done when:
- [JVM] ReleasedTitleTest: of the practice title with one episode released, the folder passes `PackReader` and `PackIndex` rules, and no name, id,
  digest, place, day or picture of a later episode is in any of its bytes; an unknown table inside a pack that names an asset keeps that asset
- [JVM] sealing everything and opening it again gives back every file bit by bit

## P57.07 [U] :script:cli: Keys, their custody and their rotation

Depends on: P57.03

Files:
- `script/cli/src/main/kotlin/studio/script/cli/SigningKeys.kt`
- `script/cli/src/test/kotlin/studio/script/cli/KeyRotationTest.kt`
- `docs/book3/keys.md`
- `docs/decisions/ADR-3057-sealed-packs.md`

The signing key lives in a PKCS12 key store made by the JDK's own `keytool`, outside the repository, opened by a pass phrase from the environment, the
same way the app's own signing key is treated today. `studioc keys trust <store>...` writes the public list for the app. A store that
lies inside a git work tree is refused. The page says in plain words where the keys live, that two people know, how the next key is made before
it is needed, what to do on the day one is lost or stolen, and what the seal does not stop. The real key is the owner's alone: nothing here makes, asks for or
prints it.

Done when:
- [JVM] KeyRotationTest: a whole rotation with keys made in the run: sign with the first, trust first and second, sign with the second, retire the
  first, and see its packs refused; a store inside a repository, a wrong pass phrase and a key of another kind are refused without a stack trace
- [DOC] keys.md answers the seven questions of its own head, and marks what waits for the owner

## P57.08 [U] :script:cli: Ten tamperings, and no line in clear

Depends on: P57.06

Files:
- `script/cli/src/main/kotlin/studio/script/cli/SealCheck.kt`
- `script/cli/src/test/kotlin/studio/script/cli/TamperTest.kt`
- `script/cli/src/test/kotlin/studio/script/cli/ClearTextTest.kt`

`studioc seal-check <dir|apk> --title <compiled-title-dir>` walks every file, also inside an archive and inside a compressed member, and looks
for every line of the title's scripts and papers of four words or more, in clear, in UTF-8 and UTF-16. It prints file and offset, never the line. The ten tamperings: a flipped byte in an
episode, two episodes swapped, an episode of an older edition, a plain pack in place of a sealed one, a changed index, a changed statement, another mark on a door,
the signature of another key, both seal files deleted, a cut picture.

Done when:
- [JVM] TamperTest: all ten are refused before the first line of the episode is given out, each with the fault it should have
- [JVM] ClearTextTest: finds a planted line in a raw file, inside a gzip member, in an archive and in UTF-16; finds none in a sealed practice title; finds all its lines in the unsealed one

## P57.09 [U] :platform: The phone opens a sealed title

Depends on: P57.05

Files:
- `platform/src/main/kotlin/studio/platform/AssetPackSource.kt`
- `platform/src/main/kotlin/studio/platform/TitleFolders.kt`
- `platform/src/main/kotlin/studio/platform/seal/TitleSeal.kt`
- `platform/src/test/kotlin/studio/platform/PracticeFolder.kt`
- `platform/src/test/kotlin/studio/platform/SealedSourceTest.kt`

`AssetPackSource` asks the seal before `PackIndex.read`, each time a title is opened, as it reads and checks `title.pack` each time today. Nothing is remembered,
so nothing can be remembered wrongly; if a phone shows that this costs too much, both can be kept together. A sealed picture is opened whole, in memory, off the main thread, and never written to disk in clear. A title that is locked says so; it is not
"missing" and not "damaged". An app without a list of trusted keys behaves as before.

Done when:
- [JVM] SealedSourceTest: titles, episodes, dates and pictures of a sealed practice title equal those of the plain one; an installed folder without a
  signature never wins over the bundled one
- [DEV] opening an episode of 2 MB costs less than 60 ms more than today on the mid phone

## P57.10 [U] :platform: The door key stays in this phone

Depends on: P57.04

Files:
- `platform/src/main/kotlin/studio/platform/seal/DoorKeys.kt`
- `platform/src/test/kotlin/studio/platform/DoorKeysTest.kt`

The door key is wrapped by a key of the Android Keystore that cannot leave the phone, and lies in the folder that is never backed up. A phone whose
key store fails, or a restore on another phone, leads to the invitation screen again with its own sentence, never to a crash and never to a key in clear.

Done when:
- [JVM] DoorKeysTest: kept, read back, forgotten; a broken file and a key store that throws both give "ask again"
- [DEV] survives an update of the app and a restart of the phone

## P57.11 [U] :panel: What is written down, and what never is

Depends on: P57.01

Files:
- `panel/src/main/kotlin/studio/panel/PanelRecord.kt`
- `panel/src/main/kotlin/studio/panel/PanelYes.kt`
- `panel/src/main/kotlin/studio/panel/PanelFile.kt`
- `panel/src/test/kotlin/studio/panel/PanelFileTest.kt`

One line of JSON for each thing that happened, readable by the player himself. Kinds: a stop at a line and how it ended (a day, longer, for good is never written, it is concluded), a wrong answer by its
kind, a question that was solved and the number of the hint that rescued it, "this lost me" with a line and one of four reasons, an answer to one of the three questions, an episode finished. A line is an episode and the index of an operation,
never its words. A time is a day, never a minute. Words the player typed into the story are never written. His own words to the writer are kept apart and leave the phone only
when he ticks them. Three separate yeses, each with the version of the words it was given to: the promise not to tell, the counts, and his own
road being read. The first is needed to come in. The other two are off until he says yes, and the game is the same without them.

Done when:
- [JVM] PanelFileTest: writes and reads every kind; a half-written last line is dropped and the rest read; an unknown kind from a later version is skipped and counted; without the yes for counts nothing is written; a reflection test finds no field that could hold a time, a name or story text

## P57.12 [U] :panel: Where they stop, and what defeats them

Depends on: P57.11

Files:
- `panel/src/main/kotlin/studio/panel/PanelWatch.kt`
- `panel/src/main/kotlin/studio/panel/PlayedLine.kt`
- `panel/src/test/kotlin/studio/panel/PanelWatchTest.kt`
- `panel/src/test/kotlin/studio/panel/PanelSessionTest.kt`

A pure observer of `SessionState`. It never changes play and never waits. A stop is leaving in the middle of an episode and coming back on a later day after twelve hours or more; leaving after the
last line is no stop. A wrong answer has a kind: which option, which tool, a proof refused, a typed answer that was not known. The hint that rescued is the last one shown before the right answer. An episode that is
replayed, restored or fast-forwarded adds nothing twice.

Done when:
- [JVM] PanelWatchTest: overnight and lunch-break leaves are told apart, end of episode is no stop, two misses and one hint give one record "rescued by hint 1"
- [JVM] PanelSessionTest: the practice title played by the real engine gives the expected records; played again from its save it gives none twice

## P57.13 [U] :panel: The page the writer reads

Depends on: P57.12

Files:
- `panel/src/main/kotlin/studio/panel/PanelReport.kt`
- `panel/src/main/kotlin/studio/panel/PanelBasis.kt`
- `panel/src/main/kotlin/studio/panel/Evenings.kt`
- `panel/src/test/kotlin/studio/panel/PanelReportTest.kt`
- `panel/src/test/kotlin/studio/panel/PanelBasisTest.kt`
- `panel/src/test/kotlin/studio/panel/TwoPagesTest.kt`

Merges the files of all players into counts through `GroupCounts`: for each line how many reached it, stopped there for a day, or for good (no sign of life for fourteen days before the day of the report); for each question the wrong
answers by kind and the hint that rescued; "this lost me" by line and reason; the three answers. Under five players a line says "too few players", never a number. The road of one player is shown only with his written yes for
exactly that, and is headed so.

An evening (one episode in one edition) is counted once: when the player is through with it (finished, gone on elsewhere, or silent for fourteen days), and only together with four others or more. What is counted lies there as a sum
without a mark, so nothing moves when somebody leaves or takes back his yes. An open road is added on top at once and hides nobody. No number stands over two editions, and the page names no single day beside a number: "handed in
on 24 December: 1" beside "never came back: 1" names one of twenty.

Done when:
- [JVM] PanelReportTest: twelve made-up players give known counts; with four there is no number anywhere in the output; one road with the yes is shown, the same without it is not; the same file handed in twice counts once
- [JVM] PanelBasisTest and TwoPagesTest: whatever is taken away from whatever, the parts from the whole, the open roads from the sum, one page from another, what is left is nobody or five and more
- [JVM] PanelNextPageTest (`script/cli/src/test/kotlin/studio/script/cli/PanelNextPageTest.kt`): no two numbers of a page name one of twenty; a newcomer is not hidden by four who play on; no page says that a file is waiting

## P57.14 [S] :script:cli: `studioc panel page`: beside the script, within a minute

Depends on: P57.13

Files:
- `script/cli/src/main/kotlin/studio/script/cli/PanelPage.kt`
- `script/cli/src/test/kotlin/studio/script/cli/PanelPageTest.kt`

One local HTML file with no script from outside and nothing to load. The writer's own lines stand on it, read from his folder on his computer, and beside a line its stops, misses and
remarks. The ten lines that lost most players come first, each a link to its place. `--watch` writes the page anew when a player's file arrives. The page is refused inside the repository.

Done when:
- [JVM] PanelPageTest: three household files with the written yes appear with their lines within 60 seconds of being dropped into the watched folder (measured), five files give counts, hostile text in a remark is shown as text

## P57.15 [U] :panel: The panel book

Depends on: P57.04, P57.11

Files:
- `panel/src/main/kotlin/studio/panel/PanelBook.kt`
- `script/cli/src/main/kotlin/studio/script/cli/PanelCommand.kt`
- `script/cli/src/test/kotlin/studio/script/cli/PanelBookTest.kt`

A file in the owner's private folder: who was invited (a name of his choice, no real one needed), phone, language, day, door, mark, code, and which yes. `studioc panel invite`, `list`, `leave`, `trace`. A cap, thirty if
nothing else is said; the next one is refused until somebody leaves. `leave` removes the row and every file of that person, closes his door in the next build, and leaves a bare count behind. The book is refused inside a git work tree.
`invite` prints the invitation text to pass on, in Hinglish, Hindi or English.

Done when:
- [JVM] PanelBookTest: thirty come in and the thirty-first does not; after `leave` no byte of that person is in the folder; a door number is not given twice in one season; a broken book is refused and not overwritten

## P57.16 [U] :panel: A picture of the screen names its tester

Depends on: P57.01

Files:
- `panel/src/main/kotlin/studio/panel/ScreenMark.kt`
- `panel/src/test/kotlin/studio/panel/ScreenMarkTest.kt`

The likeliest leak is not a file but a picture sent to a friend. A very faint pattern, one or two steps of brightness, made from the build mark and repeated over the screen. Given a picture and the marks of the panel, the tool says which
one it is and how sure it is, or that it does not know. It must stay honest: an unmarked picture gives no name. The player is told about it before he comes in.

Done when:
- [JVM] ScreenMarkTest: thirty testers, dark and light chat pictures: the right one after JPEG at quality 60, after scaling to 60 percent and after cutting off a third; 200 unmarked or foreign pictures name nobody; no pixel changes by more than 3 of 255
- [SHOT] a player who looks for it on a white and on a black screen does not see it

## P57.17 [S] :script:cli: `studioc trace`

Depends on: P57.15, P57.16

Files:
- `script/cli/src/main/kotlin/studio/script/cli/TraceCommand.kt`
- `script/cli/src/test/kotlin/studio/script/cli/TraceTest.kt`

`studioc trace <apk|folder|picture|panel file|code> --book <file>` prints the mark, the day of the invitation and how sure it is. It says what a trace proves and what not: whose invitation, not whose hand.

Done when:
- [JVM] TraceTest: a seeded leak is traced by each of the five roads; a build with thirty doors and no code names nobody and says why; an unknown mark names nobody

## P57.18 [U] :ui:settings: Coming in

Depends on: P57.04

Files:
- `ui/settings/src/main/kotlin/studio/ui/settings/panel/DoorScreen.kt`
- `ui/settings/src/main/kotlin/studio/ui/settings/panel/DoorState.kt`
- `ui/settings/src/test/kotlin/studio/ui/settings/panel/DoorScreenTest.kt`

The first second of the panel: a letter to one person, not a form. Somebody trusts you with something unfinished. Three plain sentences: it is not finished and not public; your screen carries your mark; nothing leaves this phone by itself.
Then the promise, the yes for counts (off), and the code, which can be pasted with everything around it. A slip is said at the place where it is, while he types. The seal is checked while he sees it happen.

Done when:
- [JVM] DoorScreenTest: a whole pasted message finds the code in it; the three wrong codes give three sentences; without the promise the door stays shut and says why; TalkBack reads groups, not single signs
- [SHOT] 360 dp and tall, dark and light, font 1.0 and 1.5, three languages

## P57.19 [U] :ui:settings: "This lost me"

Depends on: P57.11

Files:
- `ui/settings/src/main/kotlin/studio/ui/settings/panel/LostMe.kt`
- `ui/settings/src/main/kotlin/studio/ui/settings/panel/LostMeState.kt`
- `ui/settings/src/test/kotlin/studio/ui/settings/panel/LostMeTest.kt`

One tap on any screen, in the status bar, where a phone keeps such things: a small open ring that belongs to no app of the story. The tap itself is the whole report. It holds the line the player was at in that moment, even when the story goes on. The ring closes, a
short tick, and under it for six seconds four reasons to add if he likes: who is this, what do I do, too much at once, I do not believe it. Undo is there too. It never pauses the story, never covers the last message, never asks "are you sure".

Done when:
- [JVM] LostMeTest: one tap is one record with the line of that moment; a second tap within the six seconds is an undo; the target is 48 dp; a screen reader finds it as one button with its state; nothing of the phone below recomposes
- [SHOT] over a chat, a call, a photograph and a lock screen, dark and light, font 1.5
- [DEV] the tap costs no frame

## P57.20 [U] :ui:settings: Three questions, and an answer in the next build

Depends on: P57.11

Files:
- `ui/settings/src/main/kotlin/studio/ui/settings/panel/AfterEpisode.kt`
- `ui/settings/src/main/kotlin/studio/ui/settings/panel/Reply.kt`
- `app/src/main/kotlin/studio/app/book3/PanelStepScreen.kt`
- `ui/settings/src/test/kotlin/studio/ui/settings/panel/AfterEpisodeTest.kt`
- `app/src/test/kotlin/studio/app/book3/PanelReplyTest.kt`

Not on the last line of an episode: that second belongs to the story. The questions come when the player has left it. One question on a screen, one tap each: would you open the next day tonight; what was hardest; and one thing you will remember, in his own words, which he may leave empty.
Skipping is one tap too. In a new build a card answers him where he was lost: "Day 2, 21:14: we changed this. The hint now says what the pin is for." The match is made on his phone; the build only carries line and answer.

Done when:
- [JVM] PanelReplyTest (`app/src/test/kotlin/studio/app/book3/PanelReplyTest.kt`), 360 x 568, letters 2.0, a long answer: the button always stands on the screen and the words scroll; Back puts the card away too; it counts as read when he puts it away, so whoever is torn out of it finds it again
- [JVM] AfterEpisodeTest: never while the ending is on the screen; asked once for an episode; skipped is remembered; a reply is shown once and only to who said it; free text is marked "stays on this phone" until ticked
- [SHOT] all four cards, 360 dp, font 1.5, dark and light

## P57.21 [U] :ui:settings: Your page, and the way out

Depends on: P57.11, P57.10

Files:
- `ui/settings/src/main/kotlin/studio/ui/settings/panel/YourPage.kt`
- `ui/settings/src/test/kotlin/studio/ui/settings/panel/YourPageTest.kt`

Everything that was written down, in words a person understands, not as a file. The switches for the yeses. "Save my page": the phone's own file dialog, a file he can open and read before he gives it to anybody. "Leave the panel": one
tap, one question, then the records, the words, the door key and the saves of the title are gone, and the screen says what stays (what he already gave away, and what he remembers).

Done when:
- [JVM] YourPageTest: what the page shows equals what the file holds; after leaving no file of the panel is left in the folder; switching the counts off stops writing at once and offers to delete what is there
- [SHOT] empty, full and after leaving, font 1.5

## P57.22 [S] :script:model: The words of the panel

Depends on: P57.18, P57.19, P57.20, P57.21

Files:
- the lexicon file of Phase 57 (one file per phase, S11)
- `script/model/src/test/kotlin/studio/script/model/PanelWordsTest.kt`

Every sentence of the panel in Hinglish, Hindi and English. Written for one person, without "user", "data", "consent" or "submit". No sentence promises more than the seal does.

Done when:
- [JVM] PanelWordsTest: all three languages have every key, no forbidden word, no sentence over 120 signs, places for values equal in all three

## P57.23 [U] :app: Everything in its place

Depends on: P57.09, P57.10, P57.12, P57.18, P57.19, P57.20, P57.21

Files:
- `panel/src/main/kotlin/studio/panel/PanelDesk.kt`
- `panel/src/main/kotlin/studio/panel/PanelReply.kt`
- `panel/src/test/kotlin/studio/panel/PanelDeskTest.kt`
- `app/src/main/kotlin/studio/app/book3/P57Wiring.kt`
- `app/src/main/kotlin/studio/app/book3/PanelHost.kt`
- `app/src/test/kotlin/studio/app/book3/PanelFlowTest.kt`

The panel exists only in a build whose title carries doors. In every other build nothing of it is composed, written or listed. Records are written by one writer off the main thread. No permission is added, and no address is in the code.
The desk is the one writer. It knows no Android, so the whole flow is played here with the real engine, and the app only puts it in its place.

Done when:
- [JVM] PanelDeskTest: every line is on the disk at once; nothing is written without his yes; a reply comes once and only to whoever was lost there; a full disk and a broken file never stop him; two invitations on one phone never share a page
- [JVM] PanelFlowTest: code, play, lost, leave the app, come back next day, finish, three questions, save the page, leave: each step seen in the file; a build without doors has no panel node and no panel file
- [BUILD] the merged manifest has no network permission; the release check accepts a sealed build and refuses a plain pack in one

## P57.24 [U] The player's walk

Depends on: P57.23, P57.17

Files:
- `docs/book3/phase-57-walk.md`

Somebody who built none of it goes the whole way: invite, seal, come in, get lost, stop for a day, finish, answer, save the page, hand it over, read the writer's page, answer a remark, next build, see the reply, leave, trace. Every place that
felt wrong is written down with what was changed.

Done when:
- [DOC] the walk with its measured times and at least ten things noticed, each fixed or with a reason
- [DEV] the same on one phone with TalkBack

## P57.25 [U] The gate

Depends on: P57.24

Files:
- `docs/book3/phase-57-report.md`
- `docs/book3/ledger/s05.csv`

Done when:
- [DOC] every line of the exit gate has a test that ran, or is counted as pending with its reason
- [BUILD] gate for the changed modules, before and after
- [LIVE] three household players
