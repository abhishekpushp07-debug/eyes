# ADR-0011 · Let studioc inspect saves through the engine

The support command needs the same integrity checks and replay rules as the player. The JVM CLI now depends on the engine for `SaveCodec`, `World.start` and `Replayer`. The compiler and script model keep their existing dependencies.

This adds one internal project dependency. The engine's production code depends only on the kernel and script model among Studio modules. Its tests can still request compiled fixtures because the CLI uses the engine's main artifact.

The command reads files without modifying them. It prints identifiers, counters, hashes and status. It never prints journal payloads or pack dialogue.
