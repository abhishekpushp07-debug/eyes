# Place definitions and registry binding

From the repository root run `bash proposals/book2/F/P30.02/check.sh` with JDK 21, LIB pointing to the directory of Kotlin 2.5.0 embeddable compiler and runtime jars, kotlin-test, kotlin-test-junit, JUnit 4.13.2 and Hamcrest Core 1.3. Set SERIAL to the kotlinx-serialization-core-jvm 1.10.0 jar.

Pass the complete Narration.places map and ordered decoded tables with their source locations to PlacesBinding.bind. The result follows registry order, even with missing tables. A spot inherits its parent's bed.

```toml
[[place]]
id = "room-2"
name = "Room 2"
grade = "dusk"
spots = [{ id = "entry", name = "Entry" }]
```

Draft conventions require the exact registered display name and slug IDs for spots and ambient beds. Unknown fields are rejected. BIND_PLACE_UNKNOWN is the detail on BIND_INVALID pending a shared diagnostic. The host test checks model fields and synthetic registry resolution. TOML loading, asset existence, title pack round trips, and chapter checks remain open.

For the generated serializer checks, set SERIAL to the colon-separated paths
of the serialization core and JSON JVM jars (tested with 1.13.0). Set
SERIAL_PLUGIN to the Kotlin serialization compiler plugin jar matching the
compiler (tested with 2.5.0). Run the same command. The extra tests encode
a sparse seven-place registry, check the decoded order and frozen spots,
and inject a description into a place and a spot. Strict JSON decoding must
reject both. This exercises PlaceDef records independently of the title pack.
