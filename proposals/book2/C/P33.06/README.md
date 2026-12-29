# P33.06 · Broadcast references

Isolated draft. Run here with Kotlin/JVM 2.5 and a JDK.

```sh
kotlinc *.kt -include-runtime -d /tmp/streams-model.jar
java -jar /tmp/streams-model.jar
```

Check each stream against the episode item count before projecting a revealed path.
The opening item supplies title and account. Counts, reactions and captions all refer
back to items. Several cues can share an item. Their list order survives projection.
This draft assumes a single opening per definition and an optional end. The binder
still owns item kinds, anchor order, app lookup and path-specific endings.

At technical revision 5318a2bce38e7d2a08aaed51390d89613e977155, AppDef.kind
is a string. Use the stream kind on the carrying app without changing default apps.
Replace the local AppId with studio.kernel.AppId and its model AppIdSerializer.
The host needs kotlinx serialization annotations and the existing frozen-list
serializer for the cues and an optional, empty-by-default EpisodePack.streams field.
Preserve legacy canonical bytes and constructor compatibility. Map out-of-range
references to VERIFY_STREAM_ITEM in IrVerifier.

The host pack field, serializer plugin and runtime are absent from this isolated build.
PackCodec.V1 encode/decode of a six-cue EpisodePack, production verifier diagnostics
and legacy pack compatibility remain untested. No alternate codec is used.
