# Gathering board focus

Run `bash check.sh /path/to/compiler-libs` using JDK 21, Kotlin 2.5.0, JUnit 4.13.2 and Hamcrest Core 1.3.
The runner targets JVM 17. All tests use synthetic actions.

Keep one GatherFocusHost per semantic slot on the UI thread. Attach the actual action, the reading's
live destination getter and its focus recorder. Capture those references from the same reading.
A replacement takes ownership immediately. Retain each attachment for its own disposal, even if
the old node is removed after its replacement attaches.

Call issue before requesting focus. If it returns a callback, route that request's result only to
that callback. A miss leaves the destination available for an explicit retry. Report a user move
through userFocus(true) on the newly focused node. Report userFocus(false) only for a genuine
departure from the board. Moving focus never performs Remove or Send.

This standalone host covers focus routing during overlapping attachments. Integration with the
reading surface, four questions via semantics, screenshot comparisons, Android focus and TalkBack
remain open.
