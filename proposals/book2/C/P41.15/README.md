# P41.15 · Still mode

Isolated JVM draft. P41.03, P12.06 and P23.17 remain prerequisites.
Keep P25.25, owner GO, immutable P26.01 book2-start and P35.25 GO open.

From here use Bash, Kotlin 2.x, a JDK and the existing coroutines JVM jar.

```sh
kotlinc *.kt host/*.kt ../P41.02/Settings{V2,Migration}.kt ../P41.03/SystemComfort.kt \
  ../P33.11/StreamEffects.kt ../P41.14/FlashBudget.kt \
  -cp "$COROUTINES" -include-runtime -d /tmp/still.jar
java -cp "/tmp/still.jar:$COROUTINES" studio.ui.kit.motion.StillModeTestKt
java -cp "/tmp/still.jar:$COROUTINES" studio.ui.phone.motion.LiveMotionTestKt
```

Keep one LiveMotion and one P41.14 FlashStage per opening. Compile the
host adapter downstream of phone and platform. Mount the committed P41.02
store and current P41.03 phone on the serial opening owner. Use that same
owner for edits, deliveries and rendering. Detach the view when it leaves.
Keep the opening scope alive across pauses and detachments. Remount on a
store or phone replacement. Detach the final host and cancel that scope
when the opening ends.

The observer retires old movement on each delivered reduction even when no
view is attached. Starts and dispatches also read current values directly.
StateFlow may conflate an on/off pulse before delivery. This draft cannot
recover unobserved edges. Follow.Off overrides system motion as specified
by P41.03. No setting is written by the observer. Call reduced on changes
for the stage policy, including while paused.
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
