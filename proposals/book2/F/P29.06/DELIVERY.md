# Private notice delivery

Run `LIB=/absolute/path/to/jars bash proposals/book2/F/P29.06/delivery-check.sh` from the repository root with the JDK and jars in README.md. The bare JVM check extracts the pinned Notice, NoticeKind, Ctx and OpContext declarations without serialization annotations. It runs the original reducer tests and synthetic delivery tests. The normal engine module supplies these types directly.

Use one ThreadDelivery per session. Give it the revealed history or its last compact checkpoint. Supply a resolved private destination and the director's prepared notice together. The saved list holds both endpoints per row and the exact cursor. Replace it atomically before acknowledging save. A rejected save leaves the item retryable. Dispatch publishes one arrival after acceptance. A failing subscriber does not cause replay.

The test sink stores checkpoints in memory and selects by thread and sequence in the current episode. Durable storage, full event and UI wiring, serializer checks and the episode fixture remain open. The checkpoint rebuilds rows only and does not replace the event history or a durable notice queue.
