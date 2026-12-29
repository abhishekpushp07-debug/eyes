# Long papers and index

Keep P31.02 and P31.05 beside this folder. Run `bash check.sh LIB CORE` with the compiler directory and
serialization core jar listed in P31.02. The JVM fixture measures the actual three shown sheets and checks
the full count independently of the number of selectable lines.

Bind StubPages to the same immutable document as the page layout. Supply the lexicon's count label
and page-counter formatters. Page numbers start at one. Render shown sheets in order and append the
single passive stack if present. Only shown pages can receive a counter. A zero stub has no stack.
There are no synthetic pages to search, select, narrate or open.

Use the document's optional index entries in supplied order. Draw serial and description as typed text.
Only install a click action if onClick is present. Missing or out-of-range destinations stay silent.
The navigation callback accepts a one-based shown page number. Call close on dismissal or replacement
to retire callbacks captured by the old index.

This isolated proposal assumes validated index records supplied by the host. Index data binding, production
lexicon and viewer wiring, source verification against the approved Book 2 baseline and StubPagesShots
for the stack and mixed index remain open. No device, TalkBack or Android result.
