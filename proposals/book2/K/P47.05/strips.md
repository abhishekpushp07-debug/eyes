# P47.05 · Strip reservations

Wrap decoded pictures in one `ThumbnailPool`. For a standalone pool, register the
wrapper and call `strips.reserve(payloadBytes)`. When P48.04 owns the pool, pass
the wrapper to `DecoderLease` as `images`. The lease registers itself. Pass that
lease to `strips.reserve(payloadBytes, owner)`. The wrapper checks that its
allowance appears exactly once in the aggregate and rolls back a mismatch.
Use the registered owner for all other picture growth and asynchronous charges.

Reserve a positive pixel allowance before creating each P37.13 collection.
Use that same allowance as its `thumbnailBudgetBytes`. A refusal keeps the collection on same-state stills.

Reserve the whole allowance once. KeptViews evicts before starting a single pending
capture, so retained and pending pixel payloads together fit. Do not also add
`thumbnailBytes` to the wrapped pool. Include the reservation once in any separate
object-pair calculation of other bytes. Keep the 109,999,999 extra-byte bound and
the texture ceiling independent. Account separately for drawing buffers, allocation
overhead, still decoding and GPU costs. No measured heap claims.

Use a single serialized owner. Wrap every complete `drawThumbnail` call in
`strip.draw { ... }`. Retire using `strip.retire { views.trimThumbnails() }`.
Invalidation must be synchronous. It discards retained pixels and marks stale work.
The full charge remains pinned through every outstanding draw, including cancellation
until terminal return. Further draws are refused during and after retirement.
If invalidation throws, the charge remains and the owner must retry. Admit
every increase first. If an external pool changes outside admission, call
`budget.check()` before retirement or draw completion. A strip refund cannot
recover an unsampled peak.

## Reproduce

Use JDK 17+, existing Kotlin 2.5.0, coroutines 1.11.0 and JUnit 4.13.2 jars.
Point `views` at `proposals/book2/H/P37.13` from commit
`4139c0ff11e2e67fed4604337837e7e8acf9e81c` for KeptViews and ViewPose.
Use fresh output directories. In a checkout, prefix K with proposals/book2/.

```bash
bash K/P47.05/strips.sh lib build-strips "$views"
bash K/P47.05/strips.sh lib build-shared "$views" K
```

Both runs compile the H source next to its synthetic caller and run 21 memory
tests plus the suspended H strip test. The fourth argument adds the P48.03
fake timeline, P48.04 decoder and seven decoder regressions, plus two shared
tests with temporary Surface and AssetId doubles. These exercise pressure on
all four modeled tiers and the last byte on Lite. A cancelled asynchronous job
holds its charge through cleanup while a retiring strip holds 32 bytes until
its pending draw returns. Decoder release leaves 512 visible bytes until close.

The harness uses internal test boundaries only. Production platform has no H or
video dependency. Real cache wiring and the holds in README.md remain open.
