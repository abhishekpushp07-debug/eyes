# Listening sheet

Listen first for the arrival cue under a line of dialogue in chat at peak tension.
Then compare a call with the same room before, during and after a line.
Check whether the room comes back smoothly and the cue stays distinct on a phone speaker.

The numbers are linear gains at the default title scale. Read each tension column from
left to right as **calm / uneasy / alert / peak**. A speaking voice plays at 1.0.
The table rounds to five places. The checks use the unrounded values.

| Context | State | Ambient | Tension by band | Cue total | Ramp (ms) |
| --- | --- | --- | --- | --- | --- |
| CHAT | rest | 0.05000 | 0.00000 / 0.01000 / 0.02000 / 0.04000 | 0.14000 | 200 |
| CHAT | voice | 0.01256 | 0.00000 / 0.00251 / 0.00502 / 0.01005 | 0.14000 | 200 |
| VOICE_NOTE | rest | 0.04000 | 0.00000 / 0.00500 / 0.01000 / 0.02000 | 0.10000 | 200 |
| VOICE_NOTE | voice | 0.01005 | 0.00000 / 0.00126 / 0.00251 / 0.00502 | 0.10000 | 200 |
| RECORDER | rest | 0.03000 | 0.00000 / 0.00500 / 0.01000 / 0.02000 | 0.08000 | 200 |
| RECORDER | voice | 0.00754 | 0.00000 / 0.00126 / 0.00251 / 0.00502 | 0.08000 | 200 |
| CALL | rest | 0.04000 | 0.00000 / 0.00500 / 0.01000 / 0.02000 | 0.12000 | 200 |
| CALL | voice | 0.01005 | 0.00000 / 0.00126 / 0.00251 / 0.00502 | 0.12000 | 200 |
| SCENE | rest | 0.06000 | 0.00000 / 0.01000 / 0.02000 / 0.04000 | 0.10000 | 200 |
| SCENE | voice | 0.01507 | 0.00000 / 0.00251 / 0.00502 / 0.01005 | 0.10000 | 200 |
| STREAM | rest | 0.05000 | 0.00000 / 0.00750 / 0.01500 / 0.03000 | 0.10000 | 200 |
| STREAM | voice | 0.01256 | 0.00000 / 0.00188 / 0.00377 / 0.00754 | 0.10000 | 200 |
| LOCK | rest | 0.02000 | 0.00000 / 0.00250 / 0.00500 / 0.01000 | 0.15000 | 200 |
| LOCK | voice | 0.00502 | 0.00000 / 0.00063 / 0.00126 / 0.00251 | 0.15000 | 200 |

## Headroom

P38.02 sets voice at −2 dBTP and bed and tension at −6 dBTP. Cue intake allows
−6 ± 0.25 dBTP, so the calculation uses −5.75. Convert each limit to amplitude
with `10^(dBTP / 20)`, multiply by gain and add the peaks in phase. Allow 1.415
times each looping layer for the two tracks in an equal-power crossfade.
A call may have its own bed alongside the ambient one.

The largest of 56 cells is chat at peak tension with speech, **0.882576**.
For interrupted linear ramps, take the maximum of each bus independently.
Include two beds at 0.06 each, tension at 0.04, cues at 0.15 and one voice at unity.
The resulting upper bound is **0.985171** of full scale. Even then the voice gain
exceeds the combined bed and tension gains by 12.90 dB. In settled speaking cells
the minimum gain margin is 28.98 dB. These are calculated margins before player
volume changes. Actual clarity on a speaker still needs a listener.

## Engine handoff

The title may scale ambient, tension and cues together from 0.5 to 1 inclusive.
Every peak increases monotonically with that scale. The engine selects a cell
using the tension band and whether a voice is playing. For calls use `CallMix.duckBed`.
Apply the ambient gain to the extra call bed before it joins the voice path.
Initialize levels before starting output and ramp from the current levels over 200 ms.
The focus policy's speech duck is already in the table. Retain its pause and stop decisions.

Set the UI gain with `busGain` using the enforced maximum number of simultaneous cue
streams, including loops and blips. The budget is shared equally across those slots.
The existing cue pool throttles repeated IDs. That leaves a global limit for the
host to enforce. Engine wiring, stream capacity, device peaks and listening remain open.

## Reproduce the synthetic checks

From the checkout root use the P38.02 draft and set LIB to the existing Kotlin 2.5.0
compiler and runtime jars with coroutines 1.11.0, JUnit 4.13.2 and Hamcrest 1.3.
Use JDK 21 and local Git objects for the pinned revisions. The script compiles
the Band declaration alone to keep Compose out of the host test.

```bash
set -eu
export REF=$(mktemp -d)
trap 'rm -rf -- "$REF"' EXIT
base=5318a2bce38e7d2a08aaed51390d89613e977155
calls=9d42d22da0ff1c21afe85b4980a697bd232a9d9c
media=media/src/main/kotlin/studio/media
for path in audio/{Bus,FocusPolicy,BedPlayer}.kt tension/TensionState.kt; do
    git show "$base:$media/$path" > "$REF/${path##*/}"
done
export CALL_AUDIO="$REF/CallAudio.kt"
git show "$calls:proposals/book2/D/P28.12/$media/call/CallAudio.kt" > "$CALL_AUDIO"
bash proposals/book2/H/P38.09/check.sh
```
