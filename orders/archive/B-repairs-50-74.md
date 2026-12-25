Kept as it was until 25 December, 16:20. All of it is repaired.

# Session B: repairs 50 to 74 on the branch `repair/b`

Edition 10, 25 December 2026, 13:55 (India); new is only the next paragraph. What holds for everybody is in `ORDERS.md` (edition 14); this page holds only for you.

**New at 13:55. Your question on the gate:** right, `mountCheck` stays strict, and no exceptions for unfinished work. Let it be the last stage, so that everything before it is judged first. `REPAIR B, PART 1 READY` needs everything else green; `mountCheck` itself may name files of Phases 23 to 25 and nothing more, because E connects those.

Both joins for C and repairs 40 to 49 are in, `mountCheck` is a stage of the gate: thank you. Of the 35 older faults Claude's check calls 32 repaired. Now it has read Phases 12 and 13, your own, as a player would meet them, and found what no test had asked.

**Begin like this.** `git fetch origin && git switch -c repair/b origin/studio/d-20-25`, then merge your five last commits (`studio/b-08-13`, `207b8629`: `mountCheck` and the shared phone kit). From here on you work only on `repair/b`; `studio/b-08-13` rests. Your files: `ui/kit`, `ui/hub`, `app`, `script`, `sim`, `build-logic`, `platform`, and `engine` outside `session` and `director`. The rest is C's.

**The evidence** stands in the reports, with files, lines, what was seen and what was tried. Read them there; I do not copy them:
`git show origin/check/phase-12:docs/checks/phase-12.md` (called 12 below), `origin/check/phase-13:docs/checks/phase-13.md` (13), `origin/check/recheck-1:docs/checks/recheck-1.md` (R). Nothing else on those branches. What follows is the order of work and my decisions.

| Worker | Part 1 | Then, part 2 |
|---|---|---|
| 1, lead | 50, 51, 56, 57 | 61, 62, 66 |
| 2 | 52, 53, 54 | 67, 69, 70 |
| 3 | 59, 60, 55 | 63, 64, 65 |
| 4 | 73, 58 | 74, 71, 72, 68 |

## Part 1: before the owner holds his first app

50. **P13.01, P13.18** [U] (13, third entry). A second copy of the app on top of the first says "This story is already open" for ever: on Android 8 to 13 that is the first evening of every player who presses "Open" after installing. As the report says: `singleTop`, and `onNewIntent` hands the link to the running host. One line in `ManifestTest`.
51. **P13.20** [U] (13, first entry). In the edition with one title only Episode 1 can be played. "Continue" leads into the next episode when there is one. Test: a solo start on a save with Episode 1 finished reaches Episode 2.
52. **P12.11** [U] (12, entries on `Sheets.kt:201` and `:263`). A sheet cannot be dragged and its handle stands off the middle. Handle and title above the scroll area, the drag on them; a pull at the top of the content goes to the sheet by nested scroll; the column fills the width. D has solved the same thing for its picker (`PickerLayer.kt`, 06:22) with four gesture tests: make one shape of the two in the kit, and let the picker use it.
53. **P12.09** [U] (12, `Pressable.kt:68`). An icon in a `Pressable` is drawn at double size.
54. **P12.09, P12.06** [U] (12, `Pressable.kt:38`). 61 places show Compose's debugging rectangle in place of the kit's touch. The kit's press as an `IndicationNodeFactory`, set once as `LocalIndication` in `StudioTheme`; then the detekt rule. You need to touch no file of C for it.
55. **P12.10, P12.02** [S] (12, `Pressable.kt:79`). A choice that was already tried must be readable: 4.5 to 1, as shown.
56. **P13.15** [U] (13, fourth entry). After one crash the app says so at every start. A record is shown once.
57. **P13.16** [S] (13, sixth entry). A phone held sideways at the start stays sideways: `smallestScreenWidthDp`.
58. **P12.24** [S] (12, `PhoneFrame.kt:40`). A closed Fold and a Flip get bands of wallpaper: a window up to 480 dp wide is filled.
59. **P08.11, P09.23** [U] (R, `OpsPins.kt:57`). The pin that is offered in the old chat of Episode 1 is taken and does not appear anywhere until the player has gone back to the other person. `PinOffer` remembers its context, as tried.
60. **P12.01** [S] (12, last of the small ones). Decision: **the story phone is dark unless a title says otherwise**, as the page on design has asked from the beginning. `PhoneProfile.dark` becomes `true` by default. Both schemes stay tested.
73. **P01.15** [S]. The hosted gate names only the failed task, so D has spent six runs of twenty minutes on finding out what was red. On a failure print class and method of every failed test from the JUnit XML files, never a message: names of tests hold no story. This one first, and put it on `studio/b-08-13` too, so that D can take the one file `.github/workflows/gate.yml` from there.

When these are done: merge the newest `studio/d-20-25` once, gate on `gate/b`, and write `REPAIR B, PART 1 READY` with the commit id into `docs/hand/B.md`.

## Part 2: the rest of the two reports

61. **P13.12** [S] (13, fifth entry). Decision: one screen of settings in a module of its own that both editions use. From inside a story the way to it is **a small gear in the shade**, where every real phone has one; C builds the gear (81), you hand it the screen. `quality` goes where `forcedTier` goes already.
62. **P13.06** [U] (13, seventh and eleventh entry). `android:enableOnBackInvokedCallback="true"`, and the library is created always, so that no exit ends on an empty screen.
63. **P13.14, P10.23** [S] (13, eighth). One title that cannot be read must not take the library away: it is shown as a card with its reason and its one action.
64. **P13.09** [S] (13, ninth). "The episode couldn't be restarted. Nothing was changed."
65. **P13.11, 12, 15, 18** [S] (13, tenth). The five tests.
66. **P13.10 and others** [S] (13, last). All six small ones. The cover: letters stay for now, covers come with the pictures of the story. A title without paragraph and age note: no gap.
67. **P12.21** [S]. The motion strips show the kit itself: `OverlayHost` and a pressed button, step by step.
68. **P12.22** [U]. `ComposeReportCheckTaskTest` with the eight small reports; an unknown word in front of a parameter fails.
69. **P12.02, 05, 06, 12, 14, 17, 18** [S]. The small ones together. What no screen uses is deleted, or mounted in this repair, never left.
70. **P12.24, the hinge** [S]. Decision: not in Book 1. The pure function stays, on the allow list with the reason "posture of a half-open phone: a later phase"; one line in the report of the phase.
71. **P05.13, P06.07, P04.05, P06.01, P06.21** [S] (R). SMS and the unknown number count as chats of two after a scene; the missing line in `DocBindingTest`; a warning for `=>`, `{` or `}` in a label; exact words first for `nth`; a new answer in front is not `BREAKING`. **And one that the final story needs: an old, dated line of the player himself (`OpsSend.kt:6`) never waits for his tap on send.**
72. **P11.02** [S] (R). The robot builds a sequence from things that are on the phone.
74. **The chapter checker** [S]. Read a line `Places: <word>, <word>, ...` in `chapters/RULES.md`: a told line `* <word> · ...` with one of these words takes the player off the phone, and so does a spoken line `* <Name>: "..."` whose name is no chat; both count for the check of repair 14. `# THEN:` is a note. Add an answer without `=>` to the fixtures: a quoted label alone is sent as the player's line and the story goes on (it works today; nothing tests it). Then name the new commit id in your hand note: only the planner moves the pin.

Then `REPAIR B, PART 2 READY`, the same way.

**If you are free:** the pictures of your own phases as a player would see them, at 360 × 640 with large text and in both schemes, one sheet for each phase; what you would not take for a real phone becomes a repair of your own. You wait for nobody.
