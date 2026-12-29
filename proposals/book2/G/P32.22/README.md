# Screen-reader actions for clocks, linked lists and pictures

Run `bash check.sh LIB` with JDK 21, Kotlin 2.5.0 compiler libraries, JUnit 4.13.2 and Hamcrest Core
1.3. The script builds a strict explicit API surfaces jar and a separate friend test jar for JVM 17.
It treats warnings as errors and checks the source hashes after testing.
It expects P26.08, P26.23, P32.03, P32.04, P32.06, P32.08 and P32.11 beside this folder. Use
`bash check.sh LIB BASE` with the first six in BASE, or a third directory for the updated P32.11.

Create one ForensicsA11y when a question opens with a screen reader. Keep it through redraws.
Supply localized labels, time and tie formatting, and the ordinary speech callback. The shared
answer bar supplies the warning once per opening and defaults to two activations in commit mode.
Each displayed page accepts one action. Re-read after every action, including a refused submission.
Call depart before leaving the question. Feed arrival only when a message is actually revealed.
For speech tied to a displayed view, use Page.speak with localized text. It checks the current
preview and page again and leaves the answer, confirmation and available action intact.
Use Page.observe for passive player updates on the UI thread. Retire that callback after each
activation or redraw. Use Page.continued to compare readings only across redraws with the same
owner and live preview. Interruption, replacement or departure starts a new baseline.

An unfinished interval and checked rows waiting for Tie selected survive ordinary redraws only.
Switching instruments, cancelling or replacing the live preview clears these drafts. A new From here
immediately replaces the old row or interval, so interruption cannot bring that old answer back.
Completed choices stay on their instrument, with a fresh first press required after interruption.

- On hosts with interruptions pass a pure currentPreview getter. Return the same object until
  the preview changes, null while inactive and a fresh identity on every replacement or return.
  Call cancel on interruption, timeout or focus loss. Refresh after cancellation. A fuse has its
  own confirmation and deadline. Never forward a pending action from one control to the other.
- Keep one Lanes instance for a fixed model and answer permissions. Merged rows use start time,
  then source order and original row order. A fresh start replaces the pending point. Only dots
  offer endpoints. The clock resolves the interval and submits the displayed choice.
- Keep one Lists instance around the question's ListLinker. Expose each Group as a radio group.
  Activating its selected row again clears that selection. Tie selected creates one tie. Read each
  summary with its active state. Earlier editable ties can be reselected. For a continued question
  pass the LinkerCarry opened on the resolved prior keys. Its locked rows cannot be resubmitted.
  Older callers supplying positions separately must use the matching linker and prior receipt.
  The reader validates the zero-based positions against those columns.
- Pass the descriptions and choices from CompareDescriptions, including the elsewhere entry.
  Forward each existing action to place the ring. Pass a null submit callback until there is
  a selection. Supply a live revision getter that returns the same object until the picture or
  selection changes and a fresh object on every change. The host submits the captured ring.

The JVM questions use synthetic evidence. Real mini questions, continuation binding, Android
semantics, region and arrival wiring, system timeout scheduling, TalkBack and device checks remain open.
