# P45.18 · Store price provenance

From the L pockets directory, set JARS to the existing Kotlin 2.5.0 and coroutines 1.11.0
jars and run `bash P45.18/check.sh` on JDK 21.

A completed `Store.offerPrice(id)` collection cannot withdraw a previously shown price.
For example, a return to the foreground without a details refresh provides no event
that could remove an old price. At baseline `30b300b`, even a failure passed to
`sheet.details` for an enabled P45.08 offer left that price visible. Retire the
opening at the lifecycle boundary regardless of whether any further reply arrives.

Create one `PriceRule(store, session::current)` per foreground host. Bind the store to
the same exact session. On a current title row press capture the P45.08 opening, a
P45.14 feedback section for this opening alone and `rule.open(id) { ... }`. Its synchronous
withdrawal callback must retire the feedback section and dismiss the sheet. Keep the
settings section independent. Run the following steps on the same writer.

1. Keep Buy disabled and the price hidden. Call the captured opening's `load()` once.
   On return read its `details` and pass a non-null row unchanged to `sheet.details`
   for the original offer. On failure leave Restore available. Never copy a price into
   saved state. Recheck that same opening's `details` at render and before acting on Buy.
2. On dismissal or access change call `opening.dismiss()`. Retry requires a fresh press.
   Before backgrounding, replacing the host or changing accounts, call `rule.retire()`
   and cancel the departing work. Redraw immediately. A late reply cannot update a
   new opening even for the same product and session.
3. Return with a fresh rule and no sheet. A retired host cannot reopen an offer.
   A session guard also withdraws an idle offer at the next details read. It cannot
   erase an already copied display or detect a host change the writer never reports.

The cold flow remains a single-lookup helper for fixed callers. Both paths reject
missing, multiple, wrong-product or blank replies. No amount is parsed or persisted.

The scanner checks this draft's Kotlin and synthetic lexicon entries for same-line currency signs
and JDK currency codes beside digits. It checks original lines and a second reading with one pass
over Unicode escapes (`\u` plus four hex digits or `\U` plus eight) and escaped tabs. Doubled
backslashes protect literal escapes. The scanner conservatively includes comments and raw strings.
It preserves source line numbers, distinguishes the JDK checksum import and constructor from
quoted text and starts with an empty story-line allow-list.

Keep language validation separate. This check does not evaluate expressions, joined lines or
other escape formats. Gradle registration, actual title, lexicon and source inputs, positive and
negative BUILD runs and the offer UI remain open. P45.04 is a draft. P42.06 and all gates and
holds stand. Unverified.
