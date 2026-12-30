# ADR-3062 · The sound bench plays without ExoPlayer

Accepted by the lead of crew S08 on 29 December 2026. Not yet tried on a phone.

## Context

ADR-0001 names Media3 for long audio, and every voice note and bed plays through it. The bench asks for something else: a
finger that listens its way along the strip, a second that goes round and round, half speed, and faders that answer at once.
In ExoPlayer each grain of a drag and each round is a seek. A seek flushes the decoder and the track, and the default track
holds 250 ms and more behind the faders. That a drag would stutter is reasoned from its sources, not measured.

## Decision

For this one player `MediaCodec` decodes the file once, from front to end, into a file of plain frames. `BenchTape` plays from
any place in it, `LayerMix` makes two ears of the layers, and our own `AudioTrack` with 80 to 120 ms on the way brings them
out. The decoder is the phone's own, there is no new dependency. Everything else keeps Media3.

- The layers are kept at 24 kHz. Up to 9 kHz nothing is lost and what folds back below 8 kHz is 55 dB down. White hiss loses
  0.8 dB(A), pink noise 0.2 (computed). The pictures end at 8 kHz.
- Playing begins while the decoder runs. A place that is not decoded yet shows at once and sounds when it is there.
- The recording has the five channels of 5.0. An Opus decoder is taken to put them down as left, middle, right, back left, back
  right (`LayerDecoder.PLACES`), as libopus asks an encoder to order them. **No phone has confirmed this yet.** By Android's own
  book a channel mask means another order, left, right, middle. So a decoder that names a mask, or another number of channels,
  is refused: a swapped layer would tell the player something false.
- The file loses its name in the moment it is opened, so nothing stays behind, whatever ends the app.
- No room, no codec, other channels than the bench says, or any fault of codec or track end in `ClipPhase.ERROR`. The pictures
  and the words go on under the finger.
- The turned head changes level and dullness and delays nothing. On one loudspeaker the two ears add up, and half a
  millisecond between two copies of a voice cuts a hole at 1 kHz.

- Two rooms are compared through one track. `PairTape` goes from one recording to the other every two seconds behind one mixer,
  so neither can be louder, and the second does not take the speech slot from the first. Only their rooms are decoded.

## Consequences

- Cache: 48 kB a second for each channel that a layer uses. All five need 14.4 MB a minute and 144 MB for ten, a voice without
  sides with room and one sound behind it 8.6 and 86. 50 MB always stay free.
- What the player sees of it: on a phone with less than about 200 MB free, a recording of ten minutes with all five channels
  opens without sound. The pictures move under the finger and the words stand beside them, the written road, and every
  question can be answered there.
- The quirks of decoders that Media3 knows are ours here. The file is therefore always the same: Opus, 48 kHz, packets of 20 ms.
- From finger to ear: at most 20 ms until the next piece, 80 to 120 ms of track, and what the phone adds. The ramp of 10 ms is
  heard from its first sample on.
- The track begins with what `getMinBufferSize` asks for, inside 80 to 120 ms, and gets 20 ms more each time it runs dry. 24 kHz
  is no phone's own rate, so Android gives us no fast track but its ordinary mixer, which takes about 20 ms at a time and wants
  two of them there. With 60 ms the thread had one such turn to spare. A track that runs dry puts a hole into the sweep, which
  clicks at both edges. The place is not lost: ear and line stop together and go on together.
- At 80 ms the way from finger to ear is 100 ms before the phone adds its own, at 120 ms it is 140. So a phone that needs the long
  way misses the 120 ms of P62.13. A sweep without a hole goes before a sweep that answers 40 ms sooner.
- One piece costs 0.05 ms of work on a desktop (JVM).
- A note that plays is handed over from ExoPlayer to the bench without a wait. It plays on while the layers are decoded and run
  beside it, unheard; as soon as both are within 25 ms of each other the bench takes the one voice of the title. What is left is the
  time between the last sound of the one track and the first of the other, on the paper one or two turns of the mixer, 20 to 40 ms.
  No phone has measured it. The decoder starts at the front, so a place far inside a long recording is reached later: at twenty
  times the pace of the ear five minutes take fifteen seconds. The note plays all that time, only the faders are not heard yet. A
  finger on the strip does not wait.
- On the way back the note starts anew in its own player at the place of the bench. That start is heard as a short pause.
- `LayerPcmTest`, `LayerMixTest`, `BenchTapeTest`, `BenchPlayerTest`, `PairTapeTest` and `BenchPairTest` hold everything except the
  calls into Android.

Only a phone can show: the time from finger to ear, ten minutes on the weakest phone without a gap, the order in which its decoder
gives the five channels back and whether it names a mask, whether the first frame lies where the encoder put it, and the lag of a
headset through the air, which the track measures by itself.

## Reversal

`BenchTransport` is the seam. An ExoPlayer behind it needs no change in `BenchPlayer` or on the screen. It loses the drag by ear
and the exact round. No pack and no save knows which of the two plays.
