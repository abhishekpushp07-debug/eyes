# P48.19 · When a clip cannot play

Isolated JVM contract. From the extracted checkpoint with JDK 17+, existing Kotlin 2.5.0,
coroutines 1.11.0 and JUnit 4.13.2 jars, the pinned P48.13 reference and fresh output paths, run

```sh
bash K/P48.13/run.sh lib build-targets /path/to/reference
bash K/P48.19/run.sh lib build-policy build-targets/model
```

In a checkout use proposals/book2/K. The runner projects the P47.02 enum, supplies a scratch
Surface and compiles P48.03/.04 with P47.05. Only the isolated test compilation combines
the P48.11/.12/.15 answer path, P48.14 bindStripTimes and P48.13 predicate. Keep that bridge out of
the Android module dependency graph. The P48.03/.04/.15 controls also run.

Create one DecoderSessions around the serialized, non-reentrant host and share its P48.04
lease across viewers, including memory, visibility and focus calls. Use synchronous,
nonthrowing host operations. Construct ClipPolicy per viewer with an effective tier,
lighter preference including session override, model switch, that DecoderSessions and a
dedicated P48.03 clock.
Use synchronous, nonthrowing, non-reentrant host callbacks for local keyed words and diagnostics.
Queue any navigation they request until the callback and its command return. The selected
ClipRef exposes one permitted size per local open. Implement LocalClipHost.acquireLocal
at the point of use. Return GRANTED with a held decoder, MISSING only for a definitively
absent local file with no decoder held, or REFUSED for a busy decoder. Never probe and
open separately. A failed large open marked MISSING may use the installed small size
once at the same frame. Keep small through replay and pressure even if large returns.
The change preserves voice, words and the question without a diagnostic or a fetch.
A missing required file or missing large without a permitted small selects stills with
DAMAGED_FILE. Decoder and memory refusal go directly to stills with NO_DECODER.
Report actual damage through captureFaults as before. Bind each decoder callback
to its own acquisition, including the small fallback.

Call captureFaults() after each attach for surface events. Call it again for decoder
events at each host acquisition, or after play before any queued callbacks run. Bind
the function to the originating operation. Never look it up inside a delayed callback.
Each release retires decoder errors and no-decoder reports, even on the same Surface.
When one arrives before the last frame poll, sample playback first. Natural completion
retires the report. A fault during the final frame still counts until its duration elapses.
Seek and step freeze the old position with one clock sample. Once complete,
return the decoder at the last frame before moving. The next play asks for the selected
frame. During the final frame, seek continues and step pauses with the decoder still held.
An immediate observer may see a temporary Paused while the fake restarts the clock
after a live seek. Use the frame presented after the serialized command for evidence.
Replay needs fresh decoder admission and current voice focus. Admission failure starts
the strip at zero. Denied focus returns the decoder and waits for another play request.
If a pool read fails after the host grants a decoder, ignore queued decoder reports
from that attempt immediately. Once accounting recovers, retry with a new decoder
at the saved frame. Only a refusal selects the strip in this path. The test checks
the replacement and the silent fallback at frame 39 with the same words key.
For a replay that fails before focus, DecoderSessions retires the decoder token
and forwards P48.04's separate decoder and picture frames when cleanup succeeds.
The replacement test starts a replay at zero with picture 119 pinned, interrupts
accounting, then reopens on the same Surface. The original faults have no effect
on the new frame 27 or its words. Use the matching P48.04 lease and override
`releaseReplay` for both frame numbers. The default retains the visible picture.
If focus denial delays a replay refund, decoder reports from that attempt
remain retired. A later host refusal selects the strip once, even if either
post-acquisition read fails. Use the matching P48.04 refusal callback. After
repair, replay starts silently from zero without another decoder request.
The test preserves picture 119 through the refund, shows still 96 for evidence
119 and later shows still 24 with the words for frame 27.
Focus loss alone during playback keeps the decoder. A surface loss still applies across reacquisition.
Damage and model disable still apply to the whole active visit. Reopening the same clip
retires all old sources. Separate routine detach from actual
loss. After one loss reattach a surface. After two, attachStrip() when the 2D drawing
area is visible and ready. It can play without a third Surface. Detach it on disposal.
If a decoder error arrives before surface loss, the loss still detaches that surface.
Wait for a drawable attachment, preserve the first diagnostic and ignore delayed
loss reports from the old surface once the strip takes over.
If the owner cannot sample a refund, the host keeps the decoder charged and silent.
Correct the pool before retrying. A poll, move or replay at completion retires the
old decoder before admitting another, even when reopening the identical clip.
Surface loss retires the drawing area before the refund. A second distinct loss
selects the strip once even if cleanup must wait. Reattach only after recovery.
To reproduce an interrupted refund, play at 24 fps and lose the surface at
1,125 ms. Have the Paused(27) observer request pressure, reject the first pool
read and catch that failure. The interrupted detach must leave the decoder
silent and charged without sampling again. The same rule applies when an
Ended observer reports loss inside a poll, replay or speed change. An interrupted
attach cannot install a surface. Retired callbacks and play without a drawing
area do nothing. Repair the pool and explicitly retry pressure, poll or attach.
After a second loss, attach the visible strip and play to settle any remaining
decoder refund. The 512-byte picture stays pinned until close in this fixture.
On a live decoder failure, damaged file or model disable, pause, silence the host,
select 2D and record the first diagnostic before attempting to refund the decoder.
An accounting error still reaches the owner. Correct the pool before retrying.
The decoder remains charged, its callbacks retire immediately, and a seek, step,
poll or eligible play retries the refund at the original frame. Stay in 2D through
replay. The fixture compares the same confirmed answer across these failures.

Close retires every callback, drawing area and strip immediately. A failed refund
leaves the old viewer unable to present a picture or restart. Correct the pool
and retry close or open. A replacement starts only after the remaining charge
is cleared. The test reuses the surface and clip after a failed picture refund,
then checks a new decoder fault at frame 39 with picture 48 and words for 39.

Use the matching P48.04 lease. If a state observer opens a new viewer during a
frame poll, fault, close or replacement, the newest open keeps the surface.
An interrupted picture request returns null. A superseded policy emits no
diagnostic. At 25 fps the new viewer keeps frame 13 and key.13 when its own
decoder error selects still 25.
A live decoder error or no-decoder report can itself pause the old visit.
If a Paused observer opens another viewer immediately, the retiring visit
records its original fault once before any fallible refund. The old visit
cannot switch the replacement clock to stills. A failed refund keeps both
charges until close or open succeeds. The regression reuses the same surface
after frame 27 and injects late reports from the original visit. A natural
Ended notification still retires a decoder report without a diagnostic.
If a Paused observer catches a failed pressure refund during a live decoder error,
no-decoder report, file damage or model withdrawal, keep the original diagnostic
and select stills immediately. Leave the decoder silent and charged until the
next explicit command retries the refund. At frame 27 the four tests check
both a single failed read and continued rejection. Once accounting recovers,
play releases at 27 and shows still 48 with the words for frame 39 without
a second decoder acquisition.
If the same observer explicitly resumes a paused clip during a live fault,
continue on the strip from the paused frame with no voice. Even a successful
pressure refund before resume cannot erase the fault or request another decoder.
At natural completion an immediate replay may acquire its own decoder. Reports
from the completed decoder cannot affect it, even within the Ended observer.
Damage, model withdrawal and a second surface loss apply to the whole visit.
When an Ended observer replays during one of those reports, use the strip
from frame zero without another decoder attempt. The strip needs an attached
view, keeps the screen on while playing, and never holds voice focus.
A step or seek sampling the old end cannot stop or redirect an immediate
replay, whether the replay uses decoded frames or the strip.
A seek from Ended retires the old fault too. Releasing the replay decoder
under pressure cannot revive a completed decoder report.
If opening inside an Ended observer fails during seek or pressure, defer
replacement until the owner repairs accounting. The retired visit stays silent
and its fault callbacks stay inert through both refund paths.
An immediate Paused observer may report a model withdrawal during seek, step,
pressure or another fault. A failed refund keeps that first diagnostic and both
charges. The interrupted command must leave the original frame intact. An explicit
seek can settle the refund and open a replacement on the same surface. A defensive
test also injects a replacement inside a diagnostic after a failed end refund.
Keep navigation queued in production as described above.

Background alone pauses the viewer. After a failed background refund and a minute
away, a fresh play first settles the old charge. Late decoder callbacks cannot
change either outcome. With a refused replacement, the return test expects stills
24, 48 and 96 while the evidence and words remain at 27, 39 and 119.
Poll picture on the viewer thread.
Draw the nearest one-second picture
with earlier ties and the words key for the exact timeline frame. Present that timeline
frame to the existing question. The P48.15 visit and shared bar own confirmation as before.

The fixture observes one synthetic moment through a local two-field world. This is no
engine-world, real rendering, caption, device, Android, remote configuration or release
proof. Require P48.14 bindStripTimes after validating the full P48.06 strip. A frame-only
binding near the end may have no still within tolerance. The synthetic tests cover
trim, background, replay, a clock advancing during a move and reopening on a shared
Surface. Check real clock and callback ordering, registration, routing,
thread serialization and 2D sink visibility at integration.
Keep P48.04/.08/.14, P19.22, P24.20, P46.18, P47.02/.03/.12, level 0, 2D, CAST-01,
LOG_ROW, P25.25, Book 1 owner GO, immutable approved P26.01, P26.25, independent P35 and
P42 reviews, P42.25 GO and P50 owner GO open. No formal acceptance or ledger change.
