# ADR-0007 · JSON golden files in JVM tests

Accepted 2026-12-23

## Context

Tests compare JSON objects independently of formatting and key order. Array order still matters.

## Decision

Allow the test kit to depend on the Kotlin serialization JSON library pinned in
[ADR-0001](ADR-0001-stack.md). Parsing to a JSON tree keeps invalid JSON visible
and avoids writing another parser. The dependency belongs to the implementation
of the test kit and stays off the kernel runtime classpath.

## Consequences

An explicit golden update must run the tests even when Gradle has cached prior
results. Verification rejects an update request. Review the changed golden files
before committing. Adjacent actual files are temporary troubleshooting output.

## Reversal

If the golden helper moves into another test module, move its dependency and the
permission in the module graph with it.
