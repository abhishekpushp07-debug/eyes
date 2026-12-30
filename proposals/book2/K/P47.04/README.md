# P47.04 · Decode bounds by base device tier

Isolated JVM draft for `:media`. Reuse one H P36.17 SizedDecode cache with its
distance ordering, visibility pins, in-flight reservations and backing measurement.
Table values are provisional pixel ceilings, with 12/24/48/80 MiB matching P47.05
decoded-picture shares. Use the base tier, independent of battery saver.

Pass stable revision-qualified image IDs, original source dimensions and the P19.02
physical target. For backdrops pass the P47.03 target once. The slot cap only reduces
it further. Up to 2× use ViewerRest. Above 2× use the clipped source tile.
Update viewport distances before reads, pinning visible IDs at zero. These raw reads
assume no retained references after leaving the viewport. Keep binding, worker and
prefetch integration open. Charge other pools together before growth. The decoder
must reserve every extra byte via grow before allocation and free partial work on
failure. Late size rejection prevents retention but cannot undo a transient peak.

Supply inspectRaster from the returned image, independently of the request. H verifies
actual raster bounds, exact clipped tile dimensions and whether hardware is permitted.
It discards a rejected image once and refunds the reservation. An IOException from
decode also refunds growth and leaves the same request available for a fresh read.

Use sha256sum, JDK 17+, existing Kotlin 2.5.0 and JUnit 4.13.2 jars, a fresh output path and
H at d5f25dbb33801354d476a94490a7722b45fbb4f4. Only the P47.02 enum is projected.
The runner requires SizedDecode.kt SHA-256
`9a2a2ea0c59bca755168aa382b6fd1d8f73b0d8afee6e132d21d729ebb94f7d1`.

```bash
bash K/P47.04/run.sh lib build-buckets \
  "$H/proposals/book2/H/P36.17/src/main/kotlin/studio/media/image/SizedDecode.kt"
```

Synthetic requests, rasters and declared backing sizes only. P47.02, P36.17 and P19.02
wiring, actual decoder, lifecycle, hardware accounting and stress title remain open.
Preserve P25.25, Book 1 GO, approved immutable P26.01, P42.25 GO, CAST-01,
LOG_ROW, 2D stills and level 0. No integration or ledger credit.
