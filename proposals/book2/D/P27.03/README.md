# P27.03 · Recordings on one resolved path

Supply one immutable episode path and keep the original source positions.
On opens the recorder. Context is a recording header, Scene is another @ header,
and Off closes the recorder. After Off, lines and notices are scene items marked
offRecord until the next header. Only take marks can enter a recording. A notice
from another thread has no body or speaker. Keep its marker out of voice binding.
Speech and speaker identity stay with the source path. Resolve each contact's
profile or title default before lowering.

Gap represents additional elapsed story time in milliseconds, excluding speech.
Only subsequent lines incur the answering speaker's pause. A notice adds no time.
Written seconds override calculated length. TimingInfo reports both when they
differ. Scale each mark once, rounding down to the millisecond without overflowing
a Long product. A zero natural duration keeps offsets at zero. Ties stay in order
for silent playback. Voice needs independently validated, strictly rising marks
inside the clip. The test bridge uses P27.18 and P27.19.

Run from a clean D root with JDK 21, the pinned source tree and nine existing
jars. The script keeps both P27.19 compiler outputs until the bridge checks
finish. For an existing verified build set RECORDER_CLASSES to the absolute
directory containing engine and app. An optional absolute output directory
retains the new classes for review.

```bash
BASE="$PWD/tech" LIB="$PWD/lib" bash proposals/book2/D/P27.03/verify.sh
```

Synthetic paths use the P27.02 definition and annotation fixtures with P27.04
speech pacing. Graph enumeration, compiler diagnostics and source mapping,
serialization, actual episode counts and real title playback remain open.
Only the never-stopped diagnostic is fixed by this pocket. Retain P27.02,
P04.13, P05.02, P25.25, Book 1 owner GO, immutable approved P26.01 and later
chapter holds. No integration, ledger or acceptance change.

## Divergence before recorder-on and recorder-off

The synthetic playback adapter snapshots each supplied route, resolves the
whole path and selects exactly one take of the requested thread. A missing,
ambiguous or malformed sibling blocks the group. Every spoken line retains its
route and reveal order. Notices and speech outside the take consume no marks.
Send the complete list of paths to P27.18 before choosing the authorized key.

The bridge maps only that exact key to a P27.19 track. Keep the returned track
while the take is authorized. Its VoicePath identity pairs the clip and the
track even when two branches have identical words and ticks. P27.19 must
reject a mismatch before retiring the active clip. Real graph enumeration and
media authorization remain open.

## Written length and file length

The synthetic host can request two views of one branch in `bindPaths`. Both
come from the same snapshot. Publish neither until every path passes P27.18.
Keep the writer's duration and offsets for the list and unvoiced recording.
Use the file's duration and approved speech marks for the transport that
controls the clip. Muting that transport keeps its checkpoint and the exact
selected message. A screen copy cannot choose a different timeline.

The test adapter keeps each notice at its written offset where possible.
If it would cross speech, move it only as far as the adjacent mark or the
file boundary. Equal offsets preserve source order. Notices have no tick,
voice, target or preview. This projection is provisional. The title and
interface still need a decision on displaying two different lengths.
The fixture uses synthetic message IDs and treats each spoken line as mine.
The real compiler and host must supply speaker and message identities.

`verify.sh` also runs the eight P27.18 binding tests. `LengthPlaybackTest`
checks an 11-second take with a 3-second clip and a 1-second take with an
8-second clip. The final mark can sit one millisecond before the end.
A mark at the end rejects the whole binding. The finished view seeks by
caption even past the written length. Live playback stops at the next mark
or the file end. Only the director can reveal the row.

## Opening a written search result on a longer clip

The host retains the written track with the selected VoicePath.
Index those original captions, offsets and message IDs. A finished search
result identifies one row on that take. Open its matching marked track
and tap the result's selectedRow. The projected offsets drive the cursor.
The index still reports the written duration and original story times.

IndexedPlaybackTest replays a synthetic one-second take with two identical
captions at zero, two neutral notices and a final caption. An eight-second
clip has marks at 200, 5000 and 7999 ms. The second notice shares the
5000 ms mark. Seeking, pausing at 5200, reselecting and muting restore
the second message. A stale menu or a sibling's grant cannot submit it.
The shorter path stops before that second caption. The same words spoken
after either stop enter narration only. The script above also runs
RecordingIndexTest against the joined engine.

This uses synthetic confirmed history. Bind the path only after validating
all routes. Never infer a path from equal words, timestamps or copied rows.
The host must supply immutable approved tracks, trustworthy message IDs
and the authorized clip. Real graph and chapter checks remain open.

IndexedPlaybackTest also swaps the selected history between two bound
takes with equal words, message IDs and marks. Seek the second duplicate
at 5000 ms or save while playing there. Let release put the original hit
back. Neither operation can return a usable old screen or checkpoint.
The queued-answer case reserves the twin clip inside the final sample.
Only a fresh lookup may claim it or answer the new opening.

For a failed save, keep two copies at 5000 ms and advance the clip to
5200 ms. Switch to the equal-looking twin in the final position getter
and throw. Put the first hit back during pause. Replay the menu and both
copies during stop and after withdrawal. Neither can publish a position,
answer or claim a grant. A fresh lookup starts at zero. Repeat with a
lost silence reply and require no release or replacement. The index
keeps its one-second written length in both cases.
