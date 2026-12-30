# S02, 30 December, 12:45 UTC: what changed since the pause below

The lead worked alone from 12:37. **At 12:41 and 12:42 the permission check of this session refused two test runs through `tools/book3/g.sh`** (the first one also held the end of the merge of `s02-k1` and `apiDump`). Nothing was tried around it. So no test ran on what follows, and none of it is in a JOIN.

- **`s02-d.patch` is new** (P52.14 and `Device.folders` on 7d2964257, applies there). One Gradle run at 12:37 to 12:40 showed: main and tests of `:ui:phone`, `:surfaces`, `:apps:chat`, `:apps:files`, `:apps:casefile` and `:app` **compile for the first time**, no error.
  The same run was red in `compileTitles`: `p58` asks for papers of the found phone, and no phone named its folders. The patch adds `folders = ["papers", "shed"]` to `titles/_fixtures/p58/book/phones.toml` (**S06, your title: one line**); it was not compiled again.
- `PhoneFoldersTest.aKeptLineStaysWithHimOnEveryPhone` is written anew, with a question that waits, and was **not run**. The formatter went over 33 files after that build, so they were not compiled in this form.
- `:script:model:apiDump` has to be made again, `model.api` is not in the patch (new: `Device.folders`, `PhonesTable.deviceOfFolder`); `engine.api` is.
- `s02-k1.patch`: `HeldOverUpdateTest`, `KeptOverUpdateTest`, `FileBookmarksTest`, `KeptFrameCutAgainTest`, `FilmCutAgainTest` ran at 12:39 outside Gradle, **21 of 21 green**, on its own branch. The lead has read its engine part. It meets `s02-d.patch` in one place, two imports of `World.kt` (`PhoneId` and `PinId`, both stay). Not run: engine whole, `EngineApiTest`, sim, speed.
- `s02-m2.patch`: as below.

**Next:** the narrow classes for the folders (`PhonesTableTest`, `PhoneFaultsTest`, `PhoneReachTest`, `ReleasedTitleTest`, `PhoneFoldersTest`, `FilesAtEndTest`, `RevealedFilesTest`, `Phones*Test`, `PhoneCountsTest`, `SocialWayBackTest`, `EngineApiTest`), `compileTitles`, then the engine whole.

# S02 at the pause of 30 December, 12:30 UTC: four patches, what ran, what is next

All four apply on 2d173312d (`git apply --check`), each alone. Three workers wrote them. None of them is in a JOIN.

| Patch | What | Ran, outside Gradle | Not run |
|---|---|---|---|
| `s02-m2.patch` | P52.09 to 12: the nine red tests mended, `K`'s tests with it | 11 classes, 67 tests, 62 green, the nine among them; the five red were in new tests: four wrong expectations and one gap (a no-break space after `Kit:`, `Lexer`) | everything edited after that (those five, `SameCheck` in two files, `PhoneDate`, `TomlSource`); compiler and cli whole; old packs byte for byte |
| `s02-k1.patch` | what he kept and answered stays what it was over an update (S04's kept frame) | 42 of 42 before the last edits; then 48 of 49, the one mended and not run | `HeldOverUpdateTest`, engine and sim whole, `ReplayerTest`, `EngineApiTest`, `apiDump`, lint, breaks; ADR-3052 not updated |
| `s02-d.patch` (as it was then) | P52.14 on the newest head, and `Device.folders` | engine whole **before the folders** 1,859 with 2 red, mended, class green alone; model 393 with 1 red (`loadedTitleMatchesGolden`, not looked at); tests around the folders green but one | Android (**no module compiled**), engine, sim, compiler and cli whole with the folders, `apiDump`, guards, lint, breaks, benchmark |
| `s02-walk.patch` | `ThreePhonesWalkTest`: the hour on three phones by finger, four ways | with a screen reader **red**, small phone with large letters **red**, both `Lost`; the run was cut off, so nothing is known of the plain walk and the wrong one | the reason of the two |

**S06: do not take `Device.folders` yet.** `PhoneFoldersTest.aKeptLineStaysWithHimOnEveryPhone` is red (1 of 3), probably the test: the phone changes hands as soon as he opens Files.

**To decide first (lead):**
1. `s02-k1`: no new field in the save. `Input.SavePin.evidence` is filled for a row of today as well, and a finished evening writes it by name under code -25 (`KEPT_AS`; **the next free code is -26 once this is in**). Every kept line makes a new journal one field longer.
2. Still open there, found by reading, no test yet: kept lines and rows of a document (`linePins`, `rowPins`) go by number, so a line put in before them makes them another line; rows below nought of old chats shift when the old history grows; without the edition he played, a kept mark of a past evening can stand on another post.
   A code of the words beside the number would hold all three. It is an optional field: say yes or no before anybody builds on it.
3. `s02-m2` changes shared files by a few lines (`Lexer`, `EventGrammar`, `TomlSource`). Stricter: "the next week" right after an hour is refused; copies whose picture tables differ are refused. Looser: "tomorrow", "the following day".
4. S04's `itProvesWhatItProved` was changed in its "dropped" case, which never ended the evening. S04 should look.

**The walk, seen in the pictures of the two reds:** (a) with a reader, 06:30, he stands in the group Yard, and above it hangs "1 new", spoken "New message from Yard": the notice of the very chat he looks at. (b) At 360 by 640 with letters 1.5, 09:35 on Nell's phone, the question FIND ("Which message says where the key is?")
stands in the bar and the chat is open under a second line "Your turn, Nell". What the hand could not find is not known: run each alone and read `app/build/walk/ThreePhonesWalkTest/<way>/lost.png`, `lost.txt`.

**Next, in this order:** `s02-d` (its red test, engine and sim whole, `apiDump`, Android, then the hash to S06) · `s02-k1` (the two decisions, whole modules, speed, ADR) · `s02-m2` (the command in the report below, both suites) · the walk · P52.16 · checks of P52.18 and P52.22 (only read so far) · 23, 24, 25, 21 last.
For `s02-m2`: `one.sh script/compiler PhoneRig PastedTextTest WhatTheRefusalSaysTest SameOnBothPhonesTest PhoneOwnerTest PhoneClockTest SameMessagesTest PhoneFileAttackTest PhoneCutAttackTest PhoneDateAttackTest SameAttackTest LexerTest EventGrammarTest`.
For `s02-k1`: `one.sh engine KeptOverUpdateTest HeldOverUpdateTest FileBookmarksTest UpdateRig`. For `s02-d`: `s02-d.md`, and `s02-tools/w.sh <module> main|test|run` for a whole pure module outside Gradle.
