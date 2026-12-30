# ADR-3052 · Save format 3

Accepted by the CTO on 29 December 2026 (`docs/book3/DECISIONS.md`, 41, 52, 53, 69, 72, 81 and 87). It adds to [ADR-0011](ADR-0004-save-policy.md).

## Decision

1. **A journal keeps what came of an input, never something to be judged again.** Of an answer that is the option, and the thing itself only
   where the option cannot say it; of a page or a statement the sentences that were signed; of an order the option it led to; of a proof the pin it passed for,
   the option, and how much patience was left. An update may move a limit, a name or a word, and what was accepted stays accepted. Only a journal
   may name a result: `Vm.apply` refuses an input that brings its own.
2. **Things are kept by name, never by their place in a list.** An evidence item, a file, a chat and a phone stand in the journal by their id. One that is gone is left out,
   and nothing else moves into its place. A message is kept by its row, never by its words, also where it lies on a table, under a claim or
   inside a phrase that he marked. Where several lines hold the words that a question asks for, it is the row of the line that he gave.
3. **What the player did for himself lies in `view.player`**: the phone he laid down and where, with the calls and the reels he has seen on it, looks, a half-written page, an order he is still laying,
   what he kept for himself, and how his line of a night lies (`night`). It is never in the world and never in the journal. Each field appears only once it is used.
   What was left of a running clock lies in the snapshot of the director, in the form of Phase 64 (`DirectorSnapshot.Clocks`).
4. **Two more things may be kept of a finished episode.** `EpisodeResult.edition` is the structure of the build in which he played it. `Carry.facts` is what he last saw
   of people and chats (`members`, `presence`, `names`, `threads`, as in P35.03 of Book 2), for each phone on its own. It stands in `Carry` because the next evening takes nothing
   from the one before but that, and a running evening saves only that (decision 87). Both are absent until somebody writes them, and a hash counts the facts only when they are there.
5. **Lineage, last writer and rehearsal are format 4.** Book 2 needs them for saves in the cloud (P44.03, P49.06). Nothing in this format is a guess at
   them. Whoever adds them: episodes that are replayed do not make a save the newer one.
6. **A finished evening stays when an update renames or removes a flag** (decision 81). Its answers must be the same, and every flag of then that
   some option still leaves behind. A flag that moved to another option takes the evening out: his answer would stand for something he never said.
   What cannot be seen: an update that renames a flag and swaps the options of the same question. Both at once look like a rename alone, so do not do both.

## What still holds words

Three places hold words of the story in a save file: `PinState.source`, the line that a granted pin points at, as in Book 1; `PlayerPin.part`, the words
that he marked himself; and the object of a look, `Intent.Look`. None of them is compared with the script when a save is read.

## Consequences

The codes of the journal stand in `ReplayCodes.kt`, one owner for each number, and a number is never used twice. Formats 1 and 2 are read and
raised; `HistoricalSaveTest` opens a real file of every number. After this format is closed a field may still be added if it is
absent when empty, and only before the first release. After that a new field is a new number, because an older app that meets a field it does not know
takes the file for a damaged one. Nobody meets that by going back: Android puts no older app over a newer one without taking its files away, and gives
the backup of a newer app to no older one. `ReleaseManifestAudit` refuses the one switch that would change this, `restoreAnyVersion`.

## Reversal

None without a loss: an older app refuses the number and leaves the file as it is.
