# P49.04 · An episode in a terminal

Isolated writer-only Kotlin/JVM draft. Pass title and positive episode to `PlayDraft.run` after
the verb. Use a listed number or an exact, unique typed form such as `pin p1`, `search two words`
or `row 23`. ASCII digits alone and leading colons are reserved. Use `:where`, `:flags`, `:open`,
`:restart`, `:route`, `:save name`, `:load name` or `:quit`. Only accepted inputs enter a route.

Follow the P11.12 replay call shape with one serialized input per UTF-8 line. Pin a verified pack,
source map and starting carry for the session. Replay candidates separately and return null on
any rejection. Supply only the final step's newly revealed arrivals and the last revealed item's
mapped line across the whole replay, including after a load. List only visible actions. Supply
single-line tokens without controls and terminal-safe display text. The local adapter must validate
route locations, contain file errors as null or false and protect private output. Never log it.

Run `bash K/P49.04/run.sh` or `bash proposals/book2/K/P49.04/run.sh` with JDK 17+ and the existing
Kotlin 2.5.0, JUnit 4.13.2 and supporting jars in `lib/`. Scratch stays under `build/k3/`.
The eight tests use synthetic frames and in-memory routes. Real pack and CLI wiring, the virtual
director, route files and comparison of mini against the real engine hash remain open.
P49.02, P11.12, P09.23, P25.25, Book 1 GO, approved immutable P26.01 and P42.25 GO stay held.
