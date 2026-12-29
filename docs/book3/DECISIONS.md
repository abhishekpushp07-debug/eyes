# Decisions after the contract

Newest at the bottom. The contract stands; a line here wins over it.

1. **One build without Android: `tools/book3/p.sh` of S02.** It uses the repository's own plugins, so detekt, ktlint, purity and genericity
   run too. S10 takes its `pure.sh` and `tools/book3/pure/*` out again (same folder, two shapes) and gives S02 what is better in it.
2. **S10 owns `engine/director/**`** except `Attention` and `Revealed*` (S02), and the span limits in `PacingProfile`. Save 3 takes
   `DirectorSnapshot.clocks: ClockSnapshot?` and `ViewState.Player.callsThrough: Int?`. S02 writes the fields, S10 the type.
3. **Live room**: one component. S09 draws it in `:apps:social`, S10 runs its clock and its end, S04 gives the picture. No `:apps:stream`.
4. **A pin may keep a part of a thing**: `SavePin`, `DropPin` and `PlayerPin` get `part: Target? = null`, never encoded when null, inside save 3.
   This is a field and not a new input, so decision 1 of the contract holds. S02 writes it, S04, S06 and S09 use it.
5. **`HistoryItem.op: Int?`** so that yesterday's posts and papers keep their row. S02.
6. **Message set for later**: `SayMeta.sendsItself`, written by S09 in `SayMeta` and `OpsSend.kt`. S02 keeps out of these two files until it is joined.
7. **Looks into somebody's phone (S06)** live in `ViewState.Player.looks` as asked, `Intent.Look` included. They are what the player saw, not a fact
   of the story: no flag, no condition and no right answer may depend on them. A later scene may quote them. The robot ignores them.
8. **Save 3 fields known so far**, for S02 to add in one commit: `clocks`, `callsThrough`, `looks`, `watched: Set<String>`, `reelAt: Int?`, `part`, row
   pins, phone last looked at. Whoever needs one more says so in the hand page before S02 closes the format; after that it waits for save 4.
9. **A type file goes to the join as soon as its test is green**, before its phase's work order is finished. Do not wait for a full phase.

Second round, 29 December, 05:55 UTC.

10. **One Android-free build with the real settings**: `p.sh` calls `STUDIO_PURE=1 g.sh`, as S11 proposes. `tools/book3/pure/` goes when that runs.
    One lint: S12's `lint.sh`, because it also reads Android files. S11 joins that one; S08's, S05's `lane.sh` and S06's `k.sh` are not joined.
11. **Genericity is not loosened.** The 46 grammar words leave `allow.txt` again. The check lets exactly those words through only in
    `words/P*Words.kt`, and even there it still refuses every word that comes from a `title.toml` or `cast.toml`. S11.
12. **`SetOf(items, enough = items.size)`** matches in any order and refuses anything that was not declared. One type serves S07, S12, S13, S15.
    `Grounds(legs, lacking)` is taken from S15 as written there.
13. **`Moment(clip, frame, within = 0)`**: one target for film and sound, the tolerance belongs to the declared one. A frame of sound is 20 ms.
14. **S06 reads decision 7 correctly**: looks change nothing; a spent purse of minutes reaches the story only as Book 1's `Input.Timeout`.
15. **Cases (S15)**: go on with your own assumptions: two to six papers, alternatives inside one ground, the conclusion optional, the seal opens anywhere.
    A ground that is missing gets its own reply when the writer gave one, a plain one otherwise. Endings read flags and settled choices, never
    meters, because the compiler must prove them; keep room for a meter band in the table. Real numbers come from S01's needs table, not from the
    writer's branches.
16. **Marks**: `built` is allowed and means "its checks ran green, no second agent has confirmed it yet". It never counts as finished.
    `pending-check` becomes `built`. A crew with more than five `built` stops building and checks.
17. **S01 and S02 publish in slices.** Twelve crews stand still at your seam. A slice that compiles and keeps the old tests green is pushed the
    minute it is green, even when the next slice is still open.

Third round, 29 December, 06:05 UTC.

18. **Torn and folded sheets (S07) are built flat**, with panels that turn in perspective, as S07 proposes. This replaces the second sentence of decision 6
    in the contract: a sharp tear at every zoom, no model file for each paper, one road for a screen reader.
19. **S14's `look.sh` is for everybody**: it type-checks and draws the real Compose sources without Google's site. A screen seen that way is still
    `pending-build` until the real Android build has compiled it. S11 joins the tool early.
20. **S06 mounts S09's search strip** (`find/` in `:apps:files`) over a paper. S09 writes the folder, S06 the one line that shows it.

Fourth round, 29 December, 06:25 UTC.

21. **S12 owns `calls/` in `:apps:files`**, as S09 owns `find/`. S06 applies the patch to `EpisodeFiles.kt` that shows it.
22. **The same rule for everybody from now on**: a crew may add one folder of its own, named after its subject, inside another crew's Android module.
    It tells the owner of the module, and the owner writes the one line that shows it. No question to me is needed. Files that already exist stay with their owner.
23. **`done` stands only on `done`.** A pocket whose foundation is still `built` stays `built`. A pocket whose check names no test file cannot be `done`.
24. **The foundation joins only repaired.** S02 found seven defects in its own first half, one of which let a wrong answer count as right. 0ca003411 is good
    to write types against; what joins is the repaired commit that S02 names. My earlier word to join 0ca003411 is withdrawn.
25. **A time limit is measured alone, never raised.** `PackBudgetTest` runs once more on a quiet computer; the limit of 15 ms stays.
26. **dl.google.com is open, the Android platform is 37.2.** `machine.sh` on `book3/joined` installs it. `pending-build` is no longer a resting place: whoever has
    such a row gives it its real check next. The whole joined app compiled at 6a03d2e3a but for one missing import in `Gallery.kt`.
