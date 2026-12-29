# Check of P64.02 and P64.03

Checked by W2 as an attacker on the merge of 29 December. Tests: `engine/src/test/kotlin/studio/engine/StretchAttackTest.kt` (11) and `CallInRealTimeTest.kt` (4).

- Fell and mended: who asked for more time while somebody typed, and then put the phone away, got the message early (11.0 s instead of 15.2 s).
- Fell and mended: a row that waited in another chat under Untimed went on waiting after the clocks were switched on again, also behind a pause.
- Fell and mended: when a question ran out together with its stretch, the row of the last minute waited for his eyes. After an answer it came by itself.
- Fell and mended: a hold, a silence, a scene and his own typing followed the pace inside a stretch (9.0 s instead of 13.3 s at the fast pace).
- Held: a question in the last second of a stretch, under Standard and Extended; a tap in the millisecond of the expiry; a hint in the last second.
- Held: `INSTANT` inside a stretch and back again; a restart from the title page in the millisecond of the expiry; every policy in turn on a lock screen.
- Held, with P64.09: a call that is live when the stretch ends, and a stretch that ends behind a ringing phone.
- Not checked: the saved clock (P64.04 is not built), `letPass`, and anything that needs a phone.
- Ran: the whole engine suite after the four repairs, 715 tests, 0 failed.
