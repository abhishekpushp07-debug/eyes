# P39.09 · Every permission has a line

Partial JVM proposal. P39.08 and P25.10 remain prerequisites. Both BUILD
and DOC remain unverified.

Run from D with the existing compiler and test jars. Set RESULT_DIR to a
new absolute scratch directory to retain the test output.

```bash
LIB="$PWD/lib" bash proposals/book2/D/P39.09/verify.sh
```

The pure Kotlin function checks an XML file supplied by the caller and
the four-column Markdown table in docs/book2/permissions.md. It requires
one row and one request for each of the two phase 39 permissions. It
checks the Android namespace independently of its prefix. An SDK-specific
request counts too. Unknown request tags, nested declarations, missing
names, duplicates and foreground service types fail. Even a matching
extra row cannot authorize a third permission.

CheckPermissionsTest uses only the synthetic XML under fixtures. It adds
each exact-alarm permission to temporary copies and requires the error
to name it. It also checks additional requests, malformed rows, missing
entries on either side and the same omission on both sides.

This proposal includes no Android app manifest and registers no Gradle
task. The real Book 1 baseline, merged release artifact, variant wiring,
gate result, device checks, owner decisions and dependency acceptance
remain open. Integrate only after P25.25, Book 1 owner GO, an approved
immutable P26.01 book2-start and P35.25 GO. Keep the P35 and P42 reviews,
P42.25 and P50 owner GO. No ledger or acceptance change.
