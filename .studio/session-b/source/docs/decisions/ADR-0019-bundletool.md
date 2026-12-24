# ADR 0019 — Measure release downloads with AGP’s bundletool

Accepted in P13.22.

## Context

The store delivers device-specific splits. A bundle’s file size does not predict the download for either ARM target.

## Decision

Expose bundletool 1.18.3 to the convention plugin at compile time only. Android Gradle Plugin 9.5.3 already supplies that version and its runtime dependencies. Use AGP’s AAPT2 executable and the Java command API to build split sets and calculate download sizes. No extra command-line installation or Android dependency is required.

## Consequences

When upgrading AGP, match the catalog pin to its bundletool version and run the release size report on both ABIs. The task parses bundletool’s machine-readable size table and rejects missing or invalid measurements. A budget overrun remains informational through Phase 24.
