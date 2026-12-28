# ADR-0016 · Episode passes

Proposed for review. The owner chooses free episodes, coverage and the store price.
The first episode stays free. An episode pass is a one-time purchase that never runs out.
Use only the store billing library and the store's payment sheet, opened from the title page.

Never sell hints, shorter waits, outcomes, status cosmetics, consumables or anything else that
can affect a story. No currency, subscription or advertisement belongs in this model.

Verify each original receipt on the phone using the app's public key. Match the package and
product and require the purchased state. Keep verified proofs in private storage outside saves,
recheck them on read and honour ownership offline without expiry. A server could enforce ownership
more strongly, but nobody operates one for this purpose. Accept that a determined attacker with
control of their phone may bypass local checks. Revisit the decision before relying on stronger guarantees.
