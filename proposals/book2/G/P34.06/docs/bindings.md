# Case binding

For `form = "case"`, resolve `demand = message(...)` against authored messages. Supply
`exhibits = [...]` as a unique ordered tray of immutable file and pin keys. For every path,
pass held or visible keys and the keys reachable by gathering. Resolve target aliases first.

Bind each sequence to its original zero-based option. A trailing star sets openTail and permits
more distinct items after the prefix. Validate at least two authored items per P22.11.
Pass the current zero-based pathIndex to resolve for player answers. Omitting it restricts resolution
to items available on every path, as used by the tray report.
The player can still submit one item. Closed answers match exactly, then open rules run in script order.
A miss is null. A prefix capturing an exact option is invalid in either order. The decision report
streams every permutation without replacement of the offered tray up to the longest option.
Keep that report in the compiler. Never expose counts or outcomes on the board.

Run `bash check.sh LIB CROSS` from the pocket with JDK 21, Kotlin 2.5.0 compiler jars, JUnit 4.13.2
and Hamcrest 1.3 in LIB. CROSS is script/compiler/src/main/kotlin/studio/script/compiler/bind/CrossBinding.kt
at 5318a2bce38e7d2a08aaed51390d89613e977155. The standalone runner selects the existing generic
validator before the compiler adapter and removes its unused imports. Synthetic typed binding only.
Source parsing, reachability extraction, original fixture and runtime translation remain open.
