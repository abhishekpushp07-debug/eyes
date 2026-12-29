# ADR-3052 · Save format 3

Accepted by the CTO on 29 December 2026 (`docs/book3/DECISIONS.md`, 41, 52, 53, 69 and 72). It adds to [ADR-0011](ADR-0004-save-policy.md).

## Decision

1. **A journal keeps what came of an input, never something to be judged again.** Of an answer that is the option, and the thing itself only
   where the option cannot say it; of a page or a statement the sentences that were signed; of an order the option it led to. An
   update may move a limit, a name or a word, and what was accepted stays accepted.
2. **Things are kept by name, never by their place in a list.** An evidence item, a file, a chat and a phone stand in the journal by their id. One that is gone is left out,
   and nothing else moves into its place.
3. **What the player did for himself lies in `view.player`**: the phone he laid down and where, looks, a half-written page, an order he is still laying,
   what he kept for himself. It is never in the world and never in the journal. Each field appears only once it is used.
4. **A finished episode may keep two more things.** `edition` is the structure of the build in which he played it. `facts` is what he last saw of people and chats
   (`members`, `presence`, `names`, `threads`, as in P35.03 of Book 2), for each phone on its own. Both are absent until somebody writes them.
5. **Lineage, last writer and rehearsal are format 4.** Book 2 needs them for saves in the cloud (P44.03, P49.06). Nothing in this format is a guess at
   them. Whoever adds them: episodes that are replayed do not make a save the newer one.

## Consequences

The codes of the journal stand in `ReplayCodes.kt`, one owner for each number, and a number is never used twice. Formats 1 and 2 are read and
raised; `HistoricalSaveTest` opens a real file of every number. After this format is closed a field may still be added if it is
absent when empty, and only before the first release. After that a new field is a new number, because an older app that meets a field it does not know
takes the file for a damaged one.

## Reversal

None without a loss: an older app refuses the number and leaves the file as it is.
