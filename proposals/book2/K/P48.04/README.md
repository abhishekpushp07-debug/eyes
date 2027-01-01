# P48.04 · One viewer lease

Isolated Kotlin/JVM lifecycle contract. Share one serialized, non-reentrant `DecoderLease`
across viewers. The host supplies synchronous, nonthrowing signals and conservative byte
reservations. Give the lease the image pool **before** registration and register only the
aggregate. Admit growth for either through that aggregate. Trimming can release the decoder
while retaining the visible picture until close. The test's byte sizes are synthetic.
Immediately before returning either charge, sample the registered total through
P47.05 sampleBeforeRefund(). During a budget-driven trim the pre-trim sample covers
both. A failed read leaves that charge and host resource intact for a cleanup retry
after the owner has corrected the pool. No sampling call consumes the pending action.
If the host grants a decoder but a post-acquisition read fails, keep the decoder
and picture charged. The clip remains silent at the saved frame. On recovery,
return that decoder before a move or another play. A new play needs fresh
admission and focus. Critical pressure can settle the charge while silent.
A host refusal commits the viewer to silent stills even if either post-acquisition
read fails. The lease invokes the refusal callback after leaving the budget.
The error still reaches the owner. Repair the pool before resuming. The next
explicit play keeps the timeline and skips decoder admission. An unreadable
pool before the host responds gives no evidence of refusal. Pair this internal
lease change with P48.19 StillsPlayback. P48.03 public signatures are unchanged.
Close retires the surface, clock, voice and window flag before sampling. A failed
decoder or final picture refund leaves the visit closed to playback. Its owner can
retry close directly or by opening a replacement. Pressure may return the decoder
at the frozen frame while the final picture remains charged until cleanup succeeds.
Call close on the viewer. Direct lease cleanup bypasses retirement.
Use the matching P48.19 policy. Both now ask the lease to open the P48.03 timeline.
A playback state observer can open another clip synchronously, even during close.
The newest request wins. A superseded open returns a frozen viewer at frame zero.
An Ended observer can also replay on the same viewer during pause, step or seek.
The old command must leave that replay at zero with its own focus and window flag.
Reattaching the same surface starts a separate attachment. A pending detach or
play cannot stop or start it. During pressure or focus loss, defer play on the
interrupted visit until another explicit request. A replacement visit may play
immediately, except inside a budget trim where admission would reenter the budget.
Silence the old viewer before its final state notification. When control returns,
only its own lease can be refunded. The observer may already be playing on the same
surface. These state notifications are separate from host and pool callbacks, which
must remain serialized and non-reentrant.
If replacement fails inside an Ended observer, the interrupted seek or pressure
call leaves that refund pending. Repair the pool before issuing another command.
The same rule applies to a Paused or Ended observer during retirement. If an
observer catches a failed refund during open, close or pressure, the interrupted
command leaves the old surface detached and the unpaid bytes charged. An
interrupted open returns a frozen viewer at frame zero. Explicit pressure can
return the decoder and keep the last picture pinned. Explicit close or open
then retries only the unpaid part.
If a Paused observer requests pressure during a seek, step or pressure call and
the refund fails, keep the original frame and both charges. A later explicit
seek may repay the decoder before moving. If that seek opens another viewer
on the same surface, only the new viewer can hold focus and the screen.
If background, pressure or detach interrupts a live clip, a failed refund leaves
the old decoder due for release. A poll, step, seek or eligible play retries it
before the frame can move or the decoder can be reused. After recovery the host
receives the original paused frame. Resuming needs fresh admission and focus.
At natural completion, silence the clip once, even if accounting fails. The active
viewer retries the outstanding release on the next poll, move or replay. Only after
the final frame is returned may replay request a new decoder and voice focus.
Polling an ended, replaced viewer cannot release the current viewer's decoder.
On replay from Ended, give the lease both the requested decoder start and the
last visible frame. Until voice focus succeeds, the decoder can be at zero while
the pin still shows the end. A failed accounting read or denied focus returns
that decoder via `releaseReplay(0, last)` after sampling succeeds. Keep the old
picture and Ended state until play succeeds or the viewer moves or closes.
Legacy hosts use `release(last)` to preserve the picture. Override `releaseReplay`
to observe both frame numbers. Equal frames, including a one-frame clip, use
ordinary release. The regression reattaches the same surface after a failed
sample, checks 4608 then 512 bytes and replays successfully to frame 27.
Detach retires the surface before accounting. Reattaching, even to the same surface,
retries an outstanding release before accepting play at the saved frame or replay at zero.

P48.03 supplies the fake timeline. Play needs a foreground viewer and an attached surface.
Pressure, background and detach pause at the current frame. Returning requires explicit play.
Poll `frame()` for completion. A voice note or focus loss pauses playback. An absent local
size pair or refused decoder selects silent 2D stills for that viewer. No actual media,
audio, Android focus or window code runs. Level 0, 2D fallback and CAST-01 remain intact.

Step and seek freeze the old position with one clock sample. Completion returns
the decoder at the final frame before moving. During playback a step stays paused
and a seek restarts the clock at its target without giving up focus or the decoder.
Immediate state observers may see a temporary Paused during that seek. Use the
presented frame after the serialized command for evidence. Real callback ordering
and presentation still need host verification.

Run with JDK 17+ and the existing Kotlin 2.5.0, coroutines 1.11.0 and JUnit 4.13.2 jars
in `lib/`. The script writes temporary Surface, AssetId and DeviceTier doubles outside the
module. Use a fresh output directory. An optional third argument points to the folder
containing P47.05 and P48.03 if they are outside this pocket's parent.

```sh
mkdir -p build/k2
bash proposals/book2/K/P48.04/run.sh lib build/k2/lease
```

Keep P48.03, P19.08, P23.07, P24.19, P47.05 and P47.14 open. The actual
`checkNoWakeLocks` build task, device evidence, integration, P25.25, Book 1 GO,
approved immutable P26.01 and P42.25 GO remain outstanding. No formal acceptance.
