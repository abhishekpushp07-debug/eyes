# Screen-reader actions for clocks, linked lists and pictures

Run `bash check.sh LIB` with JDK 21, Kotlin 2.5.0 compiler libraries, JUnit 4.13.2 and Hamcrest Core
1.3. The script targets JVM 17, treats warnings as errors and checks the source hashes after testing.
It expects P26.08, P26.23, P32.03, P32.04, P32.06 and P32.11 beside this folder. Use
`bash check.sh LIB BASE G2` if the first four pockets are in BASE and the last two are in G2.

Create one ForensicsA11y when a question opens with a screen reader. Keep it through redraws.
Supply localized labels, time and tie formatting, and the ordinary speech callback. The shared
answer bar supplies the warning once per opening and defaults to two activations in commit mode.
Each displayed page accepts one action. Re-read after every action, including a refused submission.
Call depart before leaving the question. Feed arrival only when a message is actually revealed.

- Keep one Lanes instance for a fixed model and answer permissions. Merged rows use start time,
  then source order and original row order. A fresh start replaces the pending point. Only dots
  offer endpoints. The clock resolves the interval and submits the displayed choice.
- Keep one Lists instance around the question's ListLinker. Expose each Group as a radio group.
  Activating its selected row again clears that selection. Tie selected creates one tie. Read each
  summary with its active state. Earlier editable ties can be reselected. For a continued question
  pass the already resolved prior tie as zero-based column to row positions and a fresh linker
  for new selections. The host must validate those positions against the same columns.
- Pass the descriptions and choices from CompareDescriptions, including the elsewhere entry.
  Forward each existing action to place the ring. Pass a null submit callback until there is
  a selection. Supply a live revision getter that returns the same object until the picture or
  selection changes and a fresh object on every change. The host submits the captured ring.

The JVM questions use synthetic evidence. Real mini questions, continuation binding, Android
semantics, region and arrival wiring, TalkBack navigation and device checks remain open.
