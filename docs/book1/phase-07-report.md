# Phase 07 · Story engine verification

The JVM executed all six Tareekh episodes in order with carried state. Each reached its ending lock with zero faults. The two mini episodes also reached their endings.

## Measurements

| Check | Measured | Required |
| --- | ---: | ---: |
| Seeded journals matching after every input | 1,000 / 1,000 | 1,000 |
| Matching final hashes in a fresh JVM | 50 / 50 | 50 |
| Live and replayed mini journals | 200 / 200 | 200 |
| Replay rate over 2,100 inputs | 78,711.21 inputs/s | ≥ 20,000 |
| Six bound episodes after compilation | 6.797612 ms | < 60 ms |
| Malformed packs yielding fault steps | 300 / 300 | 300 |
| Exceptions escaping malformed-pack handling | 0 | 0 |
| Engine lines covered | 914 / 955 (95.707%) | ≥ 90% |
| JVM engine tests | 50 passed, 0 failed, 0 skipped | All |
| Public declarations in the API dump | 974 | Count recorded |

The API count includes 102 type declarations and 872 public members, including generated methods. It counts lines beginning with `public` after trimming indentation in `engine/api/engine.api`. The public API check, module graph, purity checks and Gradle gate passed.

Timing is the median from the verification run. The earlier pocket runs measured 43,788.79 replay inputs per second and 30.361614 ms for all six episodes. These measurements exclude compilation and do not measure Android frame timing.

## First-right results

Every cell gives measured and reference values in that order. The test compares the full sorted flag sets. The digests are the supplied 16-character prefixes of SHA-256 over sorted, comma-separated line numbers.

| Episode | Lines | Words | Cumulative flags | Line digest |
| ---: | ---: | ---: | ---: | --- |
| 1 | 250 / 250 | 4043 / 4043 | 9 / 9 | f6613189e492a3f7 / f6613189e492a3f7 |
| 2 | 139 / 139 | 3224 / 3224 | 12 / 12 | 325fa865eaa7cdf3 / 325fa865eaa7cdf3 |
| 3 | 114 / 114 | 2700 / 2700 | 17 / 17 | 54ef5f2a43543607 / 54ef5f2a43543607 |
| 4 | 147 / 147 | 3997 / 3997 | 25 / 25 | fc1cd07c2b82638e / fc1cd07c2b82638e |
| 5 | 110 / 110 | 2723 / 2723 | 34 / 34 | c121d8014782f7e0 / c121d8014782f7e0 |
| 6 | 132 / 132 | 3351 / 3351 | 44 / 44 | 28e94486c2b3d43e / 28e94486c2b3d43e |

The reference walk uses the author's script without presentation bindings. The test compiles this Level 0 path and reads the VM's executed program counters and chosen option indices. The development map includes the header, thread switches, grouped ledger lines and the transcript paired with each voice message. Only line numbers and word counts are exported. The word count excludes a trailing flag marker.

A second walk plays the actual bound packs. It checks every ending and cumulative flag set. An optional question in episode 1 can close between two input stops. The two walks can therefore differ in visited lines, and the line comparison above applies to the source walk.

## Assumptions

- How should the engine classify a jump to its own address? P07.09 requires `ENGINE_RUNAWAY`, while P07.12 includes the same case under `ENGINE_BACKWARD_JUMP`. The engine uses the first code for equality and the second for earlier addresses. Both halt. The decision and alternatives are in `docs/blockers/P07.12.md`.
- How should first-right treat optional interactions and manual evidence? At a stop the driver takes open pin offers and available optional interactions before the blocking input. The player may choose differently. The driver uses the first right option and falls back to a partial only if necessary.
- What if a proof or page is ambiguous? Input numbering, proof availability, retries and patience are specified in `docs/decisions/ADR-0009-vm-inputs.md`. Input journals carry identifiers and numeric indexes.
- How should a player answer a question that opens and expires between stops? This remains a presentation decision for the Director. The engine records both events without delaying execution.
