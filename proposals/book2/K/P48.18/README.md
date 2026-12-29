# P48.18 · Clip files and linked log rows

Use JDK 17+, existing Kotlin 2.5.0 and JUnit 4.13.2 jars, and fresh output.
From the checkpoint root run

```sh
bash K/P48.18/run.sh lib build-files /path/to/reference /path/to/file-sources
```

Use proposals/book2/K in a checkout. The runner verifies Ids.kt at Book 1
5318a2bce38e7d2a08aaed51390d89613e977155. Place P31.02 Document.kt, P31.07
ScanLines.kt and P31.09 DocDetails.kt side by side in file-sources. SHA-256 pins
are in run.sh. Only AssetId construction, FileId, LineTarget and the declarations
before DocDetails are projected. The files draft compiles without video or chat.

- Supply validated local metadata, file and asset IDs and bindings for one revision.
  The row and panel read the same facts. Preserve null for missing and display empty
  facts with the localized blank label. Supply localized name and capture strings.
- Offer the panel's details using its directory ID. Resolve only while that panel
  is open and its target listed. Share G's DetailAttempt across the live question.
  Retire attempts and callbacks on question, panel or revision changes.
- Bind the source line of the actual P31.12 entry after validating the row. Preserve
  LOG_ROW and its original citation throughout. Supply clip-relative milliseconds,
  independent of story time. Reject out-of-range offsets before flooring to the
  visible frame. Duration rounds up to include the last frame, as in P48.05.
- On explicit tap only, the host rechecks route ownership, revision and access and
  opens P48.11 at the supplied frame, including for 2D stills.

Synthetic checks cover requests, panel confirmation and time arithmetic. P48.11,
P21.09/.10, P31.09/.12, real file kinds, details matcher, binding, visibility, host,
rendering, playback counts and SHOT remain open. Preserve CAST-01, LOG_ROW, level 0,
2D fallback, P25.25, Book 1 GO, approved immutable P26.01, P26.25, independent P35
and P42 reviews, P42.25 GO and P50 owner GO. No JVM or SHOT acceptance.
