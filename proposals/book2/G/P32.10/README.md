# Stage visibility binding

Place beside P26.11 and P32.09. Run `bash check.sh LIB` with JDK 21 and Kotlin 2.5.0 compiler/runtime jars,
JUnit 4.13.2 and Hamcrest 1.3 in LIB. See docs/bindings.md for the fields.

Run `bash binding.sh LIB BASE CORE` with the sibling proposals, the technical reference tree
5318a2bce38e7d2a08aaed51390d89613e977155 and the serialization-core JVM 1.10.0 jar.
The script applies the reader patches in a temporary directory. The source fixture supplies
positioned decoded tables. The legacy and list-only readers still reject viewing fields.

Use readViewingStages with an unambiguous anchor resolver, the complete delivery graph and
conservative site flags from the same lowering. Mark a site unsafe if any path is unsafe.
Include only grants that persist until the stage. Model initial access with a separate entry
grant node. Multiple branches may grant the same target. Errors point to the stage header.
Production TOML, graph extraction, pack output and actual chapter verification remain open.

For a main-program graph with matching indices, readProgramViewingStages takes the pinned
Op list, guaranteed Say/Sys delivery PCs and committed Grant PCs. Include bypass edges for
skipped deliveries. Supply only grants known to persist. File and thread access remain explicit.
The adapter derives pin names from instructions and checks every path for a previous delivery
even if the first-item flag is false. Use the lower-level reader for other delivery types or
pre-existing pins. Graph extraction and completion facts remain the caller's responsibility.
