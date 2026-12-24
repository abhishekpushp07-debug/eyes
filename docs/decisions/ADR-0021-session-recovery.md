# ADR 0021 · Recover a story at the last successful input

Accepted for P13.14, 24 December 2026.

## Context

A failed story step could enter the journal, leaving the reader to replay a fault on the next launch. The hub also had no way to tell whether a successful load used the backup.

## Decision

Keep the pre-input world and journal when the VM returns a fault. The actor publishes a fault and ignores further play until the player leaves or sends `Intent.RetryStep`. Retry reopens just the failed action. A failed automatic send waits for a manual tap. Previously accepted choices remain final.

Publish `SessionNotice.RESTORED_FROM_BACKUP` on successful fallback. The existing acknowledgement consumes it once. An incompatible update takes precedence and explains the episode restart.

## Consequences

These additions use the existing intent and notice contracts. There are no new top-level engine types or changes to pack or save formats. The UI receives a diagnostic code only. `SessionRecoveryTest` checks retry, close and reopen, and a backup followed by a clean launch.

## Reversal

Remove the UI handlers and session additions together before the API freeze. Re-run the save, fault and boot tests and review the API dump.
