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
For delayed reveals tied to a view, capture stagedArrival() after reading that page. Rebind it
on every redraw. Deliver the revealed message through that callback once, instead of also calling
arrival. A false result means the old page cannot speak. Never forward it to the newest page.
For speech tied to a displayed view, use Page.speak with localized text. It checks the current
preview and page again and leaves the answer, confirmation and available action intact.
Use Page.observe for passive player updates on the UI thread. Retire that callback after each
activation or redraw. Use Page.continued to compare readings only across redraws with the same
owner and live preview. Interruption, replacement or departure starts a new baseline.
When an external edit changes a choice inside one instrument, pass its exact identity to Page
as the second argument. The instrument continues, but sameChoice becomes false and the old
confirmation expires. Use a new identity even when the choice looks identical.
The page checks its instrument before and after the live preview lookup. Supply a repeatable
revision check. A lookup that changes the displayed instrument retires the old action, staged
arrival and passive player callback even when the preview itself remains the same.
The final bar also checks the preview. A replacement during that lookup cannot arm or submit
the old answer, even when the same picture is redrawn. Read again before the next activation.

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
  If merged entries share a source, formatted time and text, the reader numbers every row.
  Send and Confirm repeat the selected positions in time order. Supply a localized lineNumber
  formatter in Lexicon. Blank or repeated labels use decimal positions for the entire list.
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

## Mounted Android semantics

Run `bash android/check.sh LIB HOST BASE [G2]` with the same LIB and cumulative G proposal tree
in BASE. G2 defaults to BASE. For sibling drafts use `bash android/check.sh LIB HOST`. Use an
absolute, existing OUT directory for temporary builds if needed. The host is the existing offline
P32.01 classpath. It contains Compose Android and Activity 1.13.1, Kotlin, AndroidX resource IDs,
JUnit, Robolectric 4.18.1 and their dependencies under lib. It also contains the Kotlin Compose
plugin 2.5.0 under kotlinc and the Android 17 plain and instrumented i7 SDKs (16653203) under
plain and sdk. No resolution or installation is required.

For a screen reader, mount ForensicsScreen with the question's retained reader and the existing
Lanes.read, Lists.read or picture callback. Keep the generation stable for redraws. After external
selection changes, preview replacement or interruption, advance the generation when ready to
display the new reading. On interruption, immediately call cancel or remove the screen. On final
departure call depart. A redraw after an action, even a refused submission, is automatic. Dispose
only retires that mount. A replacement installed while clearing an old screen or looking up
its preview owns the reading. An older refresh cannot publish over it or take its actions.
Never use the screen's lifetime to release a writer or acknowledge a child.
Always give the writer its own completion path through the terminal receipt.

The mounted suite reads the merged Compose semantics tree in a Robolectric ComposeView. Each
mount uses a lifecycle-aware recomposer with a main-looper dispatcher and a test-driven frame clock.
It drives time endpoints, column radios, ties, locked rows, picture choices and confirmation.
It checks dismissal, interruption, refusal and stale actions against synthetic evidence. Preserve
P32.04, P32.06, P32.11 and P26.23 and the original mini check. Real mini questions, production
continuation, region and arrival wiring, focus and timeout scheduling, TalkBack and device proof
remain open. Keep the gate and owner approvals before any integration.
