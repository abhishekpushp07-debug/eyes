# Restoring a thread list

Call `RevealedWorld.restoreThreadDelivery(earlier, cursor)` once for a restored director view. Use the director's saved reveal count. Supply settled history or the last compact checkpoint from **earlier episodes** of the same title and season. A thread's first and last visible items are enough to rebuild its row. The director's prefix excludes future messages, even when the VM has already built their thread. A scene or app at the cursor advances the delivery position without creating a conversation.

Seeds keep their original negative positions in episode one, including when the world rebuilds them at later episode starts. A repeated seed cannot displace a later live message. Zero marks the director's start, so a prior zero cursor must have no thread. This convention applies to this director adapter. The standalone reducer still accepts synthetic zero-based histories.

Keep the original committed cursor when a private message can be redelivered. Its source is known to the delivery checkpoint. Only the destination is visible in thread history. The adapter checks the position and destination and trusts the host for the original source. Without that cursor the row still restores, but a retry with a different source fails the reducer's conflict check. A saved notice belongs to the director. Restoring rows never publishes it or replays the arrival motion.

## JVM comparison

From the repository root use `LIB=/absolute/path/to/jars bash proposals/book2/F/P29.06/restore-check.sh`. Use the same Kotlin 2.5.0, kotlin-test, JUnit 4.13.2, Hamcrest 1.3 and JDK 21 setup as the delivery check. ROOT can point to a separate technical checkout and BASE to the directory containing the existing P29.06 src tree.

The check extracts the pinned director's prefix search, indexing, view guard and item lookup, plus the model and world declarations used by synthetic bubbles. It substitutes Kotlin read-only collections and omits unrelated fields and serialization. The fixture under check uses this reduced world. Production code under engine uses the engine types directly. The check also runs the existing birth and delivery tests.

The host must supply validated, ordered per-thread timelines, the matching episode and trustworthy prior history. Wiring playback, notification storage, list rendering, preexisting empty rows, passive alert policy and real episode verification remain open.
