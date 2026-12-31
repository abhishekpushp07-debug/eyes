# Reading actions and gathering board focus

Run `bash check.sh /path/to/compiler-libs` using JDK 21, Kotlin 2.5.0, JUnit 4.13.2 and Hamcrest Core 1.3.
The runner targets JVM 17 with warnings treated as errors. It compiles the adjacent P26.08 and P26.10
main sources for the JVM fixtures only. The main code has no dependency on either draft.

ReadingA11yTest exercises four synthetic questions through semantic callbacks. The word and app hosts
supply sample state. The board and photo panel use the adjacent drafts. Only the host installs evidence
and settles the exact removal receipt. No player selection or submission bypasses its action.

Keep one ReadingSemantics slot across replacement of a picker or info page. Bind localized labels, the
displayed words in order, and the exact selection from the source, preserving punctuation and breaks.
For info, pass only visible label and value pairs. A plain notice uses a null value. Omit confirmation for
a read-only page. The current callback must check the opening and exact snapshot, including touch edits
and evidence changes. Rebind on each change or refusal. Dismiss the page belonging to the departing node.
A page can dispatch only one action, even if a callback synchronously invokes another action.

Read rows, selection and answer from the current page at announcement time. Do not cache a row
or spoken string across a change. Each read and press checks the same opening. A withdrawn,
dismissed, replaced or already pressed page returns no rows, selection or answer. Rebind after
withdrawal even if the same words become visible again. Reading a live page does not consume it.

Keep one GatherFocusHost per semantic slot on the UI thread. Attach the actual action, the reading's
live destination getter and its focus recorder. Capture those references from the same reading.
A replacement takes ownership immediately. Retain each attachment for its own disposal, even if
the old node is removed after its replacement attaches.

Call issue before requesting focus. If it returns a callback, route that request's result only to
that callback. A miss leaves the destination available for an explicit retry. Report a user move
through userFocus(true) on the newly focused node. Report userFocus(false) only for a genuine
departure from the board. Moving focus never performs Remove or Send.

The actual mini title, production target mapping, Android semantics, TalkBack and PhoneSmall goldens
remain unverified. These are isolated JVM checks.

## Word picker with the P26.07 confirmation host

Run `bash check.sh LIB BASE CORE` for the extended JVM suite. Use the same compiler libraries as above,
BASE at 5318a2bce38e7d2a08aaed51390d89613e977155 and kotlinx-serialization-core-jvm 1.10.0 as CORE.
It compiles P26.07 state and confirmation with P26.05 Phrase in one isolated test module. The actual
module boundary and Android callbacks still need integration.

Keep one WordReading slot per picker on the UI thread. Bind the live WordConfirmation.Selection
after opening and after every edit. Both the answer bar and the semantic button use Page.answer.
Read Page.selection when displaying or announcing, including after a delayed speech request.
Hide stale pages on null or empty rows. Start and End update the same anchor as touch gestures.
A page owns only its attachment. Dismiss the departing page even when its replacement is already
bound. On withdrawal or selection loss also dismiss the picker at its owner.

Only the P26.07 writer dispatches the phrase. A successful action means handoff. Keep that writer
through teardown and settle its exact child with the terminal result followed by matching acknowledgement.
No acknowledgement means no reopening. Rejection requires a fresh opening, selection and press.
These checks use synthetic sources. Real authority, durable settlement, TalkBack and shots remain open.

## Word order across repeated semantic reads

From P26.23 run `bash word-order.sh LIB BASE` with the same compiler libraries and technical reference
as above. Keep P26.05 and P26.07 alongside this folder. The runner checks the extracted model declarations
and runs only WordOrderTest. It needs no serialization runtime.

For `𐐀𐐀 क का`, the third word must send the raw UTF-16 slice [7, 9). The two final words compare equal
as folded phrases. Check the raw preview and dispatched text after rebinding. A caller must use its own
copy to reorder rows or commands. These synthetic checks do not measure glyph hits, speech or screenshots.
