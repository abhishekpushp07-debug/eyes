# Paper reading host

Keep the original P31.23 files including the bridge. With the sibling P31.02, P31.05, P31.07,
P31.09, P31.10 and P31.13 drafts run `bash host.sh LIB CORE` with JDK 21, the compiler directory and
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

Keep one host for the active mail card, paper and details. The current callback verifies the exact visible snapshot
and attempt. Rebind on replacement or a question change, and close on departure. The dispatcher
owns saving, the picker and submission. Screen-reader descriptions do not select a line.
If a resolver, label or initial offer closes or replaces the reading, discard the empty result.
The replacement owns the visible nodes. A false current check retires every action in that binding.
Showing the same content again requires fresh nodes.

For a forwarded card, pass the original localized label, sender, date and preview to `mail`.
Bind open, save and answer to that exact card and live attempt. Omit answer when unavailable.
The dispatcher must recheck eligibility at the write. On successful open, publish the document
in the same host. Its new nodes survive the retirement of the card. The test-only chat adapter
uses P31.13 MailCard.open and MailCard.perform with synthetic dispatch and typography.

For the joint picker check, run `bash host.sh LIB CORE BASE` with the technical reference at
`5318a2bce38e7d2a08aaed51390d89613e977155` and adjacent P26.05, P26.07, P26.23 and P31.15 drafts.
Two identical form fields on separate scans exercise the second page's DocWords picker with
ReadingSemantics and WordConfirmation. Rebind after each semantic edit
and confirm the exact preview. A move to the other page withdraws the earlier answer.

The script compiles the model, chat, optional phone picker and files separately in strict explicit API mode. Files main
has no chat or surfaces dependency. The test harness has internal access only to files, uses
the chat fixture's public callbacks and compiles ReadingSemantics as test input when requested.
The optional phone build requires the G51 public WordConfirmation and Selection.live API.

The JVM examples are synthetic. P21.23, actual mini questions, production mail routing,
dispatch, Android module integration, TalkBack and device focus remain unverified.
