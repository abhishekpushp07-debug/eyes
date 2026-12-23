# ADR-2024 · Verify the evidence vocabulary with the production reader

Accepted 2026-12-23 for P20.24

## Context

The evidence vocabulary belongs to the shared model. Tests also need to verify
the first game's actual override and literal lookups in two UI modules.
The test needs to count explicit entries even when a writer supplies the
default value. Comparing the resolved strings alone would miss those entries.

## Decision

Add the existing model, compiler and pinned TOML library to the evidence unit
test classpath. Use the production reader for resolved strings and the TOML key
list for explicit overrides. Select the first title from the catalog fixture.

Declare the fixture, manifests, lexicons and both consumer source trees as test
inputs. Keep the default and formatting tests in the model module so the ledger
can verify their results in that module.

## Consequences

The Android unit test can call the same reader as the compiler. Production
dependencies, library versions and the packaging boundary in ADR-0002 stay
unchanged. Changing a lookup or an override invalidates the affected test.

## Reversal

Move the reader assertion to the compiler if a shared test fixture replaces
the direct check. Remove these test dependencies and verify the same override,
default coverage and module graph.
