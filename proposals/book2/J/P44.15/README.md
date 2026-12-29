# P44.15 · Answered skills

Run `JARS=/absolute/path/to/jars C_SOURCES=/absolute/path/to/sources bash check.sh`
with the P44.14 toolchain. Place these unmodified C proposals together in the external
source directory. Their SHA-256 values pin the three inputs from book2/work-c
at 8f0bbdfcfe3e166112c823c01270e1a447e208a2.

| proposals/book2/C path | SHA-256 |
| --- | --- |
| P40.02/Interaction.kt | 5b42556b5a66ace924eeff67dc1c46d4de47ebfb30f41cef370384c1edd0425f |
| P40.02/Skill.kt | 85013b61a95c34ffab8776da37ee2fcd9732e35d43b180b98d1f6bfb54fce883 |
| P40.14/HelpStats.kt | 800e5ff87f6692d40b31cd85bb0b0a89293cfa36136db3c1b488d4214989c79b |

This pure step handles only the FirstUse subset of P44.14. Supply the validated id to
skill mapping for that subset and keep the original offered interaction at its exact
visit. The single writer must pin the catalogue, title, episode run, statistics and
original offers together. Never join across attempts or reconstructed histories.
Use only confirmed answers in HelpStats. An opened question, hint, timeout or
unmatched visit cannot earn a skill. Every mapped skill on an answer counts once.
The return value retains all prior earned ids.

Three JVM tests exercise C's interaction projection and answer receipts. The projection
still needs verification against production IR. The shared rule representation, full
earned signature over Emit and Statistics, episode, season, page and pin rules,
compiler and save wiring, verified union after a choice, cloud transfer, world-hash
comparison and mini playthrough remain open. No identifier is sent or stored here.
