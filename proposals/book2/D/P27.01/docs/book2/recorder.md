# Recorder

A recording is a thread of kind `recording`. The title opens it with recorder-on
and closes it with recorder-off. Only one can be open. Each spoken line carries
a speaker, the scripted words and an offset from the start. The writer's closing
length sets the displayed duration. What people say after the stop belongs to
the scene and stays out of the transcript.

## Three states

| State | What the player sees and does | Without audio |
| --- | --- | --- |
| Idle list | Open a recording by place, story date and length. Newest comes first. When empty, show the title's quiet empty message. | The same list opens the written transcript. |
| Live | A running time and a decorative meter sit above speaker-labelled captions. The player's lines align to the end. Switching apps keeps time running. Tap the recording bar to return. | Speech pacing drives each caption. The meter follows the speaker and elapsed time. Reduced motion shows whole lines and a steady bar. |
| Playback | Play, scrub or tap a spoken line to seek. The cursor highlights the last line reached. Long press a line to save it or answer an open question. | Show “no audio kept”. The cursor advances in real time over the written offsets. Seeking, search and citation still work. |

Speech uses captions throughout. There are no chat bubbles or typing indicators.
Only revealed lines enter search. A notice from another thread leaves a neutral
marker with no preview. The player cannot select it.

## When the player presses Stop

The story owns both ends. There is no Start control. An early Stop sends nothing.
At a written stop that asks for the player's hand, the director enables Stop.
A press performs that event once. If the player waits, a nudge can draw attention
to the control and the fallback lets the same event happen automatically.
Pausing the app pauses both timers. With no hand requested the story closes
the recording itself.

## Three prohibitions

1. Never record anything the script did not write. Leave the microphone off.
2. Never play sound without matching text. Each voiced path needs one rising mark
   per spoken line inside the clip. Never substitute another branch's voice.
3. Never suggest that a line matters. Treat all spoken lines alike. The highlight
   follows time alone.

## Synthetic checks

From the D proposal root, run the list, live and playback checks with the pinned inputs.

```bash
export LIB="$PWD/lib" BASE="$PWD/tech"
for pocket in P27.11 P27.12 P27.19; do
    bash "proposals/book2/D/$pocket/verify.sh" || exit 1
done
```
