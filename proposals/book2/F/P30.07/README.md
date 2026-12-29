# P30.07 · Going to the phone and returning

Use the JDK 21, LIB and SERIAL setup from P30.06 and run
`bash proposals/book2/F/P30.07/check.sh` at the reference root.
Only the isolated check uses the engine's internal P30.04 types.

Retain one SceneTransitions and one P30.06 layer keyed by playback and scene header sequence.
Call stage on entry and on a joined span's phone-mode change. Animate only a returned heading.
The time accompanies the in-hand heading. The away mode has no clock or handle. A handle press
revokes the old scene tap before switching the visible layer. Bind a fresh tap only after
the visible place has an eligible frame. Pass the same retained director wait and question
through phone visits. Leave once on exit, then discard the visit. The queue owns the single
return cue. No transition produces a notice, history entry, sound or haptic.

Use a black base, place beneath phone and the active handle above both. Drive a normalized
progress value toward 1 for showPlace and 0 otherwise. Use the kit screenSleep token for away
and appOpen or appClose for in-hand. Read progress in each graphicsLayer block, applying scale,
alpha and a fraction of width and height toward the bottom trailing corner. Reduced motion cuts
to the destination. The shell must keep hidden layers out of input and semantics.

These JVM checks observe property writes in both directions, mode changes, stale input and
a P30.04 focus round trip. Compose recomposition counters, token timing, actual touch targets,
accessibility, Android integration, Gradle and device performance remain unverified.
