# P38.22 · Voices and screen readers

## Translated speech

For voiced rows use the optional `subtitles/src/main` together with `player/src/main`, P38.14 and P38.16.
Create one `SpokenSubtitles` per surface on the shared host and UI dispatcher. Supply the same
player, language tables and polite reader, plus silent callbacks for sound descriptions and the
caption. On each authorized occurrence call `present` with the resolved marks, line index,
measured asset duration in milliseconds, director's grant, speaking state, text key, language
tag and any localized speaker prefix and descriptions. For connected calls pass the same
`callListening` check as for `voiceFor` below. Use a new occurrence on replacement.
Keep the existing host's settings and skip callbacks. Unvoiced lines still use the base host.

Draw the supplied `SubtitleLines.Line` using `display(pressed)` and P27.10. Offer Original only
when `hasOriginal` is true. The reader always uses the complete selected caption, regardless
of the button or reveal position. A stale caption stops sampling the player when its own
request ends. A missing translation preserves the original state. A false result flags a bad
asset declaration or span for review. The host already has the source caption without a voice
request in that case.

Supply the speech-profile duration and pause-aware elapsed time in the row's `SpeakingState`.
Start that clock at caption display, after any previous output and sound descriptions have drained.
Sample sound policy in the host. Only the host starts a voice. A muted start, a busy voice path or
a refused clip uses the P38.16 profile position within the P38.14 marked span. A started recording
uses the player position until drain, then shows the full line. Replacing or skipping the occurrence
retires its clock. A zero-duration profile shows the whole line immediately. Profiles longer
than the media duration range use the same clamped elapsed time on the full Long clock.
When the reader is active and the voice is unavailable, it reads the complete caption once,
even during a partial reveal.

The profile clock can dispatch UI events during a read. Recheck the current occurrence
and playback state before using its sample. Three cases in `SpokenSubtitlesTest` failed
before this check and passed in the 176-test joint JVM suite. Replacing a muted line now
finishes its caption at 400 ms instead of 100 ms without sampling the replacement at
150 ms. Skipping a queued line finishes its caption at 400 ms instead of 200 ms and
prevents the clip from opening. If the same line starts playing during the read, its
caption immediately uses the clip position of 175 ms instead of the profile's 100 ms.

Run `SpokenSubtitlesTest.muteDuringPositionReadCannotLendTheRenewedCallClockToTheRetiredCaption`.
Mute during a position read, drain inline and lose the cut reply. The reader waits for
confirmation, then reads the first translation once. Unmute and start the next line on
the renewed listener using the same grant. The outgoing position used to return the next
line's 150 ms. Checking the occurrence again after sampling now returns the full 400 ms
for the retired caption. A late callback and skip leave the new line untouched.

Run `SpokenSubtitlesTest.reattachingBeforeEitherStartRunsKeepsTheSilentClockAcrossRenewedCallFocus`.
Detach a queued call, renew its listener on the same grant and reattach before either dispatcher
callback runs. The withdrawn start does nothing. At 400 ms of an 800 ms profile, the retry
checks the original listener. Previously the 400 ms caption jumped to 0 ms during that check.
It now stays at 200 ms and advances to 300 ms without opening a clip. The reader announces
the translation once. Only the next occurrence plays on the renewed listener.

The binding enters P38.13 on the existing UI dispatcher. Its first suspension waits for the
clip to drain. Until then, a caption read during focus checks or clip open uses the silent
profile. If the player gains an earlier suspension point, use an explicit playback-start
signal before switching clocks.

Run `SpokenSubtitlesTest.mutedTranslationKeepsItsFinalSpaceUntilTheLongProfileEnds` in the joint suite.
With a 400 ms mark, the old conversion through a floating-point fraction showed the final space
at `Long.MAX_VALUE - 1` of `Long.MAX_VALUE` ms. The new clock rounds once to the nearest marked
millisecond, with ties rounded up, and holds at 399 until the profile ends. A matching
`Int.MAX_VALUE` mark and profile also preserve the last millisecond after a refused voice.

To reproduce, run `SpokenSubtitlesTest.mutedTranslationUsesProfilePaceAndOriginalDoesNotRestartTheReveal`
in the joint suite. With an 800 ms profile and a 400 ms mark, a silent two-word translation used to
show both words immediately. At 400 ms of profile time the layout now shows only the first word.
Original and reduced motion still allow the entire line to be seen.

From the checkout root set `D` to the checkout of `book2/work-d` at
`ffa1ddf486aedcd962616635bd95e242ad8d5c73` (D51). Set `LIB` to the jars listed below including
coroutines 1.11.0. Run `bash proposals/book2/H/P38.22/subtitles/check.sh`. It verifies all
three D input hashes, uses the P38.14 fixture types and runs the joint Kotlin suites.
In `SpokenSubtitlesTest`, mute during playback waits for confirmed silence, skip retires
the pending fallback, and replacement on a shared call grant retains only its own clock.
All samples and reader events are synthetic. Platform integration and physical audio remain open.

## Transport drain

Create one `VoiceSink(occurrence)` for each recording.
Bind `VoiceTransport(play, cut, sink::awaitDrain, sink::isDrained)::speak`.
On the UI thread submit every buffer, including the final fade, with `sink.submit { retire -> write(buffer, retire) }`.
The writer returns false only for a definite rejection. Keep the retirement callback if a write loses its reply.
Deliver it on the same thread when that buffer's last sample has played or been permanently discarded.
Queue acceptance, decoder completion and a request to flush provide no such guarantee.

Send `CLOSED` after the last submission. This seals the sink against future writes. It acknowledges drain when
each accepted buffer has retired, including buffers that finished before close. Each callback counts once.
Start a fresh sink on replacement so old callbacks cannot release the next recording. A missing retirement
keeps speech blocked. Physical sink acknowledgements still need a production adapter and device verification.

Run `VoiceSinkTest.cancelledListenerAtHandoffCanRecoverOnlyAfterTheOldFadeRetires`. Replace the playing
line, report cancellation and close, then drop the outgoing surface's drain callback. Previously the next
description and caption waited forever. Call `host.reconcile()` after the missed callback. The host checks
the original sink for closure and retirement of every buffer, including the fade. The producer must still
supply the result, just as the P38.13 player needs both the outcome and final silence. Late callbacks are harmless.

Run `VoiceSinkTest.emptyQueueBeforeMuteCannotHideAFadeAddedBeforeClose`. Retire the first buffer, mute,
submit the fade and close. Repeating the first callback leaves the reader silent until the fade retires.

For a callback transport with separate producer and sink signals, bind `VoiceTransport(play, cut, awaitDrain)::speak`.
Report `CLOSED` once no more samples can be queued for the occurrence, including any fade. This arms a listener
on that occurrence's sink. Acknowledge only final silence, immediately if already drained. Preserve the outcome
callback even after closure. A failed registration can be retried by `host.reconcile()` with the same ID.

Run `VoiceTransportTest.muteDuringFadeWaitsForTheResultEvenIfTheSinkDrainsFirst`. Mute, close the producer and
acknowledge the sink. The reader waits for the missing cancellation result, then reads the caption once.
The pinned clip player lacks these acknowledgements. These signals and fade requests are synthetic.

## Host and reader

Use one `SpokenA11yHost(readerOn, soundOn, defaultOutput)` on the UI thread for the recorder and connected call. Supply `present(line, output)` with each surface's `SpokenOutput(show, readPolitely, speak)`. Occurrences strictly increase across surfaces, including revisits. Reuse an ID for focus changes or recomposition. Send `skip(id)` on skip and `output(readerOn, soundOn)` for settings changes.

When a surface temporarily loses its output, call `setAttached(id, false)` before disconnecting it.
Keep the request's listener or probe alive and keep forwarding settings. Mute and skip can still cut
the existing request. The host holds new displays and speech until the same binding can accept them
again. Then call `setAttached(id, true)`. This checks the original request for missed callbacks and
applies the latest reader and sound settings before continuing. A different surface presents a new
occurrence. A permanently dismissed line needs `skip(id)`. Late attachment changes for old IDs are ignored.

A queued recording or scoped call can still be waiting for the UI dispatcher when the surface
detaches. The host withdraws that exact start before it can open the clip. It keeps the displayed
caption and samples settings on return. A fresh voice token makes the old dispatcher callback harmless.
A recording that already started still waits for its own drain on cancellation.

Run `SpokenA11yHostTest.replacementDuringQueuedWithdrawalRetiresOnlyTheOldVoice`.
Detach a queued voice and present the same caption muted on another surface during withdrawal.
The host formerly tried to defer the retired token and threw. Only the replacement now reads.
If withdrawal fails, `replacementDuringRefusedWithdrawalCutsTheOldVoiceBeforeStartingTheNext`
checks that the old voice receives one cut and the replacement waits for silence.

Run the three withdrawal cases in `SpokenA11yHostTest` alongside the replacement checks.
In `reattachingInsideRefusedWithdrawalRecoversTheMissedCancellation`, reconnect during
withdrawal and let the old request's probe confirm silent cancellation. The host used to
miss the probe. It now checks once and reads the caption. In
`focusLostDuringSuccessfulWithdrawalCannotRestartTheVoiceOnReturn`, report audio focus
loss before a queued start is withdrawn. The host previously retried the recording on
return. It now reads the caption once. In
`naturalEndDuringRefusedWithdrawalWinsOverFocusLossAndLateCancellation`, a confirmed
natural end suppresses the caption and the next line keeps its own skip action.

Run `SpokenA11yHostTest.inlineWithdrawalReceiptAfterReaderInterruptionRetriesOnlyTheQueuedVoice`.
Interrupt the description and restore the reader before cancellation drains. Detach the queued
recording, confirm `NOT_STARTED` inside a successful withdrawal and reconnect. Previously the
reader spoke the caption instead of retrying the recording. The host now retries only the queued
start and keeps its display. Late reports cannot release the replacement. In
`losingFocusAfterInlineWithdrawalReceiptStillRevokesTheRetry`, losing audio focus before the
withdrawal returns blocks that retry and the reader announces the caption once.

Run `SpokenOutputTest.focusLossAfterInlineWithdrawalThroughSpokenOutputStillBlocksRetry`.
The callback adapter used to discard audio focus loss immediately after a queued dispatcher
reported `NOT_STARTED` inside withdrawal. The host retried the voice on return. The adapter now
forwards a loss of permission for that same token until withdrawal returns. Only the reader
announces the caption. A late finish cannot release it, and a late loss cannot cut the next
recording. The dispatcher is synthetic. A thrown request still supplies no proof of silence.

Run `SpokenLineOutputTest.detachedQueuedStartStaysSilentAfterFailedSampleAndOnlyTheNextOccurrenceRetries`.
Detach a call before running the dispatcher, then fail the volume read on return with the reader off.
Previously the clip opened while detached. The line now stays silent through repeated attachment and
unmute. The next occurrence samples again and can play on the director's existing grant.
In `skippedQueuedCallCannotSpeakOrReclaimItsLostGrant` and
`replacingAQueuedCallAfterGrantLossLeavesTheNewListenerAlone`, withdraw the call while the first
start is queued, then skip or replace the line. The retired line cannot announce, cut the replacement
or reclaim the voice path.

If the surface detaches inside a visual update, the host keeps that display and defers its speech
decision. On return it samples settings again when available, without showing the same item twice.
Run `SpokenVoiceTest.muteAfterDisplayBeforeReattachmentReadsOnceWithoutStartingTheVoice`.
Detach from the caption callback and lower the volume before the notification arrives. Previously
the host played the recording on return. It now reads the caption once. Unmuting before any speech
starts selects the recording instead. Enabling the reader after the first description is shown
preserves each description, including repeated text, in display order.

Run `SpokenVoiceTest.reattachingInsideDisplaySamplesMuteBeforeTheVoiceCanStart`. Detach, mute
and reattach before the display callback returns. The host used to miss that interruption
and start playback. It now samples settings again without repeating the display.

Run `SpokenVoiceTest.replacementDuringRefreshSamplesItsOwnSurfaceAfterAnInlineReturn`.
Replace the line while refreshing settings, then detach and return during the new surface’s
first settings read. The host discards that stale volume, samples again and reads the sound
before the muted caption. The same check after a description drains prevents a muted voice start.

An `output` notification delivered inside `sample` on the same attached surface takes precedence
over the returned snapshot, even when the notification repeats the previous settings. Each call
supplies a new settings object. The host keeps the last notification without retrying the read.
The existing checks for skip, replacement, detachment and failed reads still apply.

Run `SpokenVoiceTest.firstSuccessfulRetryHonorsMuteAfterAnInlineReturnDuringDescriptionDrain`.
Fail the first settings read, then present a new line with a sound description. During the read
after that description drains, reconnect the surface and report mute. Previously an extra read
overrode mute and started the recording. The host now reads the current caption once. The same
rule applies to an already displayed caption. A notification before reconnecting still needs
a fresh read, so a mute from the earlier attachment cannot suppress the new recording.

Run `SpokenVoiceTest.inlineMuteAtFirstSampleKeepsTheDescriptionEvenWhenSettingsWereAlreadyMuted`.
Report mute with descriptions visible inside the first read, then return an older snapshot
allowing audio and hiding descriptions. Previously the recording started immediately.
The reader now announces the sound, waits for its completion and drain, then reads the caption once.
In `inlineMuteDuringDescriptionDrainOverridesTheStaleSampleWithoutRetrying`, send mute during
the second read. The stale result previously started the voice after the description.
In `inlineMuteCannotAdvanceADescriptionWithdrawnDuringItsDrainSample`, skip the occurrence
in that same callback. Neither its next description nor its caption may appear.

Run `SpokenVoiceTest.failedSampleKeepsMuteThroughTheDescriptionAndRetriesOnReplacement`.
Report mute inside the first settings read, throw, then report unmute during the description.
Previously the recording started when the description drained. The reader now announces the
caption once. Skip it and present a replacement. The new occurrence waits for silence and can
play after its own settings read. In `withdrawnDescriptionIgnoresAnInlineMuteAndFailedDrainSample`,
skip during the failed read. The replacement announces the same description once on its own token.

Run `SpokenVoiceTest.detachedFailureCannotEnableHiddenSoundsOnTheFirstSuccessfulRetry`.
Hide sound captions and turn off the reader. Detach during a failed volume read, then return.
The failed line displays its description and caption in silence. Enable the reader during the
next successful read with a two-argument settings update. Previously the host announced the
hidden sound again. The next recording now plays once with the saved visibility intact.

Run `SpokenVoiceTest.detachedFailureOnSecondSoundDrainKeepsTheVoiceMutedOnReturn`.
Detach and turn off the reader during the second description’s drain, then fail the settings read.
Enable the reader and sound before returning. Previously the host sampled again and started the
recording. It now reads the caption once and waits for a new occurrence before retrying playback.
If the first read fails during detachment, descriptions remain visible on return even if the
reader has been switched off. In that case the entire line stays silent.

Run `SpokenVoiceTest.failedDrainSampleCannotMuteTheReplacementWaitingForReattachment`.
During the first description’s drain, mute, present a second occurrence, detach its surface
and throw from the old settings read. A late return of the old surface does nothing. Reattach
the new one. Its first successful read hides descriptions and starts its recording exactly once.

In `inlineReplacementKeepsItsOwnFailedReadSilentUntilTheNextOccurrence`, switch lines
inside the first read and fail both reads. Detach during the second read with the reader off.
On return, the description and caption appear silently even after unmute. Only the third
occurrence samples again and plays.

Run `PoliteReaderTest.detachedDescriptionResumesWithTheReaderAndMuteSettingsAtReturn` and
`VoiceSinkTest.muteWhileDetachedKeepsTheCaptionUntilTheSurfaceReturnsAndTheReaderIsOn`.
Detach during a description or recording, mute and confirm cancellation and drain before returning.
Previously the host sent remaining output to the absent surface. On return the reader now announces
only the remaining descriptions and the muted caption once. These JVM checks simulate attachment
notifications and audio completion. Android lifecycle wiring and TalkBack verification remain open.

In `PoliteReaderTest.equalMutedCaptionWaitsForTheOldReaderCancellationAfterDrain` and
`equalVoicedCaptionWaitsForTheOldReaderCancellationAfterDrain`, replace a muted caption
with identical words on a second surface. Detach both surfaces in turn. Report drain
before cancellation and reconnect the second surface. It waits for the old reader's
terminal result. The new occurrence then reads once if muted or plays once if unmuted.
A late completion and a repeated presentation leave its own skip action intact.

A replacement snapshots its text and descriptions immediately. If the previous surface is still speaking or fading, the host waits for confirmed silence before choosing how to present the new line. Turning the reader on during that wait includes each queued sound description. Unmuting before the first display allows a voiced line to play. Skipping a queued occurrence retires it, even if the same ID is submitted again.

Pass all candidate descriptions in order and a complete caption with any speaker label. The optional
`sample` callback checks settings at first display, after each description drains and before a cancelled
or unavailable voice falls back to the reader. For P38.08, read media volume once per sample and use
it for both playback and visibility. Visibility stays fixed for the current sequence.

```kotlin
val host = SpokenA11yHost(readerOn, soundOn, defaultOutput, sample = {
    val volume = mediaVolume()
    SpokenA11yHost.Settings(readerOn, soundOn && volume > 0, captions.visible(volume))
})
```

Keep this read synchronous on the UI thread. A thrown exception keeps the last reader setting, shows descriptions and disables playback for this start. The next occurrence retries. A skipped or replaced line discards its sample. Continue sending `output(readerOn, soundOn, soundCaptions)` on changes to interrupt current playback when necessary. Without a sampler send it before presenting as well. The two-argument form retains the last visibility, initially true for already filtered descriptions. Changes to visibility after first display apply to the next occurrence so they cannot split a sequence or replay a sound.

Keep visual updates silent. Route each reader request once to the polite region and acknowledge it when speech ends. Posting the announcement cannot establish completion. Each visible sound description precedes the line. A playing recording suppresses the caption announcement. Muted, unvoiced or rejected recordings allow one polite caption if enabled.

If settings change during a cut, wait for silence before choosing the next announcement. A recording cancelled by mute gets one caption if the reader is on when the fade drains. A recording confirmed as fully played stays silent even if mute arrived between `FINISHED` and `DRAINED`, in either order. Reserve `FINISHED` for a natural end. A bare cut acknowledgement counts as cancellation. A cancelled sound description stays retired. The remaining descriptions and caption follow the settings at cancellation completion. Skipping or replacing the occurrence still drops its remaining speech.

Use `PoliteReader(post, cancel, probe)::read` as the reader callback. Keep each listener bound to its exact request, even for repeated text. Return false from `post` only if nothing was queued. Deliver all events on the UI thread. `POSTED` and `STARTED` never release playback. A terminal result (`FINISHED`, `CANCELLED` or `FAILED`) and `DRAINED` may arrive in either order. Report `DRAINED` only when this request has no pending or audible output and cannot restart. A momentary idle queue is insufficient. Failure before drain requests cancellation. Keep the listener until drain, including after a skip or surface change. An optional nonblocking `probe` can recover missed events for that same token.

For a callback player use `SpokenVoice(play, cut, probe)::speak`. Keep the listener and probe bound to the original occurrence. Return false from `play` only for definite rejection before any audio is queued, such as a held voice path. For accepted requests, report a terminal result and a separate `DRAINED` after all output, including any fade, is silent. The same rules apply to the polite reader. Audio focus loss requests a cut. Neither focus loss nor the return from `cut` counts as the terminal result. Exploring the screen leaves audio focus alone.

If `play` or `post` throws, the host requests one cut because speech may already be queued. Keep the listener or a working probe available for that request. A failed cut or probe leaves the last confirmed events intact. Without both an outcome and a drain signal, later speech waits. To reproduce, run `SpokenVoiceTest.playThrowsAfterQueueingAndTheCaptionWaitsForTheActualOutcomeAndDrain` and its reader counterpart `readerPostThrowsAfterQueueingAndTheDescriptionStillOwnsThePath`.

Run `SpokenSurfaceTest.lostDispatchReplyDisarmsAQueuedVoiceButAnOpenedCallStillNeedsItsOwnDrain`.
Have the UI dispatcher throw after queueing a recording, then after opening a call inline.
Previously the exception escaped before the host received its cancellation handle.
The queued recording now cannot open, even if its task runs while the reader speaks.
The opened call gets one cut. Its caption waits for the original player's confirmation
of silent cancellation. The test simulates that confirmation at 30 ms. Elapsed time alone
never authorizes the reader.

The first terminal result observed through a callback or a probe decides whether the line was heard. A mute cut after `FINISHED` may itself report cancellation or failure. That cleanup cannot trigger a second reading of a completed line. Conversely, a late finish cannot erase an interruption. If the first probe reports conflicting results together, treat playback as interrupted because the probe supplies no event order. In every case wait for `DRAINED` before allowing the next output.

Bind each accepted start to its own `SpokenOutput.Request`. For a suspending player, call `request.start(ui, report) { ... }` with a UI coroutine context and the exact marks, index and owner captured by that line. Map a definite rejection such as `SpokenResult.Shown` to `NOT_STARTED`, completed and drained speech to `FINISHED` and confirmed silent cancellation to `CANCELLED`. A skipped queued start cannot open the player. Once playback starts, failures and audio focus loss require a cut and confirmed silence. A rejected reader request leaves the visual text available.

The old output owns cancellation and status until silent, including across surface changes. Stop only that request, with a requested 30 ms voice fade or 0 ms reader cancellation. Acknowledge when no queued speech or fade remains. Call `host.reconcile()` after a missed callback. A nonblocking request status may return an independent signal or `null` when uncertain. A timeout cannot establish silence.

To reproduce a missed callback during a cut, run `SpokenVoiceTest.recoveryRequestedDuringCutWaitsForReturnAndProbesTheFadingVoiceOnce`. Mute a recording and have the cut report `CANCELLED`, then call `reconcile()` twice before returning. Only the probe has `DRAINED`. Previously both calls were lost and the caption never played. The host now probes once after the cut returns and reads the caption once. The same rule applies when a reader calls `reconcile()` before its post returns. A completed request cannot transfer its probe to the next line.

To reproduce, run `SpokenVoiceTest.zeroVolumeBeforeTheNotificationArrivesReadsTheSoundThenTheMutedCaption`. Queue a described call during a recorder fade with captions off, then drop volume to zero before drain without delivering a volume notification. Cached flags started the second recording. The sample now reveals the sound and waits for its reader to finish and drain before reading the caption once.

Run `SpokenVoiceTest.muteDuringDescriptionDrainReadsTheCaptionInsteadOfOpeningAudio`. Let the
description finish, mute before the reader drains and delay the settings notification. Previously
the voice still started. The host now reads the caption once after drain. Unmuting in that gap allows
the recording after the last description. Unmuting during a voice cut never restarts that recording.
If it was interrupted, the reader setting at confirmed silence decides whether to read the caption.

The optional `player/src/main` source for `:ui:phone` binds the P38.13 draft directly. Create a fresh
`SpokenOutput` when presenting each voiced line. Use the same UI dispatcher for the host and player.
For recordings use `player.voiceFor(line.occurrence, marks, index, owner, ui)`. For calls capture the
director's existing grant and the exact listener returned by `listen` or `listenSelected` for that
focus interval. Keep both immutable, even if the next interval reuses the grant.

```kotlin
val callListening = {
    stillSelectedAndActive() && audio.holdsVoice(call, grant) && audio.listening(call, listener)
}
val speak = player.voiceFor(line.occurrence, marks, index, grant, ui, callListening = callListening)
host.present(line, SpokenOutput(show, reader::read, speak))
```

The director supplies `stillSelectedAndActive` from the current selection and Active receipt.
Passing `callListening` selects `speakCall`, which checks focus before opening a clip and again
after open. Omitting it preserves the older grant-only path, which cannot detect listener changes.
Recordings ignore the call check. The binding snapshots the marks and rejects stale occurrences.
Once playback starts, cut on focus loss and wait for the original player to confirm silence before
changing listeners or allowing another announcement.

Run `SpokenLineOutputTest.renewedCallFocusDuringDescriptionDrainReadsOnceBeforeTheNextLinePlays`.
Replace the listener while the description drains. Previously the old request opened a clip on
the renewed grant. The host now reads the caption once and only the next line starts playback.
In `SpokenSubtitlesTest.losingCallFocusWhileOpeningReadsTheTranslationOnceAtTheSilentProfilePace`,
pause the call inside clip open. The translation stays on its silent clock and the director
keeps the grant. These checks use D51 call state and a synthetic clip.

Run `SpokenLineOutputTest.failedMuteCanRetryButOnlyThePlayerDrainReleasesTheCaption`. Mute while the
clip sink throws on cut, restore the sink and call `host.reconcile()`. Previously the host waited without
retrying. Reconciliation now repeats the pending cut for this request. P38.13 ignores repeats while a fade
is in progress. The recording keeps its grant until the player confirms silence. A skipped line drops its
caption, and a later line on the same call grant starts with no pending retry.

For the joint JVM check, add this folder's `src` and `player/src` to the P38.13 compilation including its test fixture. Run `studio.ui.phone.SpokenLineOutputTest`. Keep `player/src/test` in that joint check because it uses the internal media constructor and `FakeLineClips`. The UI receives a player instance. Production construction inside `:media` still needs an adapter for the pinned clip player with confirmed completion and drain. Only the synthetic clip supplies those signals here. Measured fade, Android integration and wiring to P38.08, P27.23 and P28.23 remain open.

From this directory in Bash with JDK 21 and LIB pointing to the Kotlin 2.5.0 compiler and runtime jars plus JUnit 4.13.2 and Hamcrest 1.3, run

```bash
set -eu
out=$(mktemp -d)
trap 'rm -rf -- "$out"' EXIT
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out" src
java -cp "$out:$cp" org.junit.runner.JUnitCore studio.ui.phone.SpokenA11yTest \
    studio.ui.phone.SpokenA11yHostTest studio.ui.phone.SpokenOutputTest studio.ui.phone.SpokenSurfaceTest \
    studio.ui.phone.PoliteReaderTest studio.ui.phone.SpokenVoiceTest studio.ui.phone.VoiceTransportTest \
    studio.ui.phone.VoiceSinkTest
```

For the synthetic joint run, continue in the same shell. Set `CALL_AUDIO` to the P28.12
`CallAudio.kt` draft. Use the P37.02 ID fixture and a temporary copy of the P38.06 data
class without serialization annotations or serializer imports. This checks playback only.

```bash
cp="$cp:$LIB/kotlinx-coroutines-core-jvm-1.11.0.jar"
sed '/^@/d; /^import kotlinx.serialization/d; /^import studio.script.model.AssetIdSerializer/d' \
    ../P38.06/src/main/kotlin/studio/script/model/ir/SpokenMarks.kt > "$out/SpokenMarks.kt"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect -jvm-target 17 \
    -classpath "$cp" -d "$out/joint" ../P37.02/checks/AssetId.kt "$CALL_AUDIO" "$out/SpokenMarks.kt" \
    ../P38.13/src src player/src
java -cp "$out/joint:$cp" org.junit.runner.JUnitCore studio.media.SpokenLinePlayerTest \
    studio.ui.phone.SpokenLineOutputTest
```
