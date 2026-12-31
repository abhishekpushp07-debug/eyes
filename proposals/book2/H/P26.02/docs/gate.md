# Two-book gate proposal

Check the union of all `docs/book*/pockets.json` definitions. Require unique IDs
and resolve dependencies across books. The existing gate remains authoritative
until the proposal is integrated.

| Check | Required evidence |
| --- | --- |
| JVM | Passing unit or property test in the assigned module |
| SHOT | Screenshot comparison against the approved golden |
| BUILD | Passing named build task or verified build property |
| SIM | Reproducible simulation or tool check with the required result |
| DOC | Document reviewed against its acceptance criteria |
| DEV | Phone or GPU emulator run with the required device artefact |
| LIVE | Owner run against a real account or deployed service with an artefact |

Use `done` only after every check passes. Record numbers and name the actual
DEV or LIVE artefact. A statement of success alone gives no evidence.

Use `pending-device` only for a prepared DEV check awaiting hardware.
Use `pending-live` only for a prepared LIVE check awaiting the owner.
Reject either status on the wrong kind and identify the pocket in the error.
For each pending LIVE check, record the exact owner steps and required number
or screenshot in `docs/book2/pending-live.md`. Both pending statuses satisfy
dependency ordering while leaving the check open. They grant no release approval.

Maintain one plain section per LIVE pocket in `docs/book2/pending-live.md` across
the full book indexes, including future entries, completed entries and entries
awaiting a device. Use a heading like `## P26.01 — Check` with the actual pocket ID,
then give the owner steps and the required number or screenshot. The structural
check verifies section coverage. Reviewers must still verify the instructions
and inspect the actual evidence. A plan grants no credit on its own.
