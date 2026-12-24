# ADR 0017. Render screenshot matrices inside the real theme

## Decision

Allow `:ui:testkit` to depend on `:ui:kit` for `StudioTheme`. The kit’s production
classpaths remain independent of test code. The reverse edge comes only from
the existing unit test convention. Both modules keep the same Compose BOM.

## Consequences

Matrix cases inherit the same colours, fonts and motion settings as the gallery.
The helper resets Android configuration between cases. Animation frames sample
a fixed play time, so capture order and machine load cannot change a frame.
The comparison accepts at most one differing pixel per thousand. No new image
format, UI test library or runtime resource is needed.
