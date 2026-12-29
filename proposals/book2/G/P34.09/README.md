Run `bash check.sh LIB BASE KERNEL SERIALIZATION` with the existing Kotlin 2.5 compiler jars, JUnit 4.13.2 and Hamcrest 1.3 in LIB.
BASE contains siblings P32.05 and P34.07. SERIALIZATION is kotlinx-serialization-core-jvm 1.10.0. KERNEL is kernel/src/main/kotlin/studio/kernel at
5318a2bce38e7d2a08aaed51390d89613e977155.
Use bindReachable with immutable reveal snapshots, feasible successors in stable order
and an explicit visit budget. Paths record zero-based successor indices separated by slashes.
Branches ending elsewhere contribute nothing. Each path stops at the first matching question.
Budget exhaustion invalidates the whole result. Use bind directly for pre-enumerated item-only paths.
Create a script:model DateRecognizer once from validated DateForms. In the lookup callback use
`FoundArtifactBinding.revealedItems(recognizer, state.visibleFields, day, month)`.
Each field is a stable openable item ID paired with one revealed text in append order.
The first displayed match wins per ID. Bare days cannot enable a month on their own.
No engine or surfaces dependency is needed.
Use matching item identities for explicit row targets. For clock options pass all point and interval targets
to bindReachable as intervals and resolve each hit's validated marks from that same visible state.
Include an empty item collection for an option bound only to time. Only dots count as endpoints.
At play time rerun the query on current revealed fields. Never ship path reports.
Synthetic tests cover the binder only. Script transition wiring, original fixtures and host wiring remain open.
