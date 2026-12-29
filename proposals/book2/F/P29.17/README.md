# Search across messengers

This is an isolated JVM draft. The shared ranker change needs separate review before integration.
Run `LIB=/path/to/jars bash proposals/book2/F/P29.17/check.sh` from the reference checkout with JDK 21,
GNU patch, Kotlin 2.5.0 embeddable and runtime, JUnit 4.13.2 and Hamcrest Core 1.3. Set `ROOT` if the
unmodified reference checkout is elsewhere. The check compiles the pinned index, query, kernel and
benchmark helper. It extracts the relevant model, world, inventory and VM declarations, omits
serialization and uses Kotlin read-only collections in place of persistent ones.
Tests construct the projection from synthetic components. They exercise inventory save and drop without
running a VM step or a save codec. The season has 5,000 fourteen-word rows. All match the three-term
query. JUnit runs with synchronous JIT compilation (`-Xbatch`). The median includes host lookup
and service ordering over 31 runs after 15 warmups.

The harness applies `Rank.kt.patch` only to a temporary copy. For unquoted multiword searches on fields
of up to 64 tokens, a bit per position records matching offsets. Shifting and intersecting the exact
matches keeps track of consecutive words, including repeated terms. Longer fields and quoted phrases
keep the original implementation. A second JVM compares every rank, miss and offset against the
unmodified ranker compiled in a separate package. The cases cover prefix collisions, repeated tokens,
reversed order and the 63, 64 and 65 token boundaries.

Build one AppFilter per validated cast. Supply service thread IDs from direct peer classification.
Index only revealed fields under their full EpisodeKey and thread. Rebuild on branch or slot changes.
Publish a fresh `view(index, world)` for each reveal, inventory update and restore, even when the same
objects are reused. The host must dispatch gestures through its current view. Keep the original AppHit
or MessageRoute until dispatch. A newly installed view rejects the previous view's hits and actions.
Disposing a view remains the host's responsibility.

Use the returned app label and icon, falling back to its kind glyph. Pass the selected app ID or null for
both. Existing filters intersect this choice. A time-only search keeps chronological order.
Resolve a hit with message or a held pin with open. Both require one matching revealed message or
history field. Live items must also resolve to one bubble in the exact thread. Navigate to the returned
app, episode, thread and sequence. Archives are read-only. Use save, answer and present for VM requests.
The VM retains sole authority over inventory, interaction, proof matching and reuse.

Real mini data, director publication, full VM resolution, service classification, Android rendering,
picker navigation, actual store restore and device timings remain open.
