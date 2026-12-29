# P41.15 · Still mode

From here use Kotlin 2.x, a JDK and the existing coroutines JVM jar.

```sh
kotlinc *.kt ../P41.02/Settings{V2,Migration}.kt ../P41.03/SystemComfort.kt \
  ../P33.11/StreamEffects.kt ../P41.14/FlashBudget.kt \
  -cp "$COROUTINES" -include-runtime -d /tmp/still.jar
java -cp "/tmp/still.jar:$COROUTINES" studio.ui.kit.motion.StillModeTestKt
```

Keep one StillMode.Stream and one P41.14 FlashStage per opening. On the serial
owner replace the host with a reader of the current P41.03 effective value and
committed P41.02 ReduceMotion preference. Call reduced on every settings or
phone change, including while paused. Use the result for the stage policy.
Draw the opening frame, then sample the stage at the current active time on changes. Ignore nulls from
retired hosts. Carry animation handles and elapsed times through replacements.
Read sample at dispatch and each frame. A cut cancels queued or active motion,
including tilt sampling. Never restart a fade on rebind. A later relaxation
affects new requests only. Keep the 2D fallback and static grade.

At 5318a2bce38e7d2a08aaed51390d89613e977155 the ten MotionTokens properties
use a 100 ms reduced fade except press. Prepared entry also cuts. Fade opacity
only, including on banners. Use the lexicon for the typing word.

The synthetic JVM test joins the settings and stream drafts without adding
production dependencies. Run alongside phone sources to avoid a reverse kit
dependency. A restored restricted opening enters white-out continuously. Enabling
a restriction above the cap can still step down abruptly. Android
cancellation, sensors, start-site coverage, frame recording and mini remain open.
