# ADR-0008 · Manifest serialization

Accepted 2026-12-23

The title model exposes kernel IDs and serializers to the compiler and tooling.
Use the serialization compiler plugin and Kotlin serialization JSON versions
pinned in ADR-0001. Both the kernel and serialization library belong on the
public classpath of the model. The kernel itself remains dependency-free
apart from the Kotlin standard library.

Encode each ID as a single string and validate on decode. Keep this conversion
in the model so the kernel has no serialization annotations. Decode collections
into immutable snapshots to keep subsequent UI reads consistent.

A later encoding change must preserve the canonical golden or explain the wire
change and its migration.
