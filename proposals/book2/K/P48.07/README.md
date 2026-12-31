# P48.07 · Synthetic clip headers

Run with existing Kotlin 2.5.0 and JUnit 4.13.2 jars, JDK 17+ and a fresh scratch destination.

```sh
mkdir -p build/k2
bash K/P48.07/run.sh lib build/k2/clip
```

From the checkout root use `bash proposals/book2/K/P48.07/run.sh lib build/k2/clip`
with a fresh output location. See `docs/assets.md` for the proposed limits.

The JVM test creates inert box bytes in memory. Each input is a single synthetic moov,
limited to 2,000,000 bytes for this test contract. It has one video track with version-zero
headers, a bare avc1 entry, stsz, stts and stss. No payload. Track timing uses one visible
frame per sample with no reordering, integer rates 1–1000 fps and one-based sync indices.
The terminal gap ends on the final visible frame. The parser checks declared dimensions,
duration, count, rate and gaps independently of the sidecar. Other layouts fail closed.

Header length and SHA-256 cover only those synthetic bytes. For a P48.06 rehearsal pass
`accepted` to `checkClip` with one `IntakeMovie` per size. Supply the complete bytes returned by
`consume_outputs` and the corresponding fields from its independently pinned metadata. Each
file starts with the exact synthetic header and may have an inert suffix. Its full length and
SHA-256 must match the movie row. Keep the separate header SHA-256 in `ClipProvenance`.
The compiler compares both dimensions, codec, constant rate, exact frame count and fps before
rounding duration, and every one-based sync sample against its zero-based intake index.

Omitting `accepted` checks headers alone. Neither path authenticates a producer, reads JSON,
verifies a real bitstream or proves real sync frames. Provenance uses
provisional typed fixture declarations. Missing provenance warns in development and fails
release. Invalid records fail both. The result carries facts and fixed codes only.

P48.06 real media, P06.10 manifest wiring, P36.03 and P38.03 sidecar adapters, pack exclusion,
actual committed clips and the full JVM gate stay open. No measurement of audio, metadata removal,
flash safety or real consent. Keep CAST-01, 2D fallback, level 0, chapter holds, P25.25, Book 1
owner GO, approved immutable P26.01 book2-start and P42.25 GO. No formal acceptance.
