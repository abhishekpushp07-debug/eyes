# ADR-0009 · Resolving story inputs and replaying choices

Accepted 2026-12-23

## Context

A journal must replay without a UI. Targets, proof attempts and optional choices need deterministic rules. P07.09 and P07.12 also specify different faults for a self-jump.

## Decision

- Number targets from zero in option order, then target order. An action uses the blocking action first, then the earliest open optional action. A page submission supplies one bank index per blank in reading order.
- Require a held pin for a proof option listing evidence, even with direct choice input. Any listed pin qualifies. A direct choice uses the first held pin in the list.
- On a non-right retry, run the outcome and disable that option. In patience mode, deduct one from the contact in the anchored or current thread and continue only while patience remains. For groups, use the lowest non-player contact ID. Without a matching contact, keep the retry available. An unlisted pin costs patience only when the title enables that rule. Dismissal and timeout apply to optional and patience interactions.
- At each stop the FirstRight test policy accepts open pin offers, then answers optional interactions before the blocking input. It prefers the first right answer, with partial as a fallback. These inputs appear in its journal. Ordinary play leaves offers and optional choices to the player.
- Report a self-jump as `ENGINE_RUNAWAY` to preserve P07.09. Earlier targets produce `ENGINE_BACKWARD_JUMP`. Both stop before moving the cursor.

## Consequences

Skipping manual evidence can rule out a proof. The policy makes that evidence available on its reference path. Apply, driver, flow and determinism tests check input validity, visited paths and replay.

## Reversal

Version changed input semantics and retain a reader for prior journals. Replay the same fixtures under each version and compare world hashes, visited lines and final flags. Changing only jump diagnostics also requires updating the two affected fault tests.
