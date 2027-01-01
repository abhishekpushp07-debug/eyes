# P48.11 · Clip viewer contract

Isolated Kotlin/JVM draft for `:apps:evidence`. From the checkpoint root with JDK 17+
and the existing Kotlin 2.5.0, coroutines 1.11.0 and JUnit 4.13.2 jars in `lib/`, run

```sh
bash K/P48.11/run.sh lib build-clip-viewer
```

Use `proposals/book2/K` in a checkout and choose a fresh output directory. The script
compiles the P48.03 API and fake with scratch Surface and AssetId signatures.

Create one serialized viewer per route and surface lifetime. Attach the borrowed
surface once. Forward a delayed Ready to onReady(). Supply the host's first presented
evidence frame to drawFrame and keep showing the poster while it returns POSTER.
Ready alone cannot certify presentation. For 2D stills pass the matching timeline
frame even when the image comes from a nearby still. Start playback by explicit tap.
Close on disposal. Retain resumePoint() for the same route and content revision. It
uses the last draw, ignores size availability and rejects a changed asset, frame
count or rate. The host must discard a bookmark on a revision change.

The first close retires the viewer immediately. If playback close throws, retain
the viewer for a later explicit close after repair. This retries only the original
playback. Its controls stay inert, its poster stays up and the last draw stays
bookmarked. A close from an Ended observer discards the returning frame or speed
change. Nested closes and closes after a normal return do nothing. A failure
handled entirely below the playback API remains the host's responsibility.

The ten-second check observes both flows across 1,200 draw samples. It measures
progress emissions only. Closing is checked against the fake playback owner. Real
decoder leasing, playback, presentation callbacks, Android composition counts, the
black viewer and poster transition, route wiring, evidence and info actions, caption
overlay, sound preference and translation remain open. The SHOT set still needs
playing with words, paused controls, upright and wide clips and font scale 2.0.
The named forms and gestures references were unavailable at the technical pin
`5318a2bce38e7d2a08aaed51390d89613e977155`.

Keep P48.05, P48.10, P19.05, P24.17, P38.08 and P38.14 open. Preserve the F0 minor
and translation decisions, level 0, 2D stills, CAST-01, LOG_ROW, P25.25, Book 1 GO,
approved immutable P26.01, P26.25, independent P35 and P42 reviews, P42.25 GO and
P50 owner GO. JVM and SHOT remain unverified for acceptance.
