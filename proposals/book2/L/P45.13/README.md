# P45.13 · Payment boundary · isolated proposal

From the archive root set JARS to the existing Kotlin 2.5.0, JUnit 4.13.2 and Hamcrest 1.3
jar directory. Use JDK 21. Set J to the read-only J45 proposals/book2/J directory.
Keep L P45.02, P45.10–12 and P45.21 alongside this pocket. The J task blob is
c0dd55ede5ac8b4e995424061b03bcd6cc990c3d.

```bash
export J_TASK="$J/P43.15/build-logic/convention/src/main/kotlin/CheckStoryPathTask.kt"
JARS="$JARS" bash proposals/book2/L/P45.13/check.sh
```

Run NothingElseForSale.checkStory on all five decoded tables with P45.02 access before
dropping unknown fields. Use null only for absent tables. Decoder and binder errors,
including unresolved symbols, must block compilation independently. Once symbols bind,
supply typed Reference nodes and their definitions in a second pass. Only reachable
definitions are traversed. A plain string never expands as a symbol. Whole local and
store IDs in keys or values and reserved product fields fail. Container identity and
symbol visits bound traversal even with shared or cyclic definitions. Binding the real
compiler's expressions to these inputs remains open.

CheckPayBoundaryTask.forbiddenPath accepts canonical project paths. Apply it separately
to the policy and each complete resolved project graph. A non-null result gives a path
from a story module to services, including via the app shell or hub. J45 P43.15 also
checks the wider service policy. StoryPathComparison runs J's unchanged traversal on
synthetic rows and matching inventories with fixture readers in place of H's helpers.
The graph controls confer no permission for a new hub edge.

The source fixture reads nine Kotlin files from P45.10–12 and P45.21, including the
host and service tests. The predicate allows each file at its original module and
rejects its contents in each of five synthetic story modules. Module identity comes
from the caller, never from the source package. The singular `:app` is the host.
The plural `:apps:*` contains story modules.

P45.21's service test imports the app coordinator in a combined JVM harness.
Model that as a production edge and the host's existing dependency closes a cycle.
The payment path predicate has no story root in that graph. J's wider traversal
rejects it. Keep the drill isolated pending an approved test layout.

Alongside service pay packages, both source and API predicates check the host and
hub pay packages and qualified NeedsPass and FakeStore names. The Kotlin scan
covers imports, aliases, qualified references inside string templates
and nested comments. Malformed strings and comments fail closed. Real callers, compiler
resolution of external aliases, H inventory, production graph, source tree, engine
API dump, Gradle registration and positive and negative builds remain open. All upstream
holds stand.
