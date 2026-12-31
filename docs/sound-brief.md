# Sound brief for Episode 1

The player should hear the difference between a message in hand and an interruption from elsewhere. Keep the former short enough to disappear under the next line. Reserve the heaviest impact for the removal. The cut before that impact matters as much as the sound.

## Interface set

Deliver original mono Ogg Vorbis at 24 kHz. Peak-normalise each source with headroom to prevent clipping. Keep each cue below 400 ms and 12 KB for the default set. A title override has a hard encoded ceiling of 60 KB. No cue should resemble an alert from a real messaging app. Use the durations as editing guides. Leave the attack at the start of the file.

| Cue | Purpose | Current ms | Touch |
| --- | --- | ---: | --- |
| ui.send | The reply has left the draft box | 103 | Confirm |
| ui.receive | A new line while reading the thread | 58 | None |
| ui.receive.other | Group activity in another thread | 118 | Soft |
| ui.notify | Direct message outside the open thread | 187 | Soft |
| ui.pin | A clue saved for later | 97 | Confirm |
| ui.right | A correct answer | 164 | Confirm |
| ui.wrong | A rejected answer, without a scolding buzzer | 143 | Reject |
| ui.lock | The screen closes or the episode ends | 92 | Soft |
| ui.unlock | Control returns to the player | 88 | Confirm |
| ui.card | A new evidence card | 146 | Confirm |
| ui.paper | A paper is laid before the bench: a dull knock on wood | 121 | Tick |
| ui.removed | A member disappears and room sound cuts away | 286 | Thud |
| ui.reminder | An earlier commitment comes due | 246 | Paired pulse |
| ui.call | A missed or ended call, and a call in a chat | 295 | Ring |
| ui.ring | Somebody calls. Twice in three seconds, with the breath of the picture | 390 | Ring |
| ui.ringback | It rings at the other end. The same beat, lower and flat | 370 | None |

## Atmosphere

Deliver Ogg Opus. Aim for −23 LUFS integrated with 2 dB of true-peak headroom. Keep speech unintelligible in the crowd. Preserve a continuous noise floor at each end and leave two seconds for the equal-power overlap. Ambient assets have a 700 KB ceiling. The tension layer has a 500 KB ceiling. Voices also use Opus.

| Asset | Listening position | Loop in–out, ms | Measured LUFS | Bytes |
| --- | --- | ---: | ---: | ---: |
| room-tone | A quiet apartment with fan air and a city outside | 0–15,750 | −24.1 | 66,240 |
| crowd | Indistinct people across the evening venue | 0–15,750 | −22.4 | 66,218 |
| pressure | Air moving in a narrow shaft, under the highest tension | 0–7,750 | −25.3 | 29,391 |

These are original Sound ambience takes for Book 1. The pressure layer starts above 0.15 and follows the smoothed curve. When a voice note plays, duck both sustained layers by 12 dB over 200 ms. Keep all speech and cues on game or media output. Preserve the player's ringer setting. Audit comfort on both phone classes using the feel sheet.
