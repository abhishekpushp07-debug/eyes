# P49.05 · The shortest way to any line

Run `bash proposals/book2/K/P49.05/run.sh` from the checkout root or `bash K/P49.05/run.sh` from
the extracted checkpoint. Requires JDK 17+ and the existing Kotlin 2.5.0 and JUnit 4.13.2
jars with their supporting jars in `lib/`. Temporary output stays under `build/k3/`.

Call `RouteFinder.to(pack, line, past)` on a pinned, local authoring view. Supply one sample per
campaign run, including a neutral starting carry for an opening episode. An explicit past is exclusive.
Otherwise distinct carries are tried by frequency, ties by first observation. Search is breadth first
within each carry, using source order for equally short paths. Found returns the starting carry.

- Use immutable input, carry and state values. State equality must imply identical future behaviour.
  Enumerate accepted moves in stable order with a fixed seed. Each arrival supplies **newly revealed**
  source lines, including the opening reveals. Execution coverage alone cannot establish visibility.
- Supply the guarding conjunction in source order, with positive terms true and negated terms false.
  Snapshot flags at the branch and associate it with the guarded lines. On exhaustion the closest
  failed check by number of unmet terms wins. Report all known setting sites for those terms.
- Visited counts distinct continuation states per carry, summed across attempted carries. The shared
  default limit is 50,000 start and advance calls including duplicates. A limited result leaves
  reachability unknown. A complete search with no witness reports no observed reveal.

Eight isolated JVM tests cover synthetic routes. At the pinned base the IR EpisodePack lacks a reveal
map, campaign carries and flag sites. RoutePack is an internal typed view pending real VM, director,
source map and campaign wiring. Retain P49.04, P11.02 and P11.06 checks. Real mini replay, campaign
coverage within bound, timings, release exclusion and formal acceptance remain open.
