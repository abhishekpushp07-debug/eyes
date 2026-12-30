# P45.20 · Purchases with a screen reader

Run from the L pockets directory on JDK 21 with JARS pointing to the existing Kotlin 2.5.0,
coroutines 1.11.0, JUnit 4.13.2 and Hamcrest 1.3 jars.

```bash
bash P45.20/check.sh
```

The JVM tests exercise P45.08, .09, .12 and .14 with synthetic store strings and proofs.
Traversal, focus and speech are test contracts. Compare them with the hub's actual
semantics and announcement events at integration.

When details arrive, the price takes the old Buy position and Buy takes the old Restore
position. Preserve the focused action by role within that opening. Bind it to the exact
visible offer as in P45.19. Discard stale focus requests and start a reopened sheet at
the available content. Focus alone never authorizes a purchase.

Keep one observer per product and title visit on the row writer across redraws. Bind
it to the original BuyProgress and the P45.12 session's current check. To reproduce
the stale announcement, reopen with a pending marker, replace the session before its
first redraw and run the old observer. Only the new session may announce confirmation.
An empty or failed restore stays silent. Verified delivery announces once.

Explicit cancellation is silent under P45.09. The fake drops its pending entry before
the live Cancelled callback. On reopening, only the matching restored marker and product
can clear the row. A failed callback while pending retires its attempt and leaves the
line in place. Compare the pending row by identity so a new pending payment speaks
once even if no redraw followed cancellation. The port has no distinct decline event.
Real cancellation after restart, durable markers, process death and localized speech
on device remain open.

PurchaseShots.cases enumerates six views across both themes, source and long pseudo-language,
PhoneTall at default scale and PhoneSmall at 1.3. The JVM plan checks the matrix and source
states only. Supply the real pass row, lexicon, Android renderer and approved golden images
before comparing all 48 cases. No screenshots, TalkBack run or gate evidence. Unverified.

Withdraw a displayed quote using an unavailable response, empty result, blank price,
wrong product or duplicate row. Both the price node and the amount in the Buy label
must disappear. A delayed quote cannot reopen Buy, and a press from the old sheet
cannot spend the new offer even when the store returns the same text.
