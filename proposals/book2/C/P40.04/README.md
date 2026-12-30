# P40.04 · What this player already knows

Run from this directory with Kotlin 2.x and JDK 17 or later.

```sh
kotlinc ../P40.02/Interaction.kt ../P40.02/Skill.kt *.kt -d /tmp/book.jar
kotlin -classpath /tmp/book.jar studio.ui.phone.SkillBookTestKt
```

Use one private folder per player and studio, beside the story saves. Open one handle per title.
The JVM adapter serializes handles in one process. Run it off the UI thread on storage that supports
atomic replacement. A story reset leaves guidance.properties in place. Only forgetAll clears it.

Call begin once on opening the primary skill's question. Even an untouched opening spends the
first-use allowance. It does not add a tip. Record one event for the primary skill per outcome.
A miss or assisted success adds a local tip without consuming firstTime. A demonstration or unaided
success shares the learnt bit across titles. Only a demonstration sets shown. For a known skill
with no demonstration, consider the coach from stuck level two. Apply timing and comfort policy
before claim, which rechecks the book. Explicit showAgain reopens demonstrations without restoring
the first-use allowance or erasing attempts.

If an acknowledgement can be lost, retain one `val outcome = book.Outcome(skill, event)`
for that accepted answer on the serialized writer. Use `outcome.submit(selectedBook)`
instead of `record`. Selection must still be the original handle. The first attempt
writes the event and a random receipt in the same atomic replacement. Check
`outcome.confirmed(selectedBook)` after a lost reply, including after reopening the
same player directory and title. This reads only. A newer replay remains available.

Keep one outstanding outcome per title. The next ticketed write for that title
replaces its receipt. A missing receipt, failed read or different selection cannot
establish a commit. Never retry by minting a new ticket or calling `record`.
Discard pending work on forget. Tickets live in memory only. Recovery after a
process restart and guaranteed delivery of an interrupted write remain open.

Older books used `opened.<skill>` and `again.<skill>` for studio-wide flags.
Read both key layouts. A demonstration or unaided answer consumes the
replay request under both layouts. Other unknown keys survive these edits.

P40.20 can retain skills from finished episodes after a local install with
no book. `rememberFinished` adds only the studio learnt bits in one atomic
replacement. Repeating the same set keeps misses, replay requests, shown
flags and done counts intact. Never pass an offer or review result here.

The test records the primary skill of a mixed question using only the model.
Equal SHA-256 digests cover two synthetic story files with different books.
Real save and world hashes, host storage and reset wiring, restoration, device checks and gates
remain open. This draft does not collect help statistics or infer assistance from a selection.
