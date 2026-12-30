# Recordings for the sound bench

A bench recording is one voice note that the player can take apart: the voice, the room, and what lies behind. The tools do the
sums. This page is for whoever writes such a scene and whoever records it.

## What to record

Three separate tracks of exactly the same length, WAV, 48 kHz, one second to ten minutes. Never take a finished mix apart again.

| Track | What is on it | How |
| --- | --- | --- |
| Voice | Only the people who speak. Two sides when the scene asks "from which side" | A dry room. Two people: hard left and hard right |
| Room | The steady sound of the place: a fan, mains hum, a fridge, rain on a roof | One take, longer than needed, nobody breathes in it |
| Behind | What is far away: a siren, a train, a call over a loudspeaker | Mono unless the side matters. 10 to 20 dB under the voice |

A track may be missing. The voice must not be on the other two: the tool refuses more than a trace at -40 dB, because a player who
turns the voice down must not hear it any more.

## Four things a recording can prove

| Question | What the sound needs | What the tool checks |
| --- | --- | --- |
| Where was it cut? | A piece taken out of the **room** track, while the voice sounds whole | `--cut 6.4`: the hum really breaks there. A cut of a whole number of hum waves (20 ms with Indian mains) leaves no break |
| From which side? | Two voices, left and right | It prints from when to when each side is the louder. The compiler refuses a mark on the other one |
| When was it made? | One sound behind the voice whose hour stands somewhere else in the story, at least a minute after the beginning | The beginning follows from hour and mark, and the compiler works it out |
| Which other one is from here? | The same room track, or one from the same place, in both | `--same-room other-layers.ogg`: their hums agree. A wrong candidate must have another hum |

## So that it is fair

- Everything that answers a question is also written as a mark: what it sounds like, never what it proves. "Two long high tones, far
  away", not "the train". Half of the players will read it with the sound off.
- What lies behind should also be reachable without a fader for a careful ear: leave one pause of a quarter of a second in the voice
  over it. Those who hear it there have found it themselves.
- A sound that answers lasts at least half a second, or comes more than once.
- The hour of a sound is shown before the question, in another place and in other words.
- No real siren, station call or prayer that belongs to a real place on a real day. No real person's voice without their written yes.

## Make it

```sh
python3 tools/assets/soundprint.py voice.wav room.wav behind.wav --out titles/<id>/assets/audio/bench/e1/<name>
```

It writes the plain note, the layered file, one picture for each track, and what it measured, or it writes nothing and says why.
About 0.6 MB a minute. Then type the marks and hours as `docs/bindings/bench.md` shows. For a first try without a microphone
`tools/assets/soundscape.py` computes the three tracks from a small score.

## Before it goes into an episode

Listen on one phone loudspeaker, on cheap earphones, and once with the sound off. If somebody finds the answer in the loudspeaker of the
phone before touching a fader, the sound behind is too loud. If nobody finds it with the voice turned off, it is too soft.
