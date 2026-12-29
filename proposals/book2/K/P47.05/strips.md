# P47.05 · Strip reservations

Register one `ThumbnailPool` around the decoded-pictures pool. Pass this wrapper
to `tryGrow` for other picture growth too. Reserve a positive pixel allowance
before creating each H35 P37.13 collection. Use that same allowance as its
`thumbnailBudgetBytes`. A refusal keeps the collection on same-state stills.

Reserve the whole allowance once. H35 evicts before starting a single pending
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
If invalidation throws, the charge remains and the owner must retry.

Use JDK 17+, existing Kotlin 2.5.0 and JUnit 4.13.2 jars with fresh output.
Run `bash K/P47.05/strips.sh lib build-strips "$H35/proposals/book2/H/P37.13"`.
Prefix K with proposals/book2/ in a checkout. H35 is the original draft with
KeptViews and its ViewPose projection. The harness compiles those sources beside
the tests to exercise the internal API. Production platform has no H dependency.
It tests two reservations at the last byte with both stale and cancelled completion
and reruns the original 14 memory tests. Real app wiring and P47.05 holds remain
as described in README.md.
