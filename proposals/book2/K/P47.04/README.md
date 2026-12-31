# P47.04 · Decode bounds by base device tier

Isolated JVM draft for `:media`. Reuse one H P36.17 SizedDecode cache with its
distance ordering, visibility pins, in-flight reservations and backing measurement.
Table values are provisional pixel ceilings, with 12/24/48/80 MiB matching P47.05
decoded-picture shares. Use the base tier, independent of battery saver.

Pass stable revision-qualified image IDs, original source dimensions and the P19.02
physical target. For backdrops pass the P47.03 target once. The slot cap only reduces
it further. Up to 2× use ViewerRest. Above 2× use the clipped source tile.
Update viewport distances before reads, pinning visible IDs at zero. A viewport
change during a slot or tile read retires that read, even if the same ID returns.
Retry a null result from the current viewport. Drop raw references when the picture
leaves. While it stays visible, all variants returned to raw callers stay pinned.
Keep binding, worker and prefetch integration open. Charge other pools together
before growth. The decoder
must reserve every extra byte via grow before allocation and free partial work on
failure. Late size rejection prevents retention but cannot undo a transient peak.

Supply inspectRaster from the returned image, independently of the request. H verifies
actual raster bounds, exact clipped tile dimensions and whether hardware is permitted.
It discards a rejected image once and refunds the reservation. An IOException from
decode also refunds growth and leaves the same request available for a fresh read.

The simultaneous failure test asks Lite for a 1024 × 1024 viewer image. A 1025 × 1024
raster exceeds both the dimensions and the 4,194,304-byte reservation. The raw call
returns null and refunds the charge. Replaying the same request on a separate P36.17
binding reports one broken image, while excess bytes alone give a silent miss.
A subsequent valid read succeeds. This synthetic binding uses synchronous executors.

Use sha256sum, JDK 17+, existing Kotlin 2.5.0 and JUnit 4.13.2 jars, a fresh output path and
H at 13e7e4112c43cd6f024339af9e7517125f7e4c0b. Pass the kernel Hash.kt from technical
reference 5318a2bce38e7d2a08aaed51390d89613e977155 as the fourth argument. Both sources
are checked before compilation. Only the P47.02 enum is projected.

```bash
bash K/P47.04/run.sh lib build-buckets \
  "$H/proposals/book2/H/P36.17/src/main/kotlin/studio/media/image/SizedDecode.kt" "$KERNEL_HASH"
```

The H94 simultaneous raster and backing failure above remains a regression case. The
admitted charge is no proof of the physical allocation peak. For packed pictures use
the full content hash, revision-qualified visibility ID and `TierBuckets.packedDecode`.
Keep the source buffer charged to its own pool before the read and throughout its life.
Supply its byte count only for an exact match of URI, size and digest against a trusted
index. This legacy array API cannot independently authenticate that index. The original
array must be stable during the copy. It is exposed as a stream without copying it first.
A length mismatch prevents reading the returned bytes. A hash mismatch prevents decoding. Read only the checked copy in the
callback and release it before returning. Every additional allocation, including
backing beyond four bytes per requested pixel, still needs its own grow approval.

The 18 tests include a one-byte content error and a matching retry on Lite. The private
copy survives a change to the original buffer. The viewer keeps 4,194,304 bytes after
the three-byte copy is released. For an 8 × 8 bubble the 256-byte output, 1,024-byte
source and 1,024-byte verification copy fit in 2,304 bytes. One extra peer byte blocks
the read. The cache peak is 1,280, then 256 remain charged to the cache. Actual pack
reads, physical allocation measurement and production wiring remain open.

Pass the original grow callback through to packedDecode. A substituted callback lacks
the K backing guard and the array read stops. Serialize growth calls and
finish them before returning an image. Only approved decoder growth adds to the
backing allowance. H measures the image once and discards it on invalid size. The
adapter signals zero valid bytes for a result beyond that allowance. It never trims
a measured allocation down to the limit. A failed grow still disqualifies the result.

An 8 × 8 output with 288 bytes of backing needs 32 more bytes. Zero or 31 approved
bytes cause rejection, refund and a fresh read. Two approvals of 16 bytes suffice.
A 33-byte request with only 32 free fails. In the undeclared case, 2,336 bytes of
payload can already coexist under a 2,304-byte limit. Rejection prevents retention.
The decoder must still request growth before allocating the extra bytes.

For a new stream host pass SizedDecode.streamDecode directly to TierBuckets. Resolve
the row independently by URI and supply a fresh opener. Both routes keep the exact
live request. H charges one source of 1 to 450,000 bytes before opening and holds
it through the codec. A duplicate source attempt fails even with spare room. K wraps
ordinary growth for backing only. Use H at the pin above because H102 rejects this
wrapper before opening. No joint adoption or host wiring is implied.

On each tier a pinned 256-byte sibling, 256-byte output and 257-byte verification
copy leave 257 peer bytes under a 1,026-byte limit. One extra peer byte prevents
opening. At equality the cache peaks at 769, retains 512 and finally drains to zero.
Both routes reject 450,001 before opening, short reads and wrong digests before
decoding, and accept an exact 450,000-byte retry.

The replacement tests reserve 320 bytes for an 8 × 8 bubble or clipped tile and
retain 288. A 33-byte request from another pool can evict the retired result.
After a fresh visible read, 32 bytes fit and 33 must be refused until the picture leaves.

Synthetic requests, rasters and declared backing sizes only. P47.02, P36.17 and P19.02
wiring, actual decoder, lifecycle, hardware accounting and stress title remain open.
Preserve P25.25, Book 1 GO, approved immutable P26.01, P42.25 GO, CAST-01,
LOG_ROW, 2D stills and level 0. No integration or ledger credit.
