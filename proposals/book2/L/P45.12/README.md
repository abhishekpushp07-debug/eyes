# P45.12 · A new phone

Run from the L pockets directory with JDK 21. Set D to D P39.02, J to J33
proposals/book2/J and JARS to the existing Kotlin 2.5.0, coroutines 1.11.0,
JUnit 4.13.2 and Hamcrest jars. Use absolute paths.

```bash
bash P45.12/check.sh
```

Start once per store session on the service writer, independently of opening
a save or playing an installed episode. Pass the same current-session check
to P45.10 and RestorePurchases.start with coordinator::refresh. Bind it to
the exact session instance. Retire that session, storage and UI on account
change, even when switching back to the same account. A retired session
cannot deliver its first callback. Late manual replies return Rejected.
The fixed-session overload assumes the host cancels all work on retirement.

Offer and settings call restore on the same instance. Report purchased()
only for a successful snapshot. Preserve the failure reason on error.
A failed store lookup leaves cached ownership intact. A verified empty
result can clear known purchases only with explicit removal reasons from
the same complete query. Without a plan, missing purchases are rejected.
A hidden older purchase cannot be silently erased by the new catalogue.
An acknowledgement failure can still leave a committed grant for retry.

Five synthetic service tests include a fake account and a separate file of
progress bytes at Episode 4. Three app tests exercise P45.10 with a P45.11
plan, an older catalogue and a replaced account during a suspended query.
They use a fixture reason, verifier and store. Real billing, verification,
catalogue migration, P44.11 cloud installation and save integrity, durable
recovery, lifecycle, UI wiring and all gates remain open. Unverified.
