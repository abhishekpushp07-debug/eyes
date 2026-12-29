# The call screen (P64.12, P64.13)

One dark room with a name on the wall. It is dark in the light theme too: a voice is close when the lights go down, and white words must
stand on a film as well as on nothing. The colours a title gives its phone are kept when that phone is dark; a light phone's are not used in here. Four
things have a fixed place and only their content changes. That is the "one screen, not four".

| Place | Ring | Calling | Her turn | My turn | A choice | Ended |
|---|---|---|---|---|---|---|
| **Name**, first and largest | Ravi | Ravi | Ravi | Ravi | Ravi | Ravi |
| **Line** under it | Voice call, three dots | Calling… | 0:12 | 0:12 | 0:12 | Call ended · 0:52 |
| **Picture and words**, under it | breathes with the ring | a ring goes out from it | her last two lines, picture awake | her line stays, slow breath | same | her last line stays |
| **Foot**, under the thumb | the rail, Message | furniture | furniture | his line, "tap to say" | the lines he could say | furniture, pale |

Who it is stands together at the top, what his thumb can do stands at the bottom, and the room between them stays empty. The name is `type.title` times
1.5, never above 48 dp, and small enough that its longest word stays whole. Behind a film the words keep a dark ground to the edge of the screen,
and the middle is left as it is: that is where the face is. Checked on an all white film.

## What others do, and what we do instead
- Android drags one icon up or down, and people complain that they answer or refuse by mistake [1]. An iPhone slides only when it was locked, because
  taps in a pocket answered calls [2]. Two buttons are clear and jump under a thumb that was typing.
- Phone games show two round buttons, green and red, a jumping picture and often a number that counts down (from memory, not measured).
- Ours: **the rail**. One round handle between two written words, Answer above and Decline below. The word brightens as the handle comes near, the
  other fades, and on the way down the receiver turns over. A tap on a word sends the handle there by itself. So the thumb learns it by touching it.
- For the first 400 ms the rail is deaf. A ring falls over an open chat, and a tap that was meant for the chat must not take a call.
  A thumb that was already moving then takes nothing either, however long it stays down.
- No green, no red at rest, no digits, nothing that jumps. The handle leans towards Answer with each ring, and that is the only hint.

## Second by second
**Ring.** 0.00 the name is there from the first frame. 0.40 the rail wakes. The sound of P64.16 keeps the beat and counts its rounds of 3 s; with each new
number the picture breathes once: 0.6 s out, 1.4 s back, then still. It grows by 5 %, a thin halo leaves it, the handle lifts 6 dp.
With a deadline three hollow dots fill one after another. Without one, or under Untimed, there are no dots: nothing is running out.
**Thumb.** The handle follows. At 60 % of the way it clicks once (`tick`): let go now and it is done. Before that it returns (`MotionTokens.returning`).
**Answer.** `confirm`, the handle rests on the word, the breath ends, the rail fades. Half a second of nothing, as a person takes breath. Then the first word.
**Decline.** `soft`, the room lets go at once. **Message.** The lines the writer wrote in our `BottomSheet`, as `OptionChip`; one tap sends one and ends the ring.
**Her turn.** A line comes whole, at `type.title`, fading in 150 ms. The line before it stays above in `onSurfaceLow`, and leaves with the next one.
No dots, no letters running in: this is a voice. A tap anywhere goes on.
**Earlier words.** As soon as a line has gone, a small arrow stands under the clock. A tap on it, or a thumb that pulls the picture down, lays all the
words of this call in the place of the picture, the last ones in sight. Pushed up at the last word they go again. They live as long as the call.
**More time.** Under Extended a line stays three times as long, and the clock runs three times as slowly with it. Under Untimed every line stays until
a tap, and a quiet "Go on" says so, for a finger as for a screen reader.
**My turn.** Her picture settles into a slow breath (4 s, 2 %). For the first 400 ms his line is deaf: a tap that hurried her must not speak for him. His line stands at the foot in `type.header` with "tap to say" above it. A tap says it
(`soft`): it moves up into the words, on the right, and is part of the conversation.
**A choice over the call.** The same foot with two or more lines, `OptionChip`, at most half the room, scrolling. With a deadline the three dots of the ring above.
**End.** The clock stops on the written length, "Call ended · 0:52", `soft`. 1.8 s later the room lets go (`motion.screenSleep`) and he is where he was.
**Lapse.** The same room without words: the clock runs from 0:00 to 6:40 in 4 s and slows down at the end, the picture is still. Then the end as above.
**Chip.** Back, or six rings without an answer, shrink the room into the status bar: `Icons.Phone` and the name on `colors.pill`. It rests, it does not
blink. A tap brings the room back as it was. Back never refuses a call and never ends one.

## What a control does when the story does not offer it
| Control | Offered | Not offered |
|---|---|---|
| Answer, Decline | sends once, then is deaf | the handle gives a third of the way, returns, the word shakes, `reject` |
| Message | opens the lines | the word shakes, `reject`, no empty sheet |
| End | live when a choice over the call has an option with the role `decline` | shakes, `reject` |
| Mute, Keypad, Speaker | never | shake, `reject` |

Nothing is grey before it is tried. A grey Decline would tell what the story has planned. A shake is 3 small swings in 240 ms, never a text on the
screen; a screen reader hears "Not now".

## Reused, by name
Tokens `colors.{surface0, surface3, onSurfaceHigh, onSurfaceMedium, onSurfaceLow, accent, danger, pill}` of the dark palette,
`type.{title, header, body, label}`, `Dimens`, `Shapes.pill`. Motion `sheetUp`, `screenSleep`, `returning`. Components `Avatar`, `Text`, `Icon`,
`Pressable`, `OptionChip`, `OverlayHost` with `BottomSheet`. Cues `tick`, `soft`, `confirm`, `reject` through `PhoneHost.cue`. `maskedNumber` for a stranger.
New: the rail, the halo, the three dots.

## Read in the draw phase only
The breath, the halo, the place and turn of the handle, how bright the words are, how full the dots are, the shake, the clock. Composition runs when a
state changes: awake, refused, sheet, settled, a new line. A ring of ten seconds recomposes nothing, and a running clock recomposes nothing.

## Semantics and reduced motion
- The room is a pane: "Ravi, voice call". In this order: name (heading) with its line, Answer, Decline, Message. Three buttons, nothing to slide.
- The handle, the halo and the chevrons are silent. The dots say once "It rings for a while". The clock never speaks by itself.
- Making the room small is a custom action of the name, for hands that have no back gesture.
- Her line is a polite live region, spoken once. His own is not spoken again. "Go on" is a custom action of her line. When it is his turn the button says the line and "tap to say".
- Reduced motion: no breath, halo, lean or shake. The dots fill whole, one at a time. The handle still follows the thumb, because that is his own motion.
- At font 1.5 on 360 dp the picture gives up its room first, then the name takes a second line. The rail never shrinks.

Sources: [1] androidauthority.com/google-phone-incoming-call-ui-changes-apk-teardown-3534690 [2] slashgear.com/1832274
