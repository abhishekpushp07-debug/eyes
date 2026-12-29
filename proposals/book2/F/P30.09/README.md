# P30.09 · Spoken lines

Run `bash proposals/book2/F/P30.09/check.sh` at the reference root with JDK 21 and LIB and
SERIAL configured as in P30.06. The isolated check joins the P26.12 router, P30.08
classifier, P30.06 tap policy and the speech layout. It uses the same small cast and event
fixtures as the P30.08 check. Runtime phone code imports only the kernel ContactId.

Pass a single already-revealed heard beat and the current language's cast lookup, or the
player's selected speech and the lexicon label. Rebuild on language changes. A missing name
omits the label to avoid displaying a private id. Keep the authored words and tail verbatim.
Use a small label, upright body and italic serif narration in the active theme. One line is
one beat, including its tail. In a thread use one narration card with these inline styles.
Keep the neighbouring incoming messages on their existing path. Speech has no bubble, time,
ticks or arrival effects.

This is a layout decision tested on synthetic data. Body serialization, runtime locale and
lexicon wiring, Compose scene and narration card integration, and SpokenLineShots for both
themes remain open. The JVM checks do not establish SHOT or Gradle results.
