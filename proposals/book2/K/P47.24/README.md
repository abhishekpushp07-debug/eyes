# P47.24 · Vitals before the store report

Isolated JVM proposal for `:app`. Use debug and testDebug instead of the work order's shared
source sets to keep the rehearsal out of release compilation. P13.13 and P47.14 still apply.

A local owner supplies one stable roster of completed sessions since install. Include known
sessions without exits. Send only P46.13 kinds, grouped by authoritative session association.
User closures and updates produce no record. Day, order and frames cannot establish membership.
An unknown association must withhold the read. No trace, identifier, precise time or raw
description belongs here. A P47.14 watchdog sample alone cannot establish NotResponding.

Count all retained exits, but each session can affect each share at most once. Crash and
NativeCrash affect crash-free share. NotResponding affects stall-free share. Round to one
decimal place for display. Zero sessions means both shares are unavailable.

After draining the complete roster, the source must reconfirm that same read under current
authority. Replace the snapshot, never add to it. On null, revoked authority or reader failure,
discard the proposal and preserve the previous committed read and boundary. A matching object
alone cannot prove continuity. Source integrity, interruption handling, atomic storage and
actual session matching remain host work. Do not read on the UI thread.

## Reproduce

From the checkpoint run `bash K/P47.24/run.sh lib build-vitals tech/ExitReasons.kt` with Bash 4+,
JDK 17+, existing Kotlin 2.5.0 and JUnit 4.13.2 jars and a fresh output path.
Use the exact bytes of L's P46.13 file from commit `46482452947705ff10153bcf6b7eedd57ec6c7d9`
at `proposals/book2/L/P46.13/platform/src/main/kotlin/studio/platform/exit/ExitReasons.kt`.
The runner checks its SHA-256 before compiling. This revision adds a diagnostics window
and retains the same six `ExitKind` values. It cannot associate exits with sessions.

The runner compiles platform separately, builds two synthetic hosts from shared plus variant
sources and supplies their directory to the test JVM via the variants system property.
Only debug contains the rehearsal class. The actual Gradle releaseAudit and packaged class
scan remain open.

The debug menu, real sessions, verified current store thresholds with their own denominators,
playtests, P43.23 delivery and P47.24 LIVE report remain open. No service or upload ran.
Retain P25.25, Book 1 GO, immutable approved P26.01, P42.25 GO, CAST-01, LOG_ROW, level 0
and 2D fallback. No integration, ledger or acceptance claim.
