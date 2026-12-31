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
H at cdd34c245d5236d78b344febdc224b06f05a77ca. Pass the kernel Hash.kt from technical
reference 5318a2bce38e7d2a08aaed51390d89613e977155 as the fourth argument. Both sources
are checked before compilation. Only the P47.02 enum is projected.

```bash
bash K/P47.04/run.sh lib build-buckets \
  "$H/proposals/book2/H/P36.17/src/main/kotlin/studio/media/image/SizedDecode.kt" "$KERNEL_HASH"
```

The H94 simultaneous raster and backing failure above remains a regression case. The
admitted charge is no proof of the physical allocation peak. These synthetic non-pack
identifiers exercise the two-argument constructor. A packed picture needs the full
content hash and its revision-qualified ID for visibility. Actual bytes remain unverified.

The replacement tests reserve 320 bytes for an 8 × 8 bubble or clipped tile and
retain 288. A 33-byte request from another pool can evict the retired result.
After a fresh visible read, 32 bytes fit and 33 must be refused until the picture leaves.

Synthetic requests, rasters and declared backing sizes only. P47.02, P36.17 and P19.02
wiring, actual decoder, lifecycle, hardware accounting and stress title remain open.
Preserve P25.25, Book 1 GO, approved immutable P26.01, P42.25 GO, CAST-01,
LOG_ROW, 2D stills and level 0. No integration or ledger credit.
