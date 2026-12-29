# P48.17 · A clip in a conversation

Use JDK 17+, the existing Kotlin 2.5.0 and JUnit 4.13.2 jars and fresh output.
From the checkpoint root run

```sh
bash K/P48.17/run.sh lib build-chat /path/to/reference /path/to/WaitingPhoto.kt
```

Use proposals/book2/K in a checkout. The runner checks the AssetId source at Book 1
5318a2bce38e7d2a08aaed51390d89613e977155 and the P29.07 WaitingPhoto.kt source
(SHA-256 8fbd7b467d801c2fcc218f57563e22856729a2230e06134abc5fb42de48e1220).
It compiles the projected value constructor, photo control and chat draft together.

- Serialized, synchronous, infallible host only. Use one WaitingPhoto.Session and one
  wrapper per live arrival in a revision. Pass the exact current owner, its returned
  bubble, the resolved poster and oriented dimensions. Use the validated clip ID as
  asset and the formatted duration as sizeLabel. Apply arrival effects as usual.
- Reuse tile in chat and grid. Show the micro preview until the matching poster
  arrives. Use the photo prompt and glass or tint while closed. Only a revealed
  message can supply the host's quote and forward actions. Recheck access at use.
- Supply active monotonic time. Capture each Tap and Visit by identity. Route opens
  exactly once inside the callback. Treat returned OPEN effects as journal facts only.
  Apply NUDGE and CONTINUE once. Notify ended only at actual completion, including
  the 2D path. Close and disconnect the visit before replacing it or deleting the
  message. Retry refused deletion after close and wait release. Show the ordinary
  deleted marker on success. Keep pins outside the message lifetime.

Synthetic checks count viewer requests and compare successor effects. The pin case
checks only a detached asset and frame. Real pin reopening, world and journal parity,
P48.09/.11, P17.14, P19.19/.20, interruptible P29.07 dispatch, restores, host navigation,
actual sharing, rendering, playback counts and SHOT remain open. Preserve CAST-01,
LOG_ROW, 2D stills, level 0, P25.25, Book 1 GO, approved immutable P26.01, P26.25,
independent P35 and P42 reviews, P42.25 GO and P50 owner GO. No JVM or SHOT acceptance.
