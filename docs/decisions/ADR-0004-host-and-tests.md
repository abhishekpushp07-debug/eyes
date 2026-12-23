# ADR-0004 · Host and test dependencies

The player needs an Android owner for Compose. Verification needs JUnit 4 and
Flow assertions. These specific coordinates supplement the broad stack in ADR-0001.

Use Activity Compose for the host lifecycle and test host. Use JUnit 4, Kotlin
test, coroutines-test and Turbine on test classpaths via the test kit. Build
logic may use JUnit to verify its own rules. No test harness ships in the player.

Reverse by replacing the host or assertions, dropping their catalog entries
and verifying the launcher, snapshots and JVM tests.
