# ADR-0020 · Use the installed episode index in a playing session

Accepted for P10.22 on 24 December 2026.

## Context

The engine cache shared concurrent reads and could prepare the next episode. The Android host used a separate one-entry cache keyed by title metadata hash. It never sent progress to the engine cache. A title can keep its metadata while an episode changes.

## Decision

Add `cached` and `trimCache` to the existing pack source extensions. The host supplies its session scope, execution contexts, installed episode digests and a reader that verifies the expected digest. The cache remains internal. A source without an index shares one successful active read within the session. Opening an episode changes the host's recovery marker. Reading history and preparing the next episode leave that marker alone.

## Consequences

The session starts an IO read after passing 90 percent of the current episode. A memory warning drops everything except the active episode. A new session reads the installed index again. No existing signatures, save bytes or pack bytes change. `PackCacheTest` checks the boundary, repeat reads, selection, late resume and trim. `AssetPackSourceRoboTest` checks index verification.

## Reversal

The host can pass its original source to the loader and stop requesting prefetch. Keep the additive extensions until the next reviewed API change.
