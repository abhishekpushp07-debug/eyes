# Conversation verification

The matrix covers 50 pockets at revision `0897faba7bca9eeddd2cedf0ea7df3d28e42ef13`. Every source ledger row is still blocked. The matrix separates recorded component checks, new isolated checks, and the remaining integration or device work. Ledger check counts are historical per-pocket figures. They overlap and must not be summed across pockets.

Run `python3 verify.py` in the extracted folder to check all file digests, counts, boundaries and the matrix. This standard-library check validates recorded aggregates. Independent replay requires the matching checkout and test sources.

## Method

The memory fixture runs a synthetic 2000-message pack through the engine and the real revealed timeline selector. Each reversed row must be the original engine item. Both Compose caches are full at measurement. One warmup precedes five paired heap differences. The median must be positive and the maximum must be no greater than 6000000 bytes. Native graphics and device allocations are outside this JVM measure.

The pixel check compares successive native mdpi captures of text bubbles with a timestamp and a receipt layer. It counts actual changed pixels inside the final 18 by 12 glyph, rejects any change outside, counts row measurements and compositions, and separately checks late registration, rewind, text scaling and the messages skin. It also checks the original text style and suppression of a retired layer after a new node takes the same sequence. Pixel changes do not count GPU redraw commands.

The session check drives a synthetic direct conversation using guarded completion and send. It requires read status at the first typing publication and at the first mounted typing composition before the incoming message is revealed. It also checks dismissal, visible semantics and the outgoing composition count. It supplies no delivery or read timestamps. A second check pauses a real session observer during a partial fade and compares the resumed pixels with a fully drawn read tick. A competing animation and a retired layer are also exercised. Mixed prefetch keeps a plain row and a tick-bearing row ready without shaping more text during warmup.

## Scope

The aggregate has 17 distinct successful checks across eight suites on the same pinned checkout. The latest scoped run contains 12 tests in ReceiptBubbleTest, SessionReceiptTest, RowLayoutsTest and TicksShotsTest. Five earlier checks in TimelineMemoryTest, PhotoReceiptTest, DirectorReceiptsTest and ReceiptsUiTest are retained. The memory result predates the final cancellation and prefetch refinements. The archived photo result does not cover subsequent media changes.

The checks use the isolated apps/chat overlay with the pinned checkout. In a disposable checkout with that overlay applied, source the workspace tooling environment. Run the debug unit target under the shared build lock, passing one fully qualified test filter per class named in `results.json`. Each class is under `studio.apps.chat`. Preserve the XML locally to inspect the aggregate log lines if needed.

```bash
source /workspace/tooling/env
args=()
for suite in ReceiptBubbleTest SessionReceiptTest RowLayoutsTest TicksShotsTest DirectorReceiptsTest ReceiptsUiTest PhotoReceiptTest TimelineMemoryTest; do
    args+=(--tests "studio.apps.chat.$suite")
done
flock /workspace/tooling/build.lock ./gradlew --offline :apps:chat:testDebugUnitTest "${args[@]}"
```

The prior replay aggregates come from the earlier verified opening, longer-path and guard receipts. They are excluded from the fresh test count. The ten-checkpoint opening and the phase-wide requirement for 40 UI-driven commands are separate. The longer route still used eight direct inputs and one direct route. No device, production images or phase gate are certified here.
