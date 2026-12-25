# Add a tool surface

A surface is the panel a question opens. This example adds a shelf chooser.
Keep the same options available to a player who cannot use a gesture.

1. In `title.toml`, add `SORT = "shelf"` to the existing `[vocab]` tools
   map. A tool prompt starts with `SORT · `. The spaces and middle dot matter.
   The prompt and ordinary options belong in the episode.
2. Add `Shelf.kt` under `surfaces/src/main/kotlin/studio/surfaces/`.
   Implement [SurfacePlugin](../../ui/phone/src/main/kotlin/studio/ui/phone/plugin/SurfacePlugin.kt)
   with `kind = "shelf"`. Pass the existing card plugin into its constructor.
   The host owns the panel and decides whether a submission is still legal.
3. In `Surface(request, host)`, render `request.interaction.prompt` and a
   scrollable list of its visible options. Give each row its own label.
   Disable tried rows. Call `host.choose(row.index)` with the supplied
   index, even if the list was reordered. Offer dismissal only when
   `dismissible` is true. Delegate an empty list to
   `card.Surface(request, host)` so the session can supply the fallback.
4. In [PluginWiring.kt](../../app/src/main/kotlin/studio/app/PluginWiring.kt)
   add `Shelf(card)` to the tools in `install`. Register the same kind in
   `build` with its own card. Keep exactly one registered `card` per registry.
   Avoid retaining a question or host when the prompt changes.
5. Extend `ui/phone/src/test/kotlin/studio/ui/phone/PluginsTest.kt` for the
   registry. Put row and accessibility tests in `surfaces/src/test/`.
   Check a chosen row, a tried row, an unknown kind and Back.

Run against the default debug catalog. Omit any solo or title selection.

```sh
./gradlew :ui:phone:testDebugUnitTest --tests '*PluginsTest'
./gradlew :surfaces:testDebugUnitTest
./gradlew :app:testDebugUnitTest --tests '*PluginWiringTest'
```

**Skipped-step check.** Omitting the shelf registration made the identity
assertion receive the registered card. Check that the known kind resolves
to the shelf and an unknown kind still resolves to the card. The checked
prototype forwarded option 3 once and ignored its tried copy.
