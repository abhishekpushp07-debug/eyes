# Paper reading host

Keep the original P31.23 files including the bridge. With the sibling P31.02, P31.05, P31.07,
P31.09 and P31.10 drafts run `bash host.sh LIB CORE` with JDK 21, the compiler directory and
serialization core jar from P31.02.

On the UI thread supply the LineActions instance that belongs to each ScanPage. For per-page
DocWords instances, pass `editors.associateBy { it.page }::getValue` as the resolver. A viewer
with one shared dispatcher can still pass that instance directly. Binding looks up each page
once and retains its dispatcher with the original line. Dispatch must recheck the live question,
eligibility and target. Bind all shown ReaderView pages in order with
their own immutable measured layout and approved picture descriptions keyed by one-based page.
Only measured COLUMN slots establish column headings. A subsequent CELL row retains them across
a page break. The template controls whether a new page begins with another header. Never infer
a heading from words. Use the supplied localized blank and closed-page descriptions.

Keep one host for the paper and details. The current callback verifies the exact visible snapshot
and attempt. Rebind on replacement or a question change, and close on departure. The dispatcher
owns saving, the picker and submission. Screen-reader descriptions do not select a line.
If a resolver, label or initial offer closes or replaces the reading, discard the empty result.
The replacement owns the visible nodes.

For the joint picker check, run `bash host.sh LIB CORE BASE` with the technical reference at
`5318a2bce38e7d2a08aaed51390d89613e977155` and adjacent P26.05, P26.07, P26.23 and P31.15 drafts.
Two identical form fields on separate scans exercise the second page's DocWords picker with
ReadingSemantics and WordConfirmation in one JVM test module. Rebind after each semantic edit
and confirm the exact preview. A move to the other page withdraws the earlier answer.

The JVM examples are synthetic. P21.23, actual mini questions and mail-card routing, production
dispatch, module boundaries, Android semantics, TalkBack and device focus remain unverified.
