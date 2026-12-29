# The 175-phase roadmap against what we have built · 30 December 2026

The owner asked for it before anything is changed: every one of the 625 requirements that the second roadmap (branch `roadmap/eyes-175-v2`, `docs/roadmap-175/03-consequences.csv`) sets for Phases 51 to 75, held
against the code on the fifteen crew branches as they lay at the pause. Eight readers looked for the work, eight sceptics tried to refute every gap and opened the rows called full. Nothing was built or run for it.

**The numbers are not the same work.** Row P53.09 of the roadmap and our pocket P53.09 are two different things. Our ledger, our commits and our work orders keep their own numbers (decision 93). `roadmap/map.csv` says for
each roadmap row where the work really lies: verdict, our pockets, crew, file, test, our mark and what is lacking. Each crew reads only `roadmap/sNN.md`.

| Phase | Full | Partial | Missing | Other on purpose | Blocked |
|---|---|---|---|---|---|
| 51 | 9 | 10 | 2 | 1 | 3 |
| 52 | 14 | 7 | 1 | 1 | 2 |
| 53 | 17 | 6 | 0 | 1 | 1 |
| 54 | 12 | 11 | 1 | 1 | 0 |
| 55 | 7 | 10 | 2 | 0 | 6 |
| 56 | 2 | 10 | 1 | 0 | 12 |
| 57 | 14 | 9 | 0 | 1 | 1 |
| 58 | 17 | 8 | 0 | 0 | 0 |
| 59 | 16 | 6 | 0 | 1 | 2 |
| 60 | 3 | 10 | 1 | 0 | 11 |
| 61 | 19 | 5 | 0 | 0 | 1 |
| 62 | 15 | 7 | 1 | 0 | 2 |
| 63 | 15 | 8 | 0 | 1 | 1 |
| 64 | 9 | 11 | 1 | 1 | 3 |
| 65 | 15 | 8 | 1 | 0 | 1 |
| 66 | 3 | 11 | 1 | 0 | 10 |
| 67 | 14 | 9 | 2 | 0 | 0 |
| 68 | 14 | 5 | 1 | 2 | 3 |
| 69 | 6 | 11 | 0 | 0 | 8 |
| 70 | 12 | 10 | 2 | 0 | 1 |
| 71 | 8 | 11 | 3 | 1 | 2 |
| 72 | 12 | 11 | 0 | 0 | 2 |
| 73 | 5 | 11 | 8 | 0 | 1 |
| 74 | 0 | 12 | 1 | 0 | 12 |
| 75 | 2 | 10 | 0 | 1 | 12 |
| all | 260 | 227 | 29 | 12 | 97 |

*Full*: code and a test that asserts it lie on a crew branch; about 90 of the 260 were also checked by a second agent, the others are only `built`. *Partial*: a part is lacking. *Missing*: no code. *Other on purpose*: we decided
otherwise, see decision 95. *Blocked*: a phone, people, the story, Book 2 or a signature is lacking.

185 gaps: 36 serious, 93 normal, 56 small. None of them asks for a working thing to be built anew.

## What the 36 serious ones come down to

1. **Finished and not reachable.** The field scenes (65), the timeline (67), the hearing (70) and the statement (71) are written and tested as pieces, but their wiring in the app is an empty object; the opening film (56), the last seconds and the names (73) and
   the keep buttons of a film (54) have no caller either. No player can meet them. Decision 94.
2. **A player who is stuck.** A scene in an app of kind `external` has no page (53); a wall asks for an answer that no button gives (54); a wall is forgotten when the app is killed (54).
3. **A writer who loses work.** The move-in of chapters: power cut, line ends, a missing `title.toml`, a doubled chapter, "tonight" said when it is not true (55).
4. **Phones that are not apart yet.** Counts, notices, search and pins of each phone lie in a patch nobody has compiled (52).
5. **Papers and endings.** Pleas, the objection with its clock, the signed page after an update (70, 71); the second drawer, who may write in an epilogue, seen credits (73).
6. **Gates that can never say yes.** Nobody writes `through.json`, `endings.json`, `media.json` (60, 75). One rule for open needs is written three times (55, 66, 69). Decision 96.
