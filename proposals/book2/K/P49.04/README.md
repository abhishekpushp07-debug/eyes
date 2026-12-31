# P49.04 · An episode in a terminal

Isolated writer-only Kotlin/JVM draft. Pass title and positive episode to `PlayDraft.run` after
the verb. Use a listed number or an exact, unique typed form such as `pin p1`, `search two words`
or `row 23`. ASCII digits alone and leading colons are reserved. Use `:where`, `:flags`, `:open`,
`:restart`, `:route`, `:save name`, `:load name` or `:quit`. Only accepted inputs enter a route.

Follow the P11.12 replay call shape with one serialized input per UTF-8 line. Keep routes
input-only. On a new session replay them against the newly selected episode. Use one serialized
owner. Enroll the full revision before reads. Construct a fresh Revision from its checked
P49.02 input generation, pack digest and ordered source lines. Verify the actual pack, map,
episode and starting carry together. The draft checks digest syntax and occurrence identity.
It cannot verify how an adapter obtained the lines.

Return that same Revision object from selected while live. Retire it permanently on any change
or loss, even if the same bytes return between observations. A matching plan or disk cache hit
alone cannot authorize reuse. Run returns 1 on unavailable or lost selection. Start a new
session after replacement. Do not relabel retained frames with the new selection.

Replay candidates separately and return null on rejection. Supply a Frame from the exact
revision used for replay. A stale candidate leaves both position and journal unchanged.
Include only the final step's newly revealed arrivals and the zero-based instruction of the
last revealed item across the whole replay. After a load, `:where` still uses the current
map. An absent or invalid instruction or line yields no location. List only visible actions.
Supply single-line tokens without controls and terminal-safe display text. The local adapter
must validate route locations, contain file errors as null or false and protect private output.
Never log it. A save callback can already have taken effect when selection is lost.

Run `bash K/P49.04/run.sh` or `bash proposals/book2/K/P49.04/run.sh` with the sibling P49.02
draft, JDK 17+ and the existing Kotlin 2.5.0, JUnit 4.13.2 and supporting jars in `lib/`.
Scratch stays under `build/k3/`. Eleven synthetic tests use in-memory routes. The test runner
compiles the two cache sources alongside PlayTest. A test-only lowering stores the line table
in the witness. Moving an item at identical size and timestamp changes its generation while
preserving pack bytes. A stale frame is rejected at the preceding position. Replaying the saved
inputs on a warm build reports the new line and preserves the serialized route.

Real compiler and map wiring, virtual director, route files and mini against the actual
engine hash remain open. Preserve F0 enrollment and generation checks, H3 independent
recovery, durability and dispatch holds. No publication or recovery authority. Keep P49.02,
P11.12, P09.23, P25.25, Book 1 owner GO, approved immutable P26.01, P26.25, independent
P35/P42 review, P42.25 GO, P50 owner GO, CAST-01, LOG_ROW, level 0 and 2D. No formal acceptance.
