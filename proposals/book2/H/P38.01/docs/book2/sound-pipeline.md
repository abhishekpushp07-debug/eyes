# From a take to a listening pass

Offline draft. Work locally in a private staging folder. Keep raw takes, permissions,
names, measurements and reports out of the player package. Never upload a take.

| Sound | Who makes it and which intake setting to use | Draft limits | With sound off |
| --- | --- | --- | --- |
| Heard words in notes, recordings, calls, places and shows | Approved performer or disclosed synthetic voice · `--kind voice` | Mono Opus in Ogg, at most 48 kbps. Aim for −19 LUFS, peak below −2 dBTP. Match each note tag within one second. | Show the speaker and timed words on every branch. |
| Places and rising tension | Sound designer · `--kind bed` or `--kind tension` | Opus, up to 700,000 or 500,000 bytes respectively. Aim for −29 or −32 LUFS, peak below −6 dBTP. | Display the writer’s description at each meaningful change. |
| Phone cues and tones | Sound designer · `--kind cue` | Mono Vorbis, up to 400 ms and 60,000 bytes for a replacement, 12,000 for a built-in effect. Aim for −6 dBTP within 0.25. | Show the event and describe any extra information in the sound. |

LUFS measures loudness across a take. Allow half a unit either way. dBTP measures peaks.

**Five rules.** Never tell anything by sound alone. Never voice text messages.
Record consent before using a performer’s take. Never imitate a real person with a machine.
The builder neither performs nor writes descriptions.

1. **Brief** — Owner and writer choose the sound, who makes it and what must remain clear on mute.
2. **Take** — Record or obtain a licensed WAV. Keep signed consent offline and link its
   reference privately. For synthetic speech record tool, model and `imitates = "nobody"`.
3. **Intake** — From `P38.02/tools/audio`, use the command below with an existing private
   directory, a fresh ID and accurate credits. Replace the test values and select the kind
   above. Use the actual source, one of recorded, synthetic, library or generated.
   The example uses generated test noise. Select recorded for a performer, synthetic for machine
   speech and library for licensed stock. Intake alone grants no permission.

   ```sh
   python3 intake.py STAGING take.wav --as sample --kind voice --source generated --by fixture --licence test
   ```

4. **Marks** — Open `P38.05/tools/audio/marks/index.html` locally. Load the final clip and
   one line per caption. Press Play, tap M at each start, check with Hear line and save
   the timing list separately for each path.
5. **Description** — Writer supplies the transcript and meaningful sound descriptions.
   Explicitly record when no background description is needed.
6. **Status** — The planned release command is `studioc sound status --release`.
   CLI wiring is pending. Hold release until all files, rights, measurements, timings
   and captions pass. Missing evidence stops the take.
7. **Listening pass** — A listener plays each episode on a low-cost phone speaker.
   Check words over the background, then replay muted. Record any lost meaning and
   return it to the writer or mixer. These human steps have no automated signoff.

For an offline rehearsal, run `python3 -B -m unittest discover -s tests -v` in the intake
folder and `node --test tests/marks.test.js` in the marks folder. Both use synthetic inputs.
