# P45.08 · Offer presentation

Pure JVM proposal. Use JDK 21 and set JARS to the directory containing the existing
Kotlin 2.5.0 compiler, coroutines 1.11.0 and companion jars. From the L pockets directory run

```bash
bash P45.08/check.sh
```

Create one instance per active title page and store session. Supply lexicon entries
and current release facts. Use effective paid coverage from P45.02 with free rows empty,
converted to the P45.03 product ID. In-build means released in this version, including
units available to download. Explicit plans carry a title-supplied date or null. A row
in both sets appears only under available. Do not infer dates or plans from episode numbers.

Pass only actual user presses on a current NeedsPass row with its resolved product.
Use the returned opening for a single-product details lookup. Only the first valid
response to that opening may enable Buy. Render the store string as received.
Bind Buy to the exact visible enabled offer and keep Restore separate.

Previously, passing a failure for the currently priced offer left Buy enabled.
For a loss of availability, pass the exact priced offer with that failure to
`details`. Missing, blank, ambiguous and wrong-product replies also withdraw
the price. Redraw from `visible` immediately and drop controls bound to the old
offer. Replies for the original loading row cannot withdraw a later price.
A second successful reply cannot replace the price or revive a disabled offer.
Dismiss and require a new press to retry.

Dismiss before navigation, backgrounding, host replacement, an access change or
a session change. A failed callback is no substitute for synchronous dismissal
when leaving. A completed lookup may never produce another callback.

The test uses synthetic store text and rejects non-title entry at the model boundary.
P45.07, P43.11, route reachability from every actual phone screen, lexicon bindings,
release data mapping, button dispatch, Android rendering and both OfferSheetShots
cases remain open. No billing or store connection. This draft is unverified.
