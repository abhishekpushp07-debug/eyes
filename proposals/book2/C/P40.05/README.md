# P40.05 · Coach marks

Run here with Kotlin 2.x and JDK 17 or later with fonts.

```sh
kotlinc *.kt -include-runtime -d /tmp/coach.jar
for test in CoachPolicyTestKt CoachMarkShotsTestKt; do
  java -Djava.awt.headless=true -cp /tmp/coach.jar studio.surfaces.$test
done
```

Retain one policy per open prompt. Supply foreground idle time excluding settings.
With a reader, apply `context.afterRead(nowMs, spokenAtMs)` on each frame,
using the same foreground clock. Null means speech is still pending. Both
the question and the completed read must have six idle seconds.
Any touch, including the requested gesture, sets touched. The host arbitrates one active mark
across prompts. Use the primary skill's unseen demonstration flag for firstTime and its presence
in the tips set for returning. This lets a known skill without a prior demonstration wait for
stuck level two. The claim callback reserves that demonstration once. Use recordShown to start
one gesture replay. Neither callback needs a dependency from surfaces to the phone.
Retire the policy with `close()` when the question closes. Calls run on one
serialized owner. A frame triggered by either callback cannot reserve a
second mark. A dismissal during either callback wins over its return value.

Measure the lexicon line and its padding in pixels. Use coachMark before claiming, and defer
if the line cannot fit beside the control. Draw the returned box in the overlay layer without
changing the control's bounds. Keep storage work off the render thread.

Three synthetic in-memory Java2D renders cover proof, search and marking words. Android SHOT,
lexicon binding, gesture playback, prompt arbitration, storage scheduling and frame cost remain open.
