# Delivery units from measured inputs

Use JDK 21, the existing Kotlin 2.5.0, coroutines 1.11.0, JUnit 4.13.2 and Hamcrest 1.3 jars and H P36.16 at d3886a0f5be706a954c9301f066ee941a45567e4. The MediaBudget.kt Git blob is b61511fc37d75b57c8917e5866219692d452f286. Run in this folder.

```bash
export MEDIA_BUDGET=/absolute/path/to/proposals/book2/H/P36.16/src/main/kotlin/studio/script/compiler/report/MediaBudget.kt
JARS=/absolute/path/to/jars bash check.sh
```

This JVM proposal accepts parsed synthetic cuts, generated pack bytes and one H budget per season. Use contiguous one-based ordinals as in A20 SeasonFlow. Supply canonical media paths after resolving references. H reduces duplicate digests in each episode. An extra alias in the input map is rejected so a referenced path cannot disappear silently. Shared emitted paths count once per unit. Each in-memory folder holds all payloads and a sorted UTF-8 manifest with path, byte length and lowercase SHA-256 separated by tabs. The manifest excludes itself. The size report includes it.

Supply already compressed episode packs. Each pack must contain 1 to 60,000 bytes, including when several share a unit. Manifest rows must fit the P43.14 reader’s 4,096 ASCII bytes before the newline. These checks cover the in-memory format. Filesystem segment and path limits still require build checks.

Run deliveryPlan from the full parsed declarations to discover units before compilation. The compiler repeats the same calculation on measured input. The base module reserves the id `base` across all variants, matching P43.04 and P43.21. Pass a trusted writable build directory to writeDeliveryUnits. It writes a fresh child per invocation and returns that path plus the actual cuts only on success. Use the returned path directly. The build owns cleanup.

The provisional pack-name subset uses a lowercase ASCII letter followed by lowercase letters, digits or underscores. Build-wide identifiers must be unique. The 100-unit build limit and 60,000,000-byte unit limit do not bound the queue. Pass complete, stable input maps to the single compiler writer. No product source is edited. The pinned Book 1 emit/Emitter.kt blob b073c661 exists. Actual compiler integration, TOML parsing, template, real compile task wiring, mini fixture, store rules and P36.16 acceptance remain open.
