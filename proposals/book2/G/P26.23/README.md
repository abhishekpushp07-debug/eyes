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
