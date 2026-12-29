# P47.05 · Strip reservations

Wrap decoded pictures in one `ThumbnailPool`. For a standalone pool, register the
wrapper and call `strips.reserve(payloadBytes)`. When P48.04 owns the pool, pass
the wrapper to `DecoderLease` as `images`. The lease registers itself. Pass that
lease to `strips.reserve(payloadBytes, owner)`. The wrapper checks that its
allowance appears exactly once in the aggregate. It removes that new allowance
if validation fails or another pool cannot report during the final budget check.
Previously returned strips keep their charges.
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
If invalidation throws, the strip stays closed and charged. Retry `retire` with
an invalidator that can safely finish a partial cleanup. A pending draw may end
before or after this retry. Neither step alone releases the allowance. After
invalidation and the last draw, the strip samples all registered pools before
returning its allowance. This preserves the peak and any pending fallback
without trimming or consuming the foreground action. If sampling fails,
repair reporting and retry `retire`. The strip stays closed and charged until
that retry succeeds. A simultaneous draw failure carries a distinct sampling error
as a suppressed exception. If both throw the same cancellation, it propagates once
without suppressing itself. Admit every increase first and call `budget.check()`
after external changes. Growth that disappears between samples remains invisible.

## Reproduce

Use JDK 17+, existing Kotlin 2.5.0, coroutines 1.11.0 and JUnit 4.13.2 jars.
Point `views` at `proposals/book2/H/P37.13` from commit
`4139c0ff11e2e67fed4604337837e7e8acf9e81c` for KeptViews and ViewPose.
Use fresh output directories. In a checkout, prefix K with proposals/book2/.

```bash
bash K/P47.05/strips.sh lib build-strips "$views"
bash K/P47.05/strips.sh lib build-shared "$views" K
```

Both runs compile the H source next to its synthetic caller and run 36 memory
tests plus three strip tests. The fourth argument adds the P48.03
fake timeline, P48.04 decoder and its regressions, plus five shared
tests with temporary Surface and AssetId doubles. These exercise pressure on
all four modeled tiers and the last byte on Lite. A cancelled asynchronous job
holds its charge through cleanup while a retiring strip holds 32 bytes until
its pending draw returns. Decoder release leaves 512 visible bytes until close.

The retirement regression fills Lite with a 32-byte strip and a growing reservation.
Cancel invalidation with a draw suspended, cancel the other reservation and apply
critical pressure. A new draw must return false. Finishing the old draw and retrying
invalidation in either order frees exactly 32 bytes. Releasing the reservation
must leave its replacement strip intact.

The cancellation test suspends a draw with a one-byte strip at the Lite ceiling.
Retire it, then fail the draw and the refund reading with the same exception.
The owner receives that exact exception. A replacement byte stays unavailable
until reporting recovers and retirement is retried.

If the picture trim throws during critical pressure, a second failing attempt
blocks a new strip. Once repaired, the next reservation first retries the trim
through the registered decoder. The 4,096 decoder bytes are released once.
The 512 visible bytes, the 32-byte strip and 128 other pinned bytes remain charged.

For the smallest regression, reserve 2 bytes on Lite and set the wrapped
picture pool to 62,914,559 visible bytes before idle retirement. Previously
the recorded peak immediately after retirement was 2. The peak now reaches
62,914,561 and the next foreground check requests stills and backdrop removal
once. Exactly 62,914,560 triggers neither. The shared harness also grows
the picture pool after retirement and before the second of two draws ends.

The harness uses internal test boundaries only. Production platform has no H or
video dependency. Real cache wiring and the holds in README.md remain open.
