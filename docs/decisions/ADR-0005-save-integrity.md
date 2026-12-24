# ADR-0012 · Integrity of local progress

Store one private progress slot per title in app storage. The initial format needs no encryption. Its journal contains indexes, IDs and game state. Authored lines, credentials and payment data stay outside it. Device backup may transfer committed progress and settings.

An interrupted write or damaged file can cost a player progress. Check a CRC32 over the header and compressed payload before parsing and recover the prior good generation if necessary. The checksum detects accidental damage. Anyone able to replace a private save could deliberately alter it.

When purchases arrive, the store will verify entitlements independently of local game progress. Editing a save must never grant access to paid content. Revisit authenticity if a title attaches value to untampered progress. A new format can add a keyed authentication tag in the trailer and a migration for existing slots.
