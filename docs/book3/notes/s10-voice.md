# G35, a recorded voice for the lines of a call (design, 30 December; built after the green join)

What the player feels: she speaks, the words stand there as before, and she is never cut off in the last syllable. He may leave the call for another app and still hear her.

- **No binding for 780 lines.** Every spoken line has a file name that can be computed: `<episode>-<speaker>-<sum of the words>.ogg` in `assets/audio/voice/`, `-2` for the same words in a later call of the
  evening. If the file is there, the line has a voice. `studioc voice-brief` lists all of them with the words, the order of the call and the writer's note. If the writer changes a line, its name changes: the old take
  is reported as unused, the line falls back to the silent time, and the brief asks for the new one. Caption and voice can never say two things.
- **Pack.** `direction["call.<pc>"].takes = [{at, option?, line?, clip, ms}]`: beside the call like the film, so structure hash and worlds do not see it. Answers of hers inside an option (`=> Orla: ".."`) count too.
- **Engine.** `CallBook.speechMs` takes the length of the take plus a breath (150 ms) and otherwise the text time as today. A robot and a tap still hurry; a faster pace does not cut a voice. In a filmed piece the clip's length rules.
- **Phone.** One small player in `apps/calls/sound`, through the lease that `CallVoice` already holds from ring to end. Line appears: the take begins; next line, tap, pause: it stops; back from a pause or a save: the
  sentence begins again, as the engine already does. With the film on the screen the film speaks; with the camera off, the take.
- **Half a call recorded** is a warning by line in a draft and an error in a release; a call without any take is silent and whole, as today.
- His own lines have no voice: he says them himself.
