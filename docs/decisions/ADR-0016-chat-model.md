# ADR-0016 · Typed chat definitions

Chat uses the manifest's thread kind and hosting app to partition routes. It
also needs the engine's lexicon key constants. Copying those identifiers into
the renderer would let the route and language tables drift from the compiler.

Allow the chat module an implementation dependency on the existing script
model. The player already includes this model through the engine. No compiler
or new library enters the runtime graph. Keep rendering inputs limited to
revealed views, thread presentation metadata and lexicon keys. Route actions
and selection continue to use the phone host.

Remove this edge if a public projection later exposes every required type and
key. Recheck app scoping, lexicon coverage and the allowed module graph together.
