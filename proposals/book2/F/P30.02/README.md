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

Draft conventions require the exact registered display name and slug IDs for spots and ambient beds. Unknown fields are rejected. BIND_PLACE_UNKNOWN is the detail on BIND_INVALID pending a shared diagnostic. The host test checks model fields and synthetic registry resolution. TOML loading, asset existence, generated serializer and pack round trips, and chapter checks remain open.
