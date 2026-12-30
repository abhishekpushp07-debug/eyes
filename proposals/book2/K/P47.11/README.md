# P47.11 · Sound on a small phone

Run `bash proposals/book2/K/P47.11/run.sh lib build-audio` from a checkout or
`bash K/P47.11/run.sh lib build-audio` from the extracted checkpoint. Use a fresh
output path, JDK 17+ and existing Kotlin 2.5.0 and JUnit 4.13.2 jars. The runner
compiles P47.05 with the proposed P47.02 tier enum and stand-ins for the two
P23.02 data declarations. No audio, title or device access.

Eighteen JVM tests use fake handles. On each tier the stress test drives 5,000
visits across 40 app IDs, then rotates through five more synthetic title IDs.
It measures a 6,000,000 byte peak, 1,500,000 after critical pressure and zero
after background. P23.02 keeps its per-title ceiling of 1,500,000 decoded bytes
and six simultaneous cues on Floor, Mid and Reference. Lite allows four.
The 6 MB limit applies to all loaded cues together. P47.05 can reclaim cold
samples sooner. These are declared costs and synthetic traffic only.

## Refunds under pressure

The pool samples the process total before reducing its charge. Two Lite
checks change another pool by zero or one byte just before expiry or
background. Exactly at hard there is no fallback. One byte over, the peak
and the next foreground request for stills and backdrop removal survive
the cue refund. That request is consumed once.

Background closes every player, stream, sample and engine first. If another
pool cannot report, the sampling error reaches the owner. The closed samples
keep their accounting charge. Repair reporting and retry background or open
on the same owner. A failed retry cannot start another engine. Keep the
owner until the refund succeeds, including before a tier change.

On each tier a cancelled pack worker still owes seven bytes while ten cue
bytes await a background refund. After critical pressure the next open
settles only the cue refund. The same ten-byte cue fits again. A second cue
needs seven bytes and must wait for a successful worker release and another
open. Duplicate completions from the previous screen cannot release a new
player, even at the simultaneous voice limit. Playback and stream handles
are synthetic. No real voice grant or drain acknowledgement is exercised.

## Interrupted expiry

Leave an eight-byte cue behind and start a two-byte cue with a bed and a
spoken line. Make the pack meter fail. At 599,999 ms expiry does nothing.
At 600,000 ms it reports the failure and leaves the cue, player, streams
and charge intact. Open another app with the same cue and bed but a new
line while the meter is still down. The previous player and line stop.
The new screen owns playback even though the overdue refund throws again.
Opening a screen can therefore succeed in part. Retry the current screen
after repair to admit missing cues. A sample already due at entry must be
released and loaded again before it can play.

Fill the new screen's cue slots. Fail a critical trim, restore the meter
one byte over hard and retry expiry or send moderate pressure first. Both
routes release exactly eight bytes, record the peak and request fallback
once. Duplicate old completions leave the new players at their tier limit.

On every tier, change just the file, decoded cost or gain of a visible cue
while keeping its title, app and cue ID. Interrupt the open when another
sample expires. The old handle still counts toward the ceiling, but neither
screen can use it. The unchanged cue and bed keep playing with the new line.
Retry the open and verify that the replacement plays through the newly loaded
handle. A delayed completion cannot close a player on the new screen.

Repeat with a backend refusal on the first retry. The expired sample and
old definition close once each. Report one load failure against the new file
and return the failed load's charge. Critical pressure must leave only the
two-byte shared cue, its player, the bed, the new voice and the engine.
Neither screen can play the changed cue until the next open succeeds with
a fresh handle.

In the last variant a renderer holds the other eight bytes. The meter fails
during the draw refund, background and reopen. All players close, while two
cue bytes and eight draw bytes remain charged. No second engine starts
until the meter returns. Only the shared cue fits then. Fail the draw refund
again during playback and deliver old completions twice. The new player
survives. After the draw refund succeeds, opening the same screen admits
the changed cue. Old releases cannot stop either player. Background returns
the total to the pinned baseline.

## Reusing the same voice file

An open bed can continue across apps within a title. An open voice with
the same ID can continue only within the same title and app. Changing
apps closes that voice before asking the backend to stream the file again.
If the backend cannot obtain the P38.13 grant it returns null. Keep text
available and retry only on another open. The backend remains responsible
for listener identity, grant arbitration and confirming silence.

The interrupted expiry test holds the voice path while switching apps with
identical audio. The old voice stops before the failed refund. The bed and
shared cue survive. After recovery, reopening admits the voice once. Two
more opens in that app reuse it. Changing title replaces both streams.
This uses a synthetic refusal and synchronous handle closure on every tier.

## Host contract

Register one AudioBudget on the serial memory owner with a monotonic clock.
Call open with a fresh VisibleAudio for the current foreground screen and pass
that same instance to play. Supply one validated definition per title and cue ID
within a screen. Identical repeats are fine. Use a new title namespace for a new
pack revision. Shared visible samples stay pinned. Call expire on the owner at
the ten-minute deadline after leaving an app, even without another screen change.
Call background before replacing the engine or changing effective tier.
The tier is fixed at construction. A tier change also needs a fresh memory owner.

Use conservative decoded costs. Charge before loading, including pending work.
The backend cleans up partial allocations and returns null on refusal or failure.
Handle closure and reporting must be synchronous, nonthrowing and non-reentrant.
Post completions asynchronously to the same owner. Keep P23.02 readiness,
pitch, gain and throttling in the backend. A rejected play drops immediately.
The voice stream requires P38.13 path arbitration. A held path keeps text
available. The stream handles must never load a whole bed or voice into memory.

Real SoundPool sample unloading, asynchronous decode failure accounting,
stream playback, marks and fades, the expiry timer, P47.15 generated stress
input, Android integration and device measurements remain open. Preserve
P25.25, Book 1 GO, approved immutable P26.01, P42.25 GO, CAST-01, LOG_ROW,
level 0 and the 2D fallback. No formal acceptance.
