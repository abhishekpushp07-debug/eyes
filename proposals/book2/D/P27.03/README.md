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
jars. The script keeps both P27.19 compiler outputs until the five checks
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
