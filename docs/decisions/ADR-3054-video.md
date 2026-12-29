# ADR-3054 · Films, and several cameras on one clock

Accepted 29 December 2026 for Phase 54

## Context

A player must be able to stop a film at a frame, answer inside it, and drag up to six cameras along one line. A cheap phone has one video decoder
that can be trusted, may lose it to another app, and may fail on a file the makers never tried. No answer of a story may depend on that.

## Decision

One module, `:media:video`, owns every decoder. Everybody else holds a `ClipPlayback`: a clock that belongs to us, with or without a decoder behind it.
Frames, not milliseconds, are what is stored, asked and compared. Where no decoder is to be had, the still nearest to the frame is drawn from a
sheet of stills, and the clock runs on.

- **ExoPlayer (Media3)**, already in the build for sound, without its interface parts. It reads the pack's file in place, so films are packed uncompressed.
- **H.264, High profile at most, constant rate, a key frame at least every half second**, in two sizes with the same frames. Every phone since API 26
  must decode it. HEVC and AV1 are smaller, but AV1 is missing in hardware on older phones, which are the ones that need the help.
- **One decoder is the law, two only when the phone's own list and tier permit it.** Roles rank who gets it: `MAIN`, `SECOND`, `NEXT`. A wall of six cameras
  decodes one; the other five are stills.
- **A texture inside Compose** and not a window of its own, because the film is cropped, zoomed, dimmed and laid half through over another. That costs one
  more composition on the GPU, to be measured on a phone (budget in `budgets.md`).
- **While the finger moves, stills and key frames. When it stops, the exact frame.**

## Alternatives

- One film holding all cameras in a grid: one decoder and perfect step, but no camera could be larger than a sixth of the picture, no clock could be
  slid, and a camera could not be left out.
- A sequence of images: exact and simple, ten times the weight.
- The platform's own `MediaPlayer`: seeks to a frame since API 26, but says little about a lost decoder and cannot join two pieces without a gap that
  differs from phone to phone.
- A decoder for every camera: how many a phone can hold is known only by asking it, and the number can fall while the wall is open.

## Consequences

The fake runs the same clock as the player, so every rule about frames, following and gaps is tested without a phone. What is left for a phone is written as
such: the time until the exact frame stands, dropped frames, memory with a wall open for ten minutes.
