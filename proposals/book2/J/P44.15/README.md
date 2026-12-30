# P44.15 · Answered skills

Run `JARS=/absolute/path/to/jars C_SOURCES=/absolute/path/to/sources bash check.sh`
with the P44.14 toolchain. Place these unmodified C proposals together in the external
source directory. Their SHA-256 values pin the three inputs from book2/work-c
at 8e12d1e14cc39d1e033c1a884578e57dea322554.

| proposals/book2/C path | SHA-256 |
| --- | --- |
| P40.02/Interaction.kt | 1984a0491d3cdf3ce4ac51c8af6297ceed2574317ef6873cdd687a9c8b510a54 |
| P40.02/Skill.kt | 63c5c92ee48cc390a287d49706f3fb482020208d57f3dd133d09e6d5570d6265 |
| P40.14/HelpStats.kt | e7a0de26738eef961174c510f28b0d2c9e030ed147e9044a34f60f81136678cc |

This pure step handles only the FirstUse subset of P44.14. Supply the validated id to
skill mapping for that subset and keep the original offered interaction at its exact
visit. The single writer must pin the catalogue, title, episode run, statistics and
original offers together. Never join across attempts or reconstructed histories.
Use only confirmed answers in HelpStats. An opened question, hint, timeout or
unmatched visit cannot earn a skill. Every mapped skill on an answer counts once.
The return value retains all prior earned ids.

Supply expectedRun from the installed run and order from its independent
replay. The two snapshots must describe the same episode and complete,
ordered answers. Check again after reading the offers, interactions and rules.
A pending visit, retired writer, missing offer or mismatched order defers the
award without dropping prior ids. The original five-argument entry point
accepts only unbound observations and its offer map must contain the complete
answered sequence in iteration order. It cannot authorize a run-bound row.
Never obtain proof of a run or replay by reading back its own statistics.

Seven JVM tests exercise C's interaction projection and answer receipts. The projection
still needs verification against production IR. The shared rule representation, full
earned signature over Emit and Statistics, episode, season, page and pin rules,
compiler and save wiring, verified union after a choice, cloud transfer, world-hash
comparison and mini playthrough remain open. No identifier is sent or stored here.
