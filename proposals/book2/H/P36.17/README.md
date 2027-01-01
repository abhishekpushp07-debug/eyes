# Image requests bounded by slot and budget

P36.17 is an isolated JVM proposal. Supply physical pixel bounds and viewport distances. Zero marks a
visible picture. The viewer requests one source region above 2× zoom. Call `duringTyping` for the next
picture on the decode worker.

Pass `SizedDecode.streamDecode(resolve) { bytes, request, grow -> … }` as the decoder of
`SizedDecode` or the isolated K69 `TierBuckets` test pair. Forward the exact live request
and the growth callback supplied by the tier. The request owns one temporary source charge.
An equal copy, a stale request or a second attempt cannot open a stream. Only explicit
growth through the tier's callback increases the backing allowance. Finish the codec and
all growth calls before returning. A retry starts a new load with a fresh request.
Build each `Picture` from the selected pack's URI, dimensions and full `ContentHash`.
Resolve by URI against the same verified parent revision without reading the payload.
Return `SizedDecode.Source(picture, length) { openStream() }` from that independent row.
Use its exact encoded byte count. A missing row, wrong URI, dimensions or digest, or a length
outside 1 through 450,000 bytes fails before source reservation and opening. This is the
P36.02 intake limit enforced at release by P36.03, independent of free memory.

The adapter reserves one array before opening. A refusal stays retryable. Return a fresh stream
for that row only. The reader must never retain or mutate the destination after read. The adapter
reads at most length plus one byte, closes before calling the codec and checks the full SHA-256.
Decode only the verified array and release it before returning. Missing, short, long or corrupt
data and I/O failures refund the charge and notify active bindings. Encoded bytes stay charged
through the codec and cannot pay for extra bitmap backing. Use grow for that backing separately.
Charge independent originals, reader buffers and scratch to their own pools while live.

For hosts already charging both original and copy, `SizedDecode.verifiedDecode` still copies
and checks supplied bytes. Keep the original stable during the copy. K69's separate
`packedDecode` adapter caps backing through a wrapper. The stream path preserves that
wrapper for the codec and charges the source through the request. Use one adapter per
load. A raw decoder performs no source checks.

Key viewport distances by `Picture.id`, including the hash,
so a new edition at the same URI and dimensions can replace old pixels at capacity. Retained and
in-flight requests for different editions are distinct. A repeated bind with identical content still
shares the decode. Recycle old bindings when changing editions.
The two-argument constructor preserves opaque names as viewport keys for non-pack callers.
A `pack://` key always requires the digest, including on the two-argument path.

For decoders that read every nth pixel starting at zero, use `request.sampleStep` on both axes.
It rounds up the larger ratio so the decoded raster fits the reserved box even when the source
dimensions do not divide evenly. Validate the source dimensions before allocating. For a tile,
apply the source region first and use the full-resolution step of one.

For bitmap decoders, supply `inspectRaster` with the returned width, height and hardware state.
Only opaque values such as test byte arrays omit this check. A non-tile can be smaller after sampling.
Tiles must match the requested dimensions exactly. A hardware bitmap is rejected when a shader
or the platform requires software. These mismatches discard the result before refunding the
reservation and report a broken image to active bindings. This includes a 9 × 8 raster returned
for an 8 × 8 request even when its 288-byte backing exceeds the 256-byte reservation.
An 8 × 8 view of that same backing has valid dimensions. A backing overrun alone or an
explicitly refused growth leaves the bind retryable without reporting a broken image.

## Reusable views

Create a `Binding` per view with the decode executor, a serial host executor and a synchronous display
callback. On that host publish the viewport, then call `bind` for each visible slot or `bindViewer`
for its screen or tile. Rebind on pan or zoom. Each pending delivery pins just its exact request.
Replacing the viewport cancels old deliveries, even if the picture has reappeared. A fresh binding
can join the same running decode. Displayed images stay pinned until `clear` or rebind.

The display callback must drop the previous reference before returning from `show(null)`. Calls to
clear or bind during detachment are ignored. Keep callbacks nonthrowing. Clear on recycle and before
host shutdown. A picture held by multiple views stays charged once until the last view releases it.
The raw slot and viewer functions are for short-lived reads. They conservatively pin all variants read
directly while the picture remains visible. If the viewport changes during a raw decode, the
retired read returns null. A fresh binding can still use its result without inheriting an old
pin. Use bindings for panning under tight limits.

For packed slots import `studio.media.image.bindIndexed` and call
`view.bindIndexed(previews, index, selected, picture, box, resolve) { slot = it }`.
Authenticate the selected physical row, index and URI lookup against the same revision first.
Resolve the exact picture URI independently to a P36.05 Asset in memory. Never derive a path
from that URI. The extension clears the previous ticket and installs a fresh slot before dispatch.
Keep lookup, preview decoding, detachment and installation synchronous and non-reentrant.
Installation only replaces the slot used by display and failure callbacks. Drop it on recycle.
Both the P36.05 index and the independent lookup must contain the exact selected image row.
An absent or different row, duplicate or unsorted index paths, lookup IOException, non-image,
invalid size or mismatch in source dimensions or full digest leaves the new slot broken.
Only a matching index can supply its preview. No worker runs for that bind. A missing or
malformed thumbnail alone still allows the full read.
Clear the view before using the ordinary P36.05 placeholder path. All cache fills, including
prefetches, still require a verified full decoder.

Pass the image to the installed slot's `complete` on success. Use
`onBroken` to call `complete(null, nowMs)` for an unreadable image. A decoder signals this with
null or an IOException, unless `grow` refused a reservation. Release partial work before returning
or throwing. Each active binding receives its result on the serial host, including when joining a
typing prefetch. Recycling or viewport replacement cancels undelivered failures. A rejected
dispatch, refused allocation or failed growth leaves the preview available for retry. Reserve
`show(null)` for detachment.

## Budget and checks

One owner admits reservations against both tier and aggregate limits. For a single non-image writer,
call `tryOtherBytes` with its total. For independent writers, create one long-lived `OtherPool` per
writer and call `tryBytes` with that writer's total. Exclude images and independently charged pools
from the combined total. A writer updates its own charge before growth and after shrinkage, including
returning to zero after final release. A refusal preserves the previous charge.
Reserve every extra chunk before allocation and release partial work on failure. Growth closes
when the decoder returns. Measurement and discard cannot extend or invalidate the reservation.
Supply a reader for the backing allocation and discard rejected results. A late overrun can be
refused for retention, but its transient peak has already occurred.

Forty-one tests use synthetic sources, JVM array lengths and controlled queues. They include
a twelve-picture scroll, the 122,880-byte exact fit and excesses of 1, 2,304 and 6,400 bytes. The host
tests reject a 321-byte backing on a 320-byte reservation and refund 32 bytes for a 288-byte backing.
Even with a spare byte available, a late growth request during measurement cannot cover the
overrun. A late request during discard cannot suppress the broken-image callback.
The host tests also share a tile while a second visible image stays pinned, reject a pan at capacity, then resume
after the last old tile release. A rejected host delivery frees its pin for other pools.
The picture leaves and returns during an 8 × 8 slot or tile decode, or inside the host's display
callback. A binding joins the original read. It alone holds the 288-byte result, leaving 32 bytes free.
Panning replaces it with a new tile within the same 320-byte peak.
Two tests cover unreadable images, including a shared I/O failure with a real P36.05 preview slot
and a cancelled null result. A pending error cannot pin a later successful read.
One headless JVM test generates a 2048 × 2048 PNG in memory and uses separate host and worker threads. It samples
a 128 × 128 bubble during typing, reuses that read for display and reads only a 64 × 64 corner at 3×.
It checks pixel positions and charges the actual 65,536 and 16,384 byte integer array backings.
Another scrolls twelve distinct 2048 × 1024 PNGs out and back with three visible and one prefetched.
For a 150 × 75 request, step 14 gives 147 × 74 pixels. A step of 13 would have given 158 × 79.
Each read returns 1,488 bytes of its 45,000-byte reservation. The peak including reservations is
175,536 of 180,000 bytes, with 174,048 retained at the end. Eight pictures decode twice and four once.
Two 8 × 8 PNGs with a shared URI and different hashes replace one another at a 256-byte limit.
Each edition reuses its own decoded image. A stale PNG and a current PNG with an appended zero
both fail before the codec runs. A typing retry decodes once from the verified copy even when
the original buffer is cleared, then serves a bound view at 256 bytes. One extra byte is refused
until release. The measured peak counts the cache reservations.
A missing reader, truncated header and mismatched dimensions each report a broken image, release
the reservation and allow the next bind to retry. The stride test covers a short axis that needs
a larger step and a source with an Int.MAX_VALUE dimension.
For an 8 × 8 request, 9 × 7 and 7 × 9 buffers each fit in 256 bytes but exceed one axis. Both
are refused, along with a 7 × 7 result for an 8 × 8 tile. A hardware-state double exercises
platform and shader refusals, the retained charge during discard and the software retry.

The stream tests charge a 32-byte original, a 32-byte snapshot and 256 decoded bytes against
320 aggregate bytes. One additional peer byte prevents opening. The codec's unapproved
288-byte backing is discarded. A typing retry shares one 256-byte result with a view.
Seven invalid parent selections include 450,001 bytes with spare budget. Short reads, an extra
byte and same-length corruption precede a successful one-byte-at-a-time read. Another test
wraps the growth function and allows one 32-byte source charge plus a separate 32-byte
approval for a 288-byte result. A second copy would fit but cannot open.

The indexed tests pair preview value 11 with an independently valid stale edition (22)
at the same URI and 8 × 8 dimensions. Separate binds displayed 22 after the fade. The joined
bind queues nothing, retires a pending delivery and releases a held image on rejection.
The retry peaks at 257 bytes with one encoded byte. Even when selection and lookup agree,
a stale index used to queue another read. It now retires the pending delivery and queues none.
An empty index, a physical alias, a digest differing only at the last digit and missing metadata
also fail. A matching row with a missing thumbnail passes.

The JDK reader is test-only. The earlier PNG tests measure decoded pixel buffers only.
A real authenticated resolver, Android bitmap allocationByteCount, hardware residency,
device scheduling, physical transient peaks and production pool integration remain unverified.

## Reproduce the isolated JVM check

Run in Bash from the proposal root with JDK 21. Set LIB to an absolute directory containing the
Kotlin 2.5.0 embeddable compiler and its runtime, kotlin-stdlib-2.5.0.jar, junit-4.13.2.jar and
hamcrest-core-1.3.jar. The sources target JVM 17. Use the existing kernel
`Hash.kt` source from the same checkout.

```bash
set -eu
base=proposals/book2/H
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
jvm=(java -XX:ActiveProcessorCount=2 -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -Xmx320m -Djava.awt.headless=true)
"${jvm[@]}" -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
  -jvm-target 17 -classpath "$cp" -d "$out" "$base/P36.17/src" "$base/P36.05/src/main" \
  kernel/src/main/kotlin/studio/kernel/Hash.kt
"${jvm[@]}" -cp "$out:$cp" org.junit.runner.JUnitCore studio.media.SizedDecodeTest
```
