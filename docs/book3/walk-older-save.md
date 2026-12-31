# The walk of the older save

30 December 2026, 16:52 to 17:54 UTC, by the keeper of the join. The question: does a player lose his evening when round fifteen is installed over round fourteen?

**No, not on this road.** "Continue" brought him back to the same place every time, with his answers, no crash and no ANR. The 3.5 minutes without a conversation that stood in `resume/s11.md` did not come again. But the walk found another fault, in both versions: **after "Continue" the open question can be missing** (below).

## What was walked

Android 11 on an emulator in software (no KVM), 4 cores, nothing beside it. The debug APK of round fourteen (code cb34c1920) and of round fifteen (7ac6325b6, code 1fdc4a617). The practice title "The Long Shift" (`big`). The 166 title files in the two APKs are the same byte for byte, so no story counts as changed. "Killed" is `am force-stop`; "over" is `adb install -r`, and the digest of the installed file was compared.

| From "Continue" until it stood on the screen | Seconds |
|---|---|
| Control: round fourteen over its own save, killed in the chat after one answer | 84 |
| **Round fifteen over round fourteen's save, the same place** | **74** |
| Round fifteen again, killed after a second answer, his next line was in the bar as he left it | 103 |
| Round fourteen again, twice, the same place | 89, 119 |
| **Round fifteen over round fourteen's save, killed in the list of messages** | **59** |
| Round fifteen, killed on the home screen, with eight processes that only count beside it (load 8) | 88 |

From the start of the app to the library it took 74 to 107 seconds, and about 3 minutes the very first time after a new Android. A look at the screen takes 10 to 25 seconds here, so every number is that much too high or too rough.

**What explains the 3.5 minutes is not proved.** Busy cores alone do not: 88 seconds. One thing I saw, and it is only a guess: while the story opens, Android often gives no tree of the screen ("null root node"), and the script of that walk (`s11-tools/walk.sh`) then reads the tree of the look before, which is the library with "Continue" on it. Mine deletes the old tree first and says "no tree".

## The fault it found: he comes back and cannot answer

- He was killed while a reply was open: the bar said "Choose a reply, 2 options".
- After "Continue" the conversation is there, but the bar says "Message" with "Send" switched off. No options. I touched the bar and nothing came, for three minutes (17:22:23 to 17:25:27).
- Back to the list and into the chat again: "Choose a reply, 2 options" is there and works.
- Round fourteen showed the same empty bar over its own save, so round fifteen has not brought it; there I watched it for 37 seconds only. Two times out of two. With a line of his own in the bar (103 seconds, above) it does not happen.
- The save is right: it was unpacked, and it holds his one answer, all seven rows shown, the chat in front of him. What is wrong is the state after it is opened. The bar shows options only while the director is `IDLE` and looks at this chat (`apps/chat/.../composer/DirectorInteraction.kt`, `awaitingChoice()`, and `allowsControls()` in `DirectorComposer.kt`). Which of the two is missing was not found in this walk; it was found and mended the same evening, below.

To look at besides: the two options were buttons without text and without a description in the tree of Android 11, although `ReplyChips.kt` gives them one. Seen once, not followed.

## Found and mended (30 December, 20:08 to 20:33 UTC, decision 161)

The bar under a chat was made once and kept. It asked whether the page was awake and what the live story said, and neither was a key, so a "nothing" that was made a moment too early stayed for good. `5db436715` asks the drawn frame, makes everything it asks a key and never keeps "nothing". The same save, killed while the reply was open, put back before each round:

| APK | Round | After "Continue" the chat stood after | The reply |
|---|---|---|---|
| joined (code of c061057d2) | 1 | 87 s | missing for 75 s, there after leaving the chat and coming back |
| joined | 2 | 111 s | missing for 75 s, there after leaving and coming back |
| joined and `5db436715` | 1 | 90 s | there in the same look |
| joined and `5db436715` | 2 | 87 s | there in the same look |

Builds ran beside it. The case through "Continue" in `:app` (`ContinueInAReplyTest`) is green without the mend too, so it does not hold this fault; the two red cases of `ReplyAfterContinueTest` do.

## What it does not prove

One practice title, one Android version, an emulator in software, saves of a few answers and from one version back. Pictures stay black there (`after-continue.png`), so nothing is said about the look. Nothing has run on a real phone: the time after "Continue" must be measured on one.
