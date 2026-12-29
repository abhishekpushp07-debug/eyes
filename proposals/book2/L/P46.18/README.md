# P46.18 · Restriction-only configuration

From the L proposals directory set JARS to the absolute directory of existing Kotlin 2.5.0,
coroutines 1.11.0, JUnit 4.13.2 and Hamcrest 1.3 jars. Use JDK 21, Python 3.11+ and Node.js.

```bash
bash P46.18/check.sh
```

The test pipes two P46.17 synthetic envelopes and their disposable public key into JUnit.
They cover 0.25 and 0.00005, including scientific notation. JCA signs synthetic negative
controls in memory with a separate disposable pair. No owner key, stored fixture key,
network or external service is used. The verifier checks SHA256withRSA over the exact
decoded payload before reading any settings. Its closed parser follows P46.17 compact
JSON and the single listed model. Update both sides together if those registries change.

The host supplies a build-pinned public key, version floor, usage sampling ceiling and
an empty unreleased registry by default. Tests use fake ticks for one synthetic episode.
Effective features are a subset of the locally enabled set. A missing local release stays
missing. The draft rejects a signed replacement that drops a disable rule, lowers the
version floor or shortens an earlier delay. Sampling may vary within the build ceiling.
It confers no consent. Keep all existing purpose checks, opt-out and purge rules.

All readers share one cache and one serialized refresh. Each attempt reserves a rolling
24-hour window, including failures. A backward clock blocks a fetch. Reopening from
the saved envelope and attempt time rechecks the bytes. Invalid replies leave the
last verified state and envelope unchanged. The path /config.json is a fixture only.

To reproduce a build rollover, save the P46.17 document with minimum version 2, then
reopen the same cache at a build floor of 3 before the next attempt. The old code
discarded both disables and raised sampling from 0.25 to 0.5. On restore, verify the
original bytes with the same key and closed schema. Apply the higher version floor,
the lower sampling ceiling and any later local release for a still-listed episode.
Keep the model targets, the original bytes and the time of the last attempt. A fresh
reply must satisfy the current build limits directly. A changed key or an unknown
registry entry still invalidates the document. No earlier schema is inferred.

Unverified. P46.07 transport, J's outbound gate, approved build limits and registries,
public key pinning, production clock and durable cache, process restart, Android support,
P46.19 consumers, real consent integration and all integration gates remain open.
