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
