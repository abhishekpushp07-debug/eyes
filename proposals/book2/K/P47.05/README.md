# P47.05 · Memory with a ceiling

Isolated Kotlin/JVM draft for `:platform`. The 39 memory tests cover pressure, asynchronous
reservations and strip refunds. The strip harness adds three JVM tests and its optional shared run adds five more
plus the P48.04 decoder regressions. See [strips.md](strips.md) for these commands.

## A visible picture beside a growing decode

The P47.04 cache admits a new total for its peers atomically. If a visible picture or an
unfinished decode prevents a full trim, the cache rejects the request before evicting
anything. A single request for zero resident bytes can therefore strand offscreen images.

Use one `ViewportPool(budget, cache::accountedBytes, cache::tryOtherBytes)` with a cache
constructed at `budget.hardBytes`. Register it once, directly or inside the sole picture
owner. Its reading includes retained and pending picture bytes exactly once. On one serialized
owner, mirror the complete charge outside that cache with `pictures.tryOtherBytes(total)`
before peer growth and after releases. Include outstanding reservations, even within the
picture pool. Refusal leaves the prior charge intact. Do not also reserve the same decoded
backing with the budget. Keep other writers out of the cache's peer callback.

During a trim, the pool temporarily tightens the cache bound. After a refusal it tries
reclaiming one byte. If even that fails, all remaining entries are protected. Otherwise
it measures what remains and halves the search interval until it reaches the pin floor.
The real peer limit is restored even if a reading throws. The temporary limit never
enters either peak. Do not dispatch or change visibility during this search.

An entirely pinned cache takes at most two failed proposals and one restore. For a mixed
cache of at most 80 MiB, at most 28 iterations take up to two proposals each, plus one
restore. Each decoder attempt may rebuild and sort its eviction candidates. UI cost is
unmeasured. Prefer a direct partial-trim operation if the decoder supplies one later.

Run the 39 memory, 18 tier and five viewport tests together with the existing jars and H
P36.17 at `13e7e4112c43cd6f024339af9e7517125f7e4c0b`. Set KERNEL_HASH to the kernel
Hash.kt from technical reference 5318a2bce38e7d2a08aaed51390d89613e977155. The runner
checks both files and the P47.04 wrapper and test sources by SHA-256. The P47.02
tier enum remains a double. Keep the H94 dual raster and backing failure on a Lite
viewer request. Charge the original packed source to its owning pool and include it
in the peer total. H reserves one transient copy per live request for both the array and stream routes.
A 1,024-byte source and copy plus a 256-byte output fit exactly in 2,304 bytes.
One extra peer byte blocks the read. Additional decoder allocations still require grow.
The verification copy cannot pay for 32 extra bytes of raster backing. A decoder that
allocates those bytes without approval can still cause a 2,336-byte transient under a
2,304-byte limit. Its result is discarded and refunded. Keep physical peaks open.

```bash
bash K/P47.05/viewport.sh lib build-viewport \
  "$H/proposals/book2/H/P36.17/src/main/kotlin/studio/media/image/SizedDecode.kt" "$KERNEL_HASH"
```

With 640 bytes available, critical pressure keeps a 288-byte visible slot or tile and
288 pending bytes. It evicts 64 cold bytes before the next growth. Exactly 64 now fit
and 65 fail. Two visible variants also survive each pressure level with an independent
reservation. A fake meter interrupts a mixed trim and tests retry after a weaker signal.
All workloads are synthetic. Actual peer synchronization, worker scheduling, backing
measurement, foreground delivery and device performance remain open.

## Paired views and sensor fallback

For ten additional Mid swap checks, point `h` at the H proposals from
`4b07c471c399365892e3a164186a8f34259f152c` and run
`bash K/P47.05/strips.sh lib build-pair "$h/P37.13" K "$h/P37.14"`.
H P37.14 supplies the allocation callback directly. The harness uses unmodified H sources.
The test records the requested size and the bytes charged to each ceiling.
With 44 bytes free, a 3-byte worker leaves exactly 32 retained and 9 staging
bytes. Give either ceiling one extra byte and a 4-byte worker still blocks
both requests at the tighter ceiling. If the loader writes one byte and fails
with the platform meter offline, the viewer frees both arrays. The platform
keeps all 41 bytes charged until a successful refund, independently of the
worker. The synthetic worker overlaps the swap on the same thread.

If either platform reading fails during admission, the viewer requests neither
array. The previous 40-byte peak stands and the worker keeps its three bytes.
Once reporting recovers, a fresh 41-byte reservation fits and 42 fails. The pair
stays on matching stills. If the meter fails after admission, the callback can
veto either array. The loader never runs and all 41 bytes stay charged until
the platform refund succeeds, just as for a partial load.

Two tests apply critical pressure just before the 9-byte staging allocation.
One engine byte has become evictable. Trimming it leaves the full 41-byte
slot and 3-byte worker pinned. Returning staging then leaves 10 bytes free.
If the meter fails during pressure, staging is vetoed and both refunds fail.
After repair, refund the worker first. A moderate signal must finish the
interrupted critical trim. Exactly 4 bytes now fit. Refunding the slot lets
that replacement grow by 41 bytes. Duplicate refunds free nothing.

Two further tests use the H60 P37.16 sensor guard. With `h` pointing at the H proposals from
`119e0344b31e5e3fbb68a83d51225b83ae719ae6`, run
`bash K/P47.05/strips.sh lib build-sensor "$h/P37.13" K "$h/P37.14" "$h/P37.16"`.
An outstanding picture worker and the renderer share 20 available bytes on Mid.
The four-byte still already counts in the visible baseline. A sensor allocation failure
at open skips the renderer. After recovery a cancelled nine-byte worker still prevents
a fresh 12-byte render even though the viewer's own 16-byte limit would allow it.
Once the worker finishes, another fresh open fits.

With eight worker bytes and 12 live bytes, sensor failure during a gesture keeps both
charges through critical pressure. At lift the host switches to the ready still and
hands off the retired reservation. Retry the refund outside the guard so a failed pool
reading cannot escape a release callback. After repair the worker can grow by exactly
12 bytes. The harness orders overlapping lifetimes on one owner and injects a sensor
error. It does not exhaust memory or run a device sensor.

## Hidden preload refunds

Keep each global reservation on the renderer owner until physical teardown and the
final refund have both succeeded. H61 P37.17 can close after one failed release attempt.
If the texture is already gone and the meter failed, retry only the accounting. If
teardown itself failed, wait for confirmed renderer cleanup before refunding. Closing
the session again cannot establish that cleanup.

With `preload` pointing at H P37.17 from `8c2f62072d656a565dc92bb1f4a964c4b3bee607`
and `texture` at Book 1's `render/scene3d/src/main/kotlin/studio/render/scene3d/filament/TextureChoice.kt`
from `5318a2bce38e7d2a08aaed51390d89613e977155`, run
`bash K/P47.05/preload.sh lib build-preload "$preload" "$texture"`.
This also runs the two original JVM suites. The three additional Mid tests use
the actual texture plan, a synthetic renderer and ordered worker callbacks.

- An eight-byte worker leaves 36 bytes free. A partial upload behind the wipe
  loses its meter. The 32 hidden bytes are gone, but all 36 bytes including scratch
  remain charged through critical pressure until the owner retries.
- A ready upload refunds four scratch bytes. If planning the next asset and
  releasing the first both fail, the renderer still owes 32 bytes even after
  the worker finishes.
- A cancelled nine-byte worker prevents the same 36-byte upload from starting
  despite an exact fit at the viewer ceiling.

No native allocation, real memory exhaustion, device measurement or renderer wiring
is exercised.

## Visible pins during replacement

On a successful upload call `retain(actualBytes)` once. Before publishing the first
frame, acquire `staged.share()` for the viewer. A null result means the host must
decline the swap. Each live handle refers to the same allocation. The budget counts
its size once. Do not add these bytes to the pool's own report. A fresh demand can
now release the preload handle while the previous frame remains pinned. Acquiring
another handle permits no growth and performs no upload.

Release the previous viewer handle only after the replacement is visible and its
predecessor is no longer in use. Keep retired handles until refunds succeed, even
when a transaction has already published its new frame. The last owner must confirm
physical teardown first. If sampling fails, the last handle cannot be shared again.
It retains the entire charge until the owner retries `release()`. Closing the preload
or repeating a successful refund cannot release the viewer's handle.

Point `h` at the H proposals from `cead93b21ed8c36c5970cc73e04404fee7be0c8d`
and use the same `texture` as above. Run
`bash K/P47.05/visible.sh lib build-visible "$h" "$texture"`.
The joint run adds H P37.04 and H62's P37.17 pressure checks to the preload run.
Two swap tests give a Mid worker eight of the last 32 bytes. A new request
clears staged work while the first frame holds 12 bytes through critical pressure.
The replacement needs exactly 12 more until publication. Giving the worker one
extra byte instead forces stills before upload.

Two further Mid tests cover failed and delayed retirement. The host stores the
previous viewer handle and lets the swap return. After the last draw and physical
teardown, call `finishDraw(done)` outside the swap with the handle that completed.
Clear the retired handle only when its refund succeeds. This example has one
retirement slot and declines another swap while it is occupied. Closing the
preload and retrying retirement frees exactly the previous 12 bytes. Ignore an
old completion even when the original asset appears again.

## Pair pressure during replacement

With the same `h` and `texture`, point `pair` at H P37.14 from
`415263760493ad7c741c89d264f562197a53b5d3` and run
`bash K/P47.05/visible.sh lib build-pair-visible "$h" "$texture" "$pair"`.
This also runs H's ObjectPair tests, the ten Mid allocation cases and 35
Reference cases. The first two leave 19 bytes under the pair ceiling
and 27 under the platform ceiling. An eight-byte upper slot and a seven-byte
worker force a swap to admit eight retained and four staging bytes. The worker
returns either just before the eviction lock or after critical pressure during
the lower load. Only the scratch borrower runs off the platform owner.

The pair drops its old buffer under the lock. Its host keeps the old charge
through the final draw notification. Both slots use the same asset key but
different allocations. Count each once even when the preload and viewer
both hold it. After publication, stop the meter and release both preloads.
The last upper refund fails. On recovery only 11 bytes fit. Retry the upper
refund and exactly eight more fit. A duplicate cannot spend the lower slot.

Four closing cases vary each ceiling independently. A seven-byte scratch
worker returns just before the eviction lock. The previous eight-byte draw
still counts against the platform even if the viewer drops its buffer.

| Viewer bytes | Platform bytes | Evict upper buffer | Upper and lower after selection |
| ---: | ---: | --- | --- |
| 20 | 20 | No | Both live |
| 19 | 20 | Yes | Matching still, live |
| 20 | 19 | No | Both matching stills |
| 19 | 19 | Yes | Both matching stills |

A separate cancelled worker fills the remaining four or eleven bytes.
Close the viewer, release the staged handles and fail the upper draw refund.
After meter recovery and critical pressure, even one new byte must fail.
Retrying that draw pays for exactly eight bytes of replacement. Only terminal
worker cleanup allows the replacement to grow by the outstanding amount.
Repeated closure and duplicate refunds create no additional space.

Four preload cases keep an eight-byte draw while a separate worker holds
four bytes through buffer closure. Both an idle load and a covered wipe
request an eight-byte texture with four bytes of overlap. With 24 platform
bytes free at the start the upload fits. With 23 the new viewer stays on
stills without uploading. The renderer worker then returns, but a failed
platform reading leaves its four bytes charged. The same two limits still
apply under critical pressure. After a successful refund and a duplicate,
the next load can use exactly 16 or 15 bytes while the draw remains visible.

Four replacement cases start after seven scratch bytes return to the viewer
and the platform refund fails. An idle load and a covered wipe each need
32 texture bytes and four bytes of overlap. With the old eight-byte draw
still pinned, 51 bytes suffice. At 50 the host selects stills without an
upload. Once the old draw completes over the matching still, a fresh viewer
can publish the replacement even while the worker refund is pending.

The swap acquires a separate draw handle. With reporting offline, close the
staged handle twice and fail the worker refund again. After recovery and
critical pressure, four bytes fit beside both draws, or eleven after stills.
Retrying the worker frees seven bytes exactly once. Late callbacks cannot
release the replacement. Its last draw returns all 32 bytes.

Four more cases retire the original eight-byte draw first. The worker still owes
seven bytes. The replacement's last draw then fails to refund 32 bytes after
teardown. Keep its closed handle for retry. Both idle and covered loads open
the same asset in a fresh viewer with 36 bytes of local room.

| Platform room | First competing load | Charged after publication | After old draw refund |
| ---: | --- | ---: | ---: |
| 75 | Exact fit | 71 | 39 |
| 74 | Stills, retry after worker refund | 64 | 32 |

Totals exclude the pinned baseline. The 74-byte case has room for only 35
bytes at first. Returning the worker alone lets the next viewer publish.
Both paths fail the old draw refund again after publication. Critical pressure
keeps both 32-byte charges. Retry the retired draw and settle any outstanding
worker. The fresh draw alone still costs 32 bytes. Reuse every free byte,
hand that draw to its last reader and deliver duplicate callbacks. Even one
extra byte remains unavailable until the last reader releases its own handle.

Four interruption cases keep the original eight-byte draw, the seven-byte
worker refund and the retired draw's 32-byte refund. A one-byte reservation
leaves just 35 bytes, forcing stills without upload. Return it and the next
idle or covered upload fits exactly in 83 bytes. Close that viewer at
`LOADING`, before retention. A late success cannot publish. The cancelled
upload still costs all 36 bytes through teardown, failed terminal releases
and critical pressure.

| First refund | Free bytes | Next same-key upload | Charged after publication |
| --- | ---: | --- | ---: |
| Cancelled upload | 36 | Fits immediately | 79 |
| Retired draw | 32 | Stills until the worker returns seven bytes | 76 |

Retry the other refund after publication. Late callbacks from the closed
viewer cannot change the new draw. Once all three refunds have succeeded,
the two live draws still cost 40 bytes. Reserve the other 43, replay the old
releases and verify that even one more byte fails. Only the original draw's
own completion returns its eight bytes. The final total returns to baseline.

Two more cases let the idle or covered upload finish. The first 47 bytes
are still charged. Grant the 36-byte peak, reject a competing byte, then
interrupt the meter while retaining 32. The viewer falls back to stills.
Reject a late one-byte result before cleanup, then fail the terminal refund.
Critical pressure after recovery must leave all 83 bytes charged. Refund
the 36 bytes and give one to the competitor. The next upload cannot start
with only 35 free. Return the byte and retry, publish the new draw, reserve
the remaining four and replay the old callbacks. No extra byte fits until
a live charge is actually released.

Two cases move the outage to the last meter read before the first frame.
Retaining 32 of 36 succeeds. A separate draw takes its own handle and a rival
claims all four returned bytes. The failed check selects stills and releases
only the hidden handle. Critical pressure leaves all 83 bytes charged. After
repair the worker returns exactly seven bytes while the rival still owns four.
Retry the delayed first frame before and after the same asset appears in a
fresh viewer. Neither callback can take over the current draw. Fail the first
reader's final refund, then recover precisely 32 bytes when the retry succeeds.

One case interrupts platform retention inside the pair loader and
restores the meter before that callback returns. Return false on failure.
A healthy reading after the callback cannot validate a refused transfer.
The viewer exposes no new pixels and its quote is spent. The platform still
charges the full 36 until teardown. Return them and publish a fresh upload.
With staging reused by a rival the total is 83 again. Returning the worker,
retired draw, rival, original draw and replacement leaves 76, 44, 40, 32
and zero bytes above baseline. Repeat after both idle and covered loads.

Two cases close the viewer inside the shared meter's last read after a
successful load. A rival reserves the four returned staging bytes before
the meter throws. The viewer must discard its buffers and spend its quote.
Cancel the retained handle and refund its 32 bytes after teardown. The
remaining 51 bytes keep the next upload on matching stills. Returning the
worker frees seven and lets a fresh viewer publish while the rival keeps
all four. Replay the old completion and refunds under critical pressure.
The original and current draws together still cost 40 until released.

Two more cases let the closed viewer's terminal refund fail without
calling `cancel()` first. Neither sharing nor growth can resume. Critical
pressure keeps all 83 bytes charged. Return the other 32-byte draw first.
The upload fits only after the worker returns seven more. Retry the failed
refund with the same asset visible in a new viewer. A second outage leaves
both charges intact. After recovery, reuse the refunded 32 bytes. Duplicate
releases cannot fund even one extra byte or retire the new draw.

Two cases close the pair during a successful measurement after a rival
claims the rig's four staging bytes. The host fails to refund the 32 retained
bytes on close. A valid reading cannot revive the closed pair or start a
quote. Critical pressure keeps 83 bytes charged. A successful retry leaves
51 and the rival can then grow by exactly 32. Repeated closure calls the
host once. Both idle and covered paths preserve the eight-byte draw until
its owner releases it.

Two cases downgrade the question to matching stills during a successful
upper open. The renderer closes once. Its 32-byte refund and a critical
pressure read both fail. The four-byte rival cannot grow until the refund
succeeds. A fresh pair uses those 36 bytes for two 16-byte slots and four
bytes of scratch. The previous question still accepts the lower still
answer and makes no new viewer calls. Closing it cannot release the new
session. Both idle and covered paths preserve the eight-byte draw.

The draws and teardown notifications are synthetic. No pixel reference escapes
the viewer. Native resource disposal, production wiring and device pressure
remain open.

## Tier limits

| Tier | Soft MiB | Hard MiB |
| --- | ---: | ---: |
| Lite | 48 | 60 |
| Floor | 96 | 120 |
| Mid | 192 | 240 |
| Reference | 320 | 400 |

These provisional limits cover registered pools only. Shares in eviction order are search index
1/32, loaded cues 2/32, measured text 4/32, decoded packs 5/32, drawn pages 6/32, engine resources
6/32 and decoded pictures 8/32 of soft. Moderate pressure retains 75% of each share, low 50% and
critical 0%, subject to pins. Each owner aggregates caches of one kind and protects visible items.

Use one serialized owner. For synchronous growth, call `tryGrow` before allocation and charge
the pool inside its callback. A cancelled or failed callback still triggers sampling.
If the reading also fails, the callback exception stays primary and carries the distinct
reading error as a suppressed exception. Keep any allocated bytes reported until cleanup.
A separate asynchronous pin remains charged through its own terminal release.
The existing `ThumbnailPool` uses this route to count strip
allowances until the last draw returns. It samples the registered pools before refunding the
allowance. The foreground check still owns trimming and the fallback decision.
If a decoder owns the combined picture pool, use
`strips.reserve(payloadBytes, owner)` and `budget.tryReserve(owner, bytes)` for **distinct**
allocations. The registered decoder includes the strip pool, never the asynchronous charge.
Each increase needs fresh admission. A refusal can still evict offscreen items.
Before decreasing a reported charge, call `budget.sampleBeforeRefund()` while it is
still visible to the budget. During a budget-driven `Pool.trim` the hook uses the
existing pre-trim sample. Trim callbacks may only shrink pools. Other reentry
remains invalid. A failed sample leaves cleanup to the owner for retry.
Run `check()` after a change or pressure event. Over soft, trim shares and reclaim spare bytes in
the same order. A sampled hard crossing requests backdrop removal and stills at the next safe
point, even if pressure already trimmed the caches. Keep `peakBytes` for the crash recorder.

If a trim or sample fails, the exception reaches the owner. The next check, pressure
signal or admission retries the strongest unfinished share target. If the first
foreground reading failed, retry that check against the current total too. A check
that found an excess owes a pass over the total, even if every share succeeded.
Retry in eviction order using current charges. A repeat failure prevents growth.
Cleanup and refunds remain available with valid reporting. Finishing the pass clears
the request even when pins keep pools above target. Each admission then checks its own
size against hard. An interrupted attempt to make room for a specific allocation
leaves no claim on future free space.

For example, start six bytes above soft with eight bytes of loaded cues, a separate
reservation and visible pictures. Fail the attempt to trim cues to two bytes. Even
one byte of new growth must retry the trim. Cancelling the reservation leaves the
charge in place. After terminal release of three bytes, five cue bytes can stay.
Releasing six instead lets all eight stay. The test repeats both cases on every tier.

## Asynchronous allocations

1. Call `tryReserve(pool, bytes)` before dispatch. On null, skip the work and keep the fallback.
   The budget adds the charge to the pool's share. Exclude those bytes from `Pool.bytes()`.
   Reserve once per allocation. Post callbacks, including cleanup, to the same owner.
2. Before allocating extra bytes, ask the handle to `tryGrow`. A refusal or a failed reading
   preserves the previous charge. The budget samples the proposed total before committing
   a reservation or its increase. A failed first attempt leaves no charge to release.
   On completion, call `retain(actualBytes)` once after freeing scratch space. A positive
   size within the reservation keeps that many bytes pinned through the last use. Publish
   only if accepted. A valid completion closes growth and delivery before sampling.
   If sampling fails, discard the result. The full charge stays pinned through cancellation
   until terminal release succeeds. Even a smaller duplicate completion cannot reduce it.
   An overrun violates the contract and a transient peak cannot be undone.
3. Call `cancel()` to stop growth and reject late delivery. This leaves the whole charge
   in place. On failure, cancellation or successful use, call `release()` only after
   terminal cleanup and the last reference. If sampling fails during release, growth and
   delivery stay closed. Repair reporting and retry `release()` to refund the charge.
   Duplicate releases have no effect. Use a fresh handle on redispatch.

The worker and viewer can finish in either order. To reproduce a failed refund,
fill the tier to hard with 32 bytes for a slot, three for a worker, one evictable
index byte and a pinned baseline. Cancel the worker. Disable the engine meter
and attempt both terminal releases with critical pressure between them. Restore
the meter and retry only the slot. Moderate pressure must still remove the index
byte. Now 33 bytes fit, while 34 fail. Retrying the worker frees the last three.
Neither old handle can refund a replacement. The test runs both orders on all tiers.

Existing pins above hard cannot be evicted safely. `overHardByBytes` exposes the shortfall.
One test introduces a full visible pool during pending work. The excess falls from 17 to
8 to 3 to 0 bytes as owners settle their charges. This depends on accurate reporting and
terminal signals. Totals saturate at `Long.MAX_VALUE`. The tests use fake pools and ordered
callbacks. Real cache registration, scheduling, safe-point actions, crash recording and
device measurements remain open. Preserve CAST-01, level zero and same-state 2D fallback.

## Reproduce

Run from a checkout with `proposals/book2/K/` or a staging directory with `K/`. Use Bash, JDK 17
or newer, and existing Kotlin 2.5.0 compiler, stdlib, JUnit 4.13.2 and supporting jars under
`lib/`. The temporary enum models the four P47.02 entries. The module uses its actual device type.

```bash
set -eu
src=proposals/book2/K/P47.05/platform/src
if [[ ! -d "$src" ]]; then
  src=K/P47.05/platform/src
fi
mkdir -p build/k1
tmp=$(mktemp -d "$PWD/build/k1/memory.XXXXXXXX")
libs=$(printf '%s:' "$PWD"/lib/*.jar)
libs=${libs%:}
printf '%s\n' 'package studio.platform.device' \
  'public enum class DeviceTier { Lite, Floor, Mid, Reference }' > "$tmp/DeviceTier.kt"
java -Xmx256m -cp "$libs" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
  -jvm-target 17 -classpath "$libs" -d "$tmp/classes" "$tmp/DeviceTier.kt" \
  "$src"/main/kotlin/studio/platform/memory/*.kt "$src/test/kotlin/studio/platform/MemoryBudgetTest.kt"
java -Xmx96m -cp "$tmp/classes:$libs" org.junit.runner.JUnitCore studio.platform.MemoryBudgetTest
```

P47.02, P24.19 and P10.22 remain dependencies. P25.25, Book 1 GO, approved immutable P26.01
and P42.25 GO remain on hold. No integration or acceptance claim.
