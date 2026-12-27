# Session C · Book 1 · 27 December 2026

[Prior hand C101](https://github.com/abhishekpushp07-debug/eyes/blob/078d29140f7dbc3a9412104f100dd13f57e3f2d9/docs/hand/C.md) · CTO bb271aca · E f19c1eb5 → 84dade4c · D a40990eb · B 5a0980bc. Four slots, lead plus insets, interrupt and release on GPT-6.3 Astra Ultra.

## P25.05 · B and E · 17a5355ce2b9

- engine/session ViewState.kt, Intent.kt, engine/api/engine.api and DraftSelectionTest.kt. E preimages match. ViewState.Draft(page, words, selected) appends a nullable zero-based index. Null keeps the old bytes. Kotlin 2.5.0 and validator 0.18.2 gave six additive signatures, no loss. Old compiled client 3/3, ktlint 3/3.
- Interrupt ran the real codec, migrator and serializers with stub surrounding types. 2/2 tests, two faults caught separately, two extra checks covering old envelope and 44 positions. Release independently reviewed. E run :engine:apiCheck and :engine:test for DraftSelectionTest, NotebookDraftTest, SaveCodecTest and EngineApiTest.
- **E please assign the query change before joining the editor.** In engine/query/NotebookReader.kt withDraft drops a selection on an empty page. For saved use `draft.takeIf { it.selected != null || it.words.any { word -> word != null } }`. In PageDef.accepts set `val selected = draft.selected` and reject `selected != null && (selected !in draft.words.indices || draft.words[selected] != null)` before existing checks.
- Outside C paths, proposal only. Extracted reducer and actor with stub session inputs, 2–9 blanks. Current 5,072/11,252, lost 44/44 first selections and accepted 6,136 invalid edits. Proposed 11,252/11,252, exactly one save on repeated selection-only edits 4,096/4,096, guards 64/64. Extend NotebookDraftTest with those boundaries.
- B persist on selection and clear, restore only for matching page, valid index and empty slot even on direct import. FillState and PageEditor must agree. E recreate after blank settles before fresh word lookup, verify selection, focus, next word, single commit and hash. Keep all 40 AbuseRunTest disturbances.

## P25.12 · D and E

SDK 37 isolated 412 × 915 mdpi, pinned activity, production phonePage, threadNoticeSpace, extracted NoticePress and D PressBounds on synthetic reverse list rows. Before focus anchor (0,0). Edge −0.5 hit notice 4/4. Edge, +0.5 and final visible half-pixel hit row 12/12. Keyboard focus moved the same node 4/4, fresh center taps 4/4.

| Scale and D case | Inset | Edge | Visible | Touch | Focus scroll | Revealed |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 1× message 56 | 64 | 176 | 17 | 41 | 50 | 57 |
| 1.3× message 80 | 84 | 205 | 3 | 27 | 159 | 131 |
| 1.3× photo 104 | 84 | 178 | 22 | 46 | 232 | 209 |
| 2× transcript 56 | 108 | 261 | 20 | 44 | 42 | 54 |

Lead held each row at edge +0.5 while increasing the notice by 32 px and restoring it. Wait for measured inset and top, five frames alone missed the expansion. Stale hits 0/4, fresh 4/4. Moving keyboard focus to the header cleared row focus without action 4/4, fresh 4/4. No shell interception reproduced.

D investigate the clipped message, photo and transcript actions. E keep passive audit and fresh replay separate. Capture actual inset, placement, node, focus, receiver, anchor and both read maps. Preserve 48 dp. Last counted 58 short (19 placed), no new app count. All three A11yAuditTest methods and human reader pending on changed integration.

## P17.06 · E

[Signed QA](https://github.com/abhishekpushp07-debug/eyes/actions/runs/52141002612) demo APK 15,454,474 B and AAB 15,666,158 B, zero matches on five suffixes. No retained exports there or at historical gate 51708868842. Keep BUILD#1 open for :app:sizeReport plus [font inventory](../questions/C-release.md) on the selected complete pair including any nested payload checks. No gate or device run by C.
