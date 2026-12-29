# P33.06 · Broadcast references

Isolated draft. Use Bash, Kotlin/JVM 2.5 and a JDK. Point TECH at the unmodified
technical tree at 5318a2bce38e7d2a08aaed51390d89613e977155. Run from this folder.

```sh
kernel=("$TECH"/kernel/src/main/kotlin/studio/kernel/{Ids,Outcome,Problem,SourceRef}.kt)
kotlinc "${kernel[@]}" *.kt -include-runtime -d /tmp/streams-model.jar
java -jar /tmp/streams-model.jar
```

Add the same four kernel inputs to the standalone .08, .09 and .23 commands
wherever Streams.kt is used. The AppId alias preserves their existing imports.
AppId.of checks the actual kernel identifier rules even for directly constructed ids.

Verify references against the episode op count. Use a single opening, nondecreasing
op indices, one cue of each kind per item except ordered effects and at most one end.
Other paths may use later anchors. Stop at the first revealed end on this path.
The opening supplies title and account. Cue data carries no words or viewer values.

For host integration, use the existing AppIdSerializer, serialization annotations,
FrozenListSerializer and an empty-by-default EpisodePack.streams field. Preserve
legacy canonical bytes and constructor compatibility. Map out-of-range references
to VERIFY_STREAM_ITEM in IrVerifier. Other diagnostic names are draft-local.

PackCodec.V1 encode/decode, serializer generation, legacy bytes and production
verifier checks remain open. This draft uses no substitute codec.
