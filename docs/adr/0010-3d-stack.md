# ADR-0010 · Inspecting a single object

Accepted 24 December 2026 for Phase 24

## Context

A player may need to turn evidence under a light and touch a particular surface. An entry-level
device must still expose the very same answers. Most sessions will never open this viewer.

## Decision

Use Filament 1.82.0 with gltfio, the precompiled ubershader provider and the small environment
utilities. OpenGL ES 3.0 gives broad coverage on API 26 and later. Keep material compilation
on the artist's workstation. Start one engine lazily and release it after 60 idle seconds.
Render only changed, visible frames. An opaque embedded Compose surface lets us crop and fade
the object within the phone. Its texture incurs an extra composition to measure on device.

Only `:render:scene3d` imports Filament. The host uses the existing Compose foundation plugin,
kernel asset identifiers, coroutine flows and JSON reader. It depends on no app module. A
renderer-free contract lets a JVM fake drive the screens and allows later on-demand delivery.
Book 1 handles one object. Places and staged scenes can reuse the host in later books.

Every object includes at least two stills covering every selectable region. The optional model
changes how a player examines evidence. It cannot add an answer, hint or prerequisite.

## Alternatives

- Stills alone lose the changing highlights that reveal fine marks as an object turns.
- Pre-rendered turntables spend pack bytes on many angles and require separate touch maps for each.
- A game engine adds another application lifecycle, native size and idle work for a single object.

## Consequences and reversal

The arm64 download increase must stay within 6.5 MB. Check each native library for 16 KB alignment.
Measure the first frame, idle frames and memory on GLES 3 hardware. On unsupported devices or load
failure, open the stills. To withdraw the feature, provide unavailable scenes, remove the native
implementation and compare answer targets against the stills tests. Existing saves need no migration.
