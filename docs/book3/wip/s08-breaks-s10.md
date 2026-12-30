# S10's three mends, broken by S08 (30 December, 07:34 to 08:14 UTC)

**Taken in:** S10 mended both faults and took all fourteen tests (843082774). The patch and the list of breaks are gone from here; `git show 45ab736b0:docs/book3/wip/s08-breaks-s10.json` has the list.

Tree `origin/book3/s10` ae3211c73, nothing of ours in it. Broken by the lead of S08, who built none of the three mends; the bench page itself is ours. Clean before: 65 tests on Android, 0 failed.
**42 breaks: 24 caught. 12 not caught, and a test for each is in `s08-breaks-s10.patch` (seen red with its break, green without). 6 not caught where I found no harm.**
The patch (tests only, base ae3211c73) has 14 tests: 12 green on S10's code, **2 red, because they show faults**. The breaks stand in `s08-breaks-s10.json`, run with `s08-lead-tools/batch.py`.

## Two faults, red on whole code
1. **The bench goes on sounding under the ring.** The page steps aside, its recording does not: shown for a second of ringing. So ring and recording are heard together, and by the end of the ring the strip is somewhere else (read: it follows the sound).
   `BenchDoor.kt` `openNote`: nothing rests `now.desk` when `aside` turns true. `BenchDoorTest.aCallStopsTheSoundAndTheBenchStandsThereAgainWhereItWas`. The ring is a cue and takes the voice from nobody (`CallTone.kt`, read).
   The same must hold for the lock, where the bench closed before, and for a film or a note inside a `GlassWindow`: both read, not shown.
2. **Somebody else calls in vain while he is on the line, and what she has said is gone.** At her next word her call begins anew: the words before it leave the room, and the list has two rows for one call.
   `CallFold.kt` `miss` sets `open = null` (:124) also when the missed call is not the open one. `CallsInARowTest.whatSheSaysAfterItBelongsToTheSameCall`. Older than the three mends.

## What you asked for
- A call while the bench plays: **not silent, and so not at the same place afterwards**, see 1. A bench at rest is there again as it was (S10's own test in `:app`).
- Two pages, one over the other, and a ring: both step aside and both come back, and the lower one still covers the phone. Right, but no test held it (`Glass.kt:61`).
- The lock at the end of the evening over an open photo: the photo closes. Held by `itClosesWithTheEvening` (two breaks, both caught).
- Back while the call is in front: it makes the call small, the bench stays. Right on the bench. Whether a phone gives Back to a window that is `GONE` was not tried: only a phone tells.

## Not caught, now held by a new test
| Rule | Line | Test |
| --- | --- | --- |
| pages are counted, not only noted | `Glass.kt:61` `pages--` | `twoPagesStepAsideTogetherAndTheLowerOneStillCoversThePhone` |
| a page that he opened over a waiting tool stays when that question goes | `Glass.kt:55` `?: known` | `itStaysWhenTheQuestionIsGoneThatWasThereBeforeIt` |
| on his errand the phone wakes up on the line | `CallPlace.kt:81` `errand != null` | `aPhoneThatWasPutAwayDuringHisErrandWakesUpOnTheLine` |
| a call he came back to stays open | `CallPlace.kt:104` `errand = null` | `aCallThatHeCameBackToStaysOpen` |
| the page behind the tool is not told to the story | `PhoneFocus.kt` `if (!stays)` | `heNeverLeavesTheLineForThePageBehindTheTool` |
| a question without tool and list sends him to look | `Talk.kt:124` | `aQuestionWithoutAListIsNoDeadEndEither` |
| he sees his time beside it | `OpenCall.kt:123` | `whoeverIsSentToLookSeesHisTimeAndMayLetItPass` |
| he may let it pass | `OpenCall.kt:148` | the same |
| the words stand as long as the closed call does | `CallLog.kt:72` `is Connected` | `theWordsStandAsLongAsTheClosedCallDoes` |
| no old words, also where nobody rang | `CallLog.kt:72` `seconds != null` | `aCallWithoutARingBeginsWithoutTheWordsOfTheLastOneToo` |
| the last call **with her**, not the last call | `CallLog.kt:71` | `aMissedCallOfSomebodyElseTakesNoWordsAway` |
| an old answer does not fall on a call that he places | `CallPlayback.kt:167` `CALL_DIALING` | `whoeverCallsBackIsStillCallingWhenThePhoneHasDied` |

## Not caught, and no harm found
`ClockTrack.kt:179` the early return and `:180` `interrupt()` (170 tests) · `InstalledSurfaces.kt:190` the call in front of Back · `CallPlace.kt:95` `if (!open) return` · `CallLayer.kt:73` `onDispose` (769 tests, both modules whole) · `BenchDoor.kt:127` `enabled = !aside`: the call's own Back comes later and wins.
A second belt or needless: S10 decides.

## Caught
`Glass.kt`: `!called`, `called`, `locked`, `status == PLAYING`, `leave()`, the tool that opens by itself, a window that closes in place of stepping aside · the bench: `Covered` without `close`, a page that keeps its place, a phone that stays mute to a reader · `ClockTrack.kt`: `behind`, `!seen` ·
the errand: `done`, the way back, `awake`, the word of the tool, the order in `CallErrand`, `Connected` only, the card under an open call, the tool that lies as he left it, the way after an answer, the focus while she waits · `CallPlayback.kt`: the rule itself and `seq <= revealed`.

Not looked at: S13's rooms and the 3D object, the pictures of the call, a phone. `OpenCallTest.kt` had 318 lines before the patch and has 334 with it (limit 300).
