# ADR-0022 · Evidence in motion

**Proposed · P48.01 · awaiting review.** Use a clip when time or motion lets the player test
a claim. Could the same question be answered from a still? If so, use the still. Keep the
silent P19.17 animated WebP loop unchanged as decoration. It carries no evidence.

## Playback

Reuse the Book 1 sound player library from P19.08. Keep its video implementation inside
`:media:video`. The viewer uses one interface, `VideoEngine.open(ClipRef)`, and receives
`ClipPlayback`. Library types stay out of the API. The host owns the controls and passes a
surface. It reads positions as zero-based frames, so the viewer, binding and simulator agree.
Write no decoder, player engine or streaming path. Exclude prebuilt player UI. Hold one
decoder lease across the app, release it on close, background, pressure or surface loss, and
keep the frame for resumption. Follow the P23.07 voice focus policy. A voice note and a clip
must never speak over each other.

Choose H.264 because it is the plan's required platform decode baseline. A newer codec
needs measured savings and a new decision record. Device testing remains open. Encode a
clip of up to 90 seconds at one constant frame rate, with matching frame counts and key
frames at most half a second apart. Both sizes must yield the same answers.

## Pack limits

P48.08 adds these release limits alongside the ordinary media budgets. Report the heaviest
clips on an episode overrun and block release for any excess.

| Use | Short side | Maximum | Delivery |
| --- | ---: | ---: | --- |
| Small clips | 360 px | 8 MB per episode | Required in the episode unit |
| Large clips | 540 px | 24 MB per episode | One optional companion per episode |
| Opening film | 540 px | 12 MB per title | Optional film up to 120 seconds installed with episode one |

Every installed episode plays offline. The companion never gates access. Fetch it only on
unmetered Wi-Fi after the next episode's required unit, never on Lite, and evict it first. Keep the
opening film skippable from its first frame. It cannot supply evidence or change story state.

## Equal answers

Require words on screen for speech and significant sounds. The writer supplies timed
captions and descriptions. Mark speechless clips explicitly. Missing speech captions block
release. The film always needs both text forms. Follow P24.01's fallback principle. Keep
a local 2D strip of stills and the words available on decoder failure. Reject an answer that
the strip cannot show. Level 0 must still play.

## Deferred work

- Phase 59 covers several cameras and two synchronized takes.
- Phase 60 covers video calls and live rooms with a picture.
- Phase 131 covers branching film.
