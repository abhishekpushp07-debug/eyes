# P33.07 · Binding a broadcast

Isolated compiler proposal. Run in this folder with Kotlin/JVM 2.5 and a JDK.

```sh
kotlinc ../P33.06/{Streams,StreamCue}.kt *.kt -include-runtime -d /tmp/stream-binding.jar
java -jar /tmp/stream-binding.jar
```

The caller resolves each anchor exactly once and maps it to its episode op index.
Pass the carrying app's actual kind, the notice's independently resolved app, and
the original beats in order. Bindings contain no viewer numbers, reactions or
caption text. Typed effects keep declaration order. An invalid binding returns a
failed Result. Adapt failures to compiler problems with source references at integration.

A separate report walks each complete route in reveal order with its original times.
No opening means no stream. An explicit end wins on paths that reach it. Otherwise
the first scene away closes the window before that scene, or the episode closes it.
The caller marks beats already presented by the scene. Only their effects and end
remain in the window. Caption cues identify the stream host for focus and thread
routing. The report does not dispatch UI events. Read source beats only as revealed.
The evidence helpers identify the beat of a stated count or quoted reaction.

The synthetic checks exercise a conservative subset of text recognition. Supply
nonblank literal title words with exact case. Counts use unsigned decimal digits
with optional three-digit comma groups, then horizontal space and the viewers word.
The chat word precedes a straight-quoted run of Unicode symbols in one beat,
optionally separated from the quote by a colon or spaces. Other punctuation,
localized numbers and all possible emoji sequences are outside this probe.
Multiple matching statements of one kind per item and count overflow fail binding.

At 5318a2bce38e7d2a08aaed51390d89613e977155, Anchors.at supports event
prefixes. Narration.read preserves quoted text and Op.Narrate retains the beats.
DefaultGrammar matches app.notice against external app labels. Confirm how a
stream app obtains a typed notice before integration. The host must supply title
words, anchor and op mapping, paths and scene membership. TOML handling, pack
wiring, compiler diagnostics, docs/bindings.md, director routing and the authored
Episode 5 checks remain open. No alternate codec or title format is supplied.
