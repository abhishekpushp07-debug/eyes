# P45.13 · Payment boundary · isolated proposal

From the archive root set JARS to the existing Kotlin 2.5.0, JUnit 4.13.2 and Hamcrest 1.3
jar directory. Use JDK 21. Set J to the read-only J39 proposals/book2/J directory at
e4cd614614426f34e0d90877925b1a266f153c8d. The J task blob is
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
from a story module to services, including via the app shell or hub. J39 P43.15 also
checks the wider service policy. StoryPathComparison runs J's unchanged traversal on
synthetic rows and matching inventories with fixture readers in place of H's helpers.
The graph controls confer no permission for a new hub edge.

The Kotlin scan covers imports, aliases, qualified references inside string templates
and nested comments. Malformed strings and comments fail closed. Real callers, compiler
resolution of external aliases, H inventory, production graph, source tree, engine
API dump, Gradle registration and positive and negative builds remain open. All upstream
holds stand.
