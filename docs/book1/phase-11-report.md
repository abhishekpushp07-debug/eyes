# Phase 11 · Carried season campaign

The restored inputs reproduce the committed 400-season result on Linux with both Java 17 and 21. Both hosted jobs reproduced it on 24 December 2026. The Phase 11 gate with `-Pstudio.sim.runs=4000` passed in 44 seconds. It verified both the six-episode campaign below and all 8,000 plays of the two-episode mini fixture.

The integrated campaign includes the supplied Episode 5 rule. The six episodes reached all 254 options across 90 questions and both sides of all 89 branch sites. The three ending frequencies differ from the earlier draft distribution. Both the seed and the policy mixture matter for this comparison.

## Campaign results

4,000 seasons at seed 1 produced 24,000 completed episode plays. The simulator recorded 0 invariant violations and 0 failed rules.

| Episode | Runs | Ended | Faults | Soft locks | Input limit |
| --- | ---: | ---: | ---: | ---: | ---: |
| 1 | 4,000 | 4,000 | 0 | 0 | 0 |
| 2 | 4,000 | 4,000 | 0 | 0 | 0 |
| 3 | 4,000 | 4,000 | 0 | 0 | 0 |
| 4 | 4,000 | 4,000 | 0 | 0 | 0 |
| 5 | 4,000 | 4,000 | 0 | 0 | 0 |
| 6 | 4,000 | 4,000 | 0 | 0 | 0 |
| Total | 24,000 | 24,000 | 0 | 0 | 0 |

Every episode 5 run ended with exactly one of three flags. In rule order the counts were 130, 1,054, 2,816.

## Coverage and carries

| Episode | Ops | Branch sides | Options | Distinct carries | Dead lines | Rare lines |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| 1 | 253/253 | 18/18 | 43/43 | 663 | 0 | 0 |
| 2 | 142/142 | 20/20 | 37/37 | 3,145 | 0 | 0 |
| 3 | 117/117 | 20/20 | 46/46 | 3,844 | 0 | 0 |
| 4 | 158/158 | 26/26 | 49/49 | 3,889 | 0 | 0 |
| 5 | 189/189 | 52/52 | 44/44 | 3,914 | 0 | 0 |
| 6 | 159/159 | 42/42 | 35/35 | 3,942 | 0 | 0 |
| Total | 1,018/1,018 | 178/178 | 254/254 | — | 0 | 0 |

Coverage counts each instruction, branch side and option once per episode. Dead lines have no possible path under the flag checks. Rare lines remained possible and went unseen throughout the campaign.

## Reading time

| Episode | Fewest words | Median words | Most words | Bible range | Minutes (min / median / max) |
| --- | ---: | ---: | ---: | ---: | ---: |
| 1 | 2,480 | 2,677 | 3,122 | — | 12.40 / 13.39 / 15.61 |
| 2 | 2,362 | 2,575 | 2,810 | — | 11.81 / 12.88 / 14.05 |
| 3 | 1,608 | 1,876 | 2,408 | — | 8.04 / 9.38 / 12.04 |
| 4 | 2,540 | 2,774 | 3,281 | 3,450–3,950 | 12.70 / 13.87 / 16.41 |
| 5 | 1,422 | 1,707 | 2,309 | 2,000–2,850 | 7.11 / 8.54 / 11.55 |
| 6 | 1,963 | 2,155 | 2,575 | 2,750–3,350 | 9.82 / 10.78 / 12.88 |

At 200 words per minute, the measured routes include delivered messages, system items, narration, prompts and the labels and outcomes of selected options. Choices and retries can move a route outside the draft estimates. The bible estimates supplied in P11.08 cover episodes 4–6 only. Dashes mean that no estimate was provided for the episode. Minutes use decimal rounding to the nearest hundredth, with halves rounded up.

**Summary hash for 4,000 seasons**

`3609a7381382e2c7e1a771318c5057246b05f50544cda9a59522563cb9695f2c`

SHA-256 covers the last world hash of each season in seed order, separated by a single LF with no trailing LF.

## Independent checks

The four-worker benchmark completed 24,000 episode plays in 20.482 seconds. The 90-second budget left 69.518 seconds of headroom. Peak sampled heap was 166.1 MiB. Episodes 1 through 6 reached 184, 427, 365, 368, 583, 513 runs per worker-second, respectively.

Exhaustive mini coverage reached 100% across all four measures (90/90 ops, 14/14 branch sides, 18/18 options, 29/29 default events).

The 400-season determinism test matched the committed digest.

`74bc44c2b64802cf43d826ed6d88e81886d2e93cebba91933534c70ab9dcb197`

## Approved measurements

- P11.16 sampled 947 of 18,466 mini blocks and 1,888 of 37,043 first-episode blocks. All 1,000 paired seeds matched at the end. The accepted mean is 2.835 reloads per pair under the five percent rule.
- P11.21 runs on Linux with Java 17 and 21. The [first green GitHub run](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51653952875) matched the 400-season digest in both jobs on `2c380da2`.
- P11.24 counts hand-written public top-level types against 90. The current count is 88. Both inventories match all 227 JVM entries. The Android check freezes the 12 VM and world names used in seven source sets.
