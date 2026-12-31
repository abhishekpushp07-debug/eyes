# Playback regression checks

Use Python 3 and Java 21. Prepare the 26-file P33.07 V4 event slice first.
Use the same isolated Kotlin 2.5 and JUnit classpath. Verify the checkout
and all inputs externally. Supply the four technical files in the order
below and the eight proposal sources by filename.

```sh
python3 check.py "$SLICE" "$JARS" Item.kt World.kt Emit.kt Director.kt \
  Streams.kt StreamCue.kt StreamBinding.kt ResolvedStream.kt \
  StreamSelector.kt TypedStream.kt StreamPlayback.kt StreamPlaybackTest.kt
```

Expect six JUnit tests. The runner extracts event declarations into a temporary
directory and uses standard lists in place of persistent lists. Fixtures use
synthetic events and fresh director input. They do not exercise a VM or save
codec. Exact mid-caption restoration remains open.

Re-resolve the definition and title fields for every replacement. The JVM
bridge assumes a current definition and immutable operations. Supply only
accepted events and a single current director publication for that playback.
Partial beats require the focused unlocked thread and an eligible narration.
Never relabel an earlier release or carry a progress token across starts.
