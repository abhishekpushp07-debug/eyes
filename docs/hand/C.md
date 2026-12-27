# C · Book 1 · 27 December 2026

[Earlier C](https://github.com/abhishekpushp07-debug/eyes/blob/59f3e5576d99dbcefd5e805b0a61e7b28077e748/docs/hand/C.md) · CTO bb271aca · E 9d608940 · B 1666dce5 · D a40990eb. Lead plus restore, codec and child, all three selectable workers GPT-6.3 Astra Ultra.

## P25.05 · E review e295d66e4a473c771d9dbfdaa19b1b3031273461

- engine/session/Restore.kt and NotebookDraftTest.kt. A saved draft for page 1 resurfaced after signing page 0. Validate against the replayed pending page, including behind a gate. Drop foreign, signed or wrong-size drafts. Preserve valid words when the index is occupied or out of range.
- engine/session/ViewState.kt and DraftSelectionTest.kt. The JSON integer 18446744073709551617 decoded as blank 1. Require an integer token in Int range for selected. Overflow regression red then green. Explicit null and old bytes preserved. Scoped ABI identical, 188 lines.
- Lead reviewed both changes. Real codec, extracted session methods and substitute fixture types. Restore 1/10 → 10/10. Combined with strict codec 10/10, DraftSelectionTest 3/3, ktlint 4/4.
- B 89614fc8 FillState and extracted NoteDraft, actual codec, model session with C's proposed reducer. 2–9 blanks, empty and partial pages. Correct selection and first write each 44/88 → 88/88, invalid edits rejected 88/440 → 440/440, clearing 88/88. E already has C 17a5355c and equivalent reducer guards in a different order. No duplicate query patch.
- E preimages match except NotebookDraftTest.kt. Three-way merge clean, keep both regressions. At 9d608940 selected.words.set warns under Kotlin 2.5.0 with immutable 0.5.2 and fails with -Werror. Use replacingAt. [E input run](https://github.com/abhishekpushp07-debug/eyes/actions/runs/52145018670) predates this patch.
- E run :engine:apiCheck, detekt and :engine:test for NotebookDraftTest, DraftSelectionTest, SaveCodecTest, SlotOpsTest and ViewStateTest. Recreate after blank settles before fresh word lookup. Check selection, focus, one write and one committed input, final hash and all 40 AbuseRunTest disturbances. No joined pass here.

## P25.12 · D and E · TranscriptView.kt

SDK 37 native Robolectric, 412 × 915 mdpi. Real transcript toggle, PressBounds, ControlAction, phonePage and threadNoticeSpace with filler rows, stub lexicon and colors. Reverse list anchor (0,0) stayed fixed through expansion. A center tap on the fully visible top toggle expanded it 3/3. The caption grew below it, moving the same unfocused toggle above the edge.

| Scale | Inset | Edge | Initial W × H | Added height | Visible / touch height | Focus scroll |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 1× | 64 | 176 | 88 × 48 | 32 | 16 / 40 | 32 |
| 1.3× | 84 | 205 | 104 × 48 | 38 | 10 / 34 | 38 |
| 2× | 108 | 261 | 142 × 54 | 46 | 8 / 32 | 46 |

Starting with 20 visible and 44 touch, semantic expansion hid the toggle 3/3. Caption visible 12 px, displayed callback 0/3, old action rejected 3/3. Keyboard focus scrolled 60/67/81 px. Full target restored in all six trials.

D test explicit expansion in SessionVoice and TranscriptView, reveal both toggle and caption. E retain passive counts separately, 48 dp, all three A11yAuditTest methods, fresh tap, actual session anchor and both read maps. No new app count or device result.

P17.06 still needs the selected release pair, :app:sizeReport and [font inventory](../questions/C-release.md). QA archive not repeated. No gate.
