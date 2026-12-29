# Add a tool surface

A surface is the panel a question opens. This example adds a shelf chooser.
Keep the same options available to a player who cannot use a gesture.

1. In `title.toml`, add `SORT = "shelf"` under `[vocab.tools]`. If `tools`
   is already an inline table in `[vocab]`, add the entry there instead.
   Use `? SORT · Pick a shelf` with spaces around the middle dot. Give it
   two ordinary choices, Top and Bottom. A PIN option selects Proof first.
   A blank kind triggers `SEMANTIC_TOOL_EMPTY` during validation.
   Leave both choices unbound for the example. If you bind every choice to a
   target, set `optionPolicy = "always"` in its `[[choice]]` block instead of
   a delay or miss limit. Otherwise this tool can start with no choices.
2. Add `Shelf.kt` under `surfaces/src/main/kotlin/studio/surfaces/`.
   Implement [SurfacePlugin](../../ui/phone/src/main/kotlin/studio/ui/phone/plugin/SurfacePlugin.kt)
   with `kind = "shelf"`. Pass the existing card plugin into its constructor.
   The host owns the panel and decides whether a submission is still legal.
3. In `Surface(request, host)`, render `request.interaction.prompt` and a
   scrollable list of its visible options. Give each row its own label.
   Disable tried rows. Call `host.choose(row.index)` with the supplied
   index, even if the list was reordered. Offer dismissal only when
   `dismissible` is true. If the shelf UI is unavailable, pass the same
   request and host to `card.Surface(request, host)`. The card needs visible
   options. Test that Top and Bottom still appear and both work.
4. In [PluginWiring.kt](../../app/src/main/kotlin/studio/app/PluginWiring.kt)
   add `Shelf(card)` to the tools in `install`. In `build`, assign its
   `cardSurface(...)` to a local `card`, then list `card` and `Shelf(card)`
   alongside the dialog. Each registry needs exactly one card.
5. In `PluginWiringTest`, assert `surface("shelf").kind == "shelf"` on both
   the catalog and playback registries. Extend
   `ui/phone/src/test/kotlin/studio/ui/phone/PluginsTest.kt` with the
   registry check below. In `surfaces/src/test/`, check row labels,
   tried rows, dismissal and Back with the real shelf.

**In Book 3** step 4 and the registry check of step 5 are different. Return
the tool from `tools(at)` in your phase's file in
[book3](../../app/src/main/kotlin/studio/app/book3/PhaseWiring.kt) and pass
`at.card` as its fallback. If the player has to drag, pull or tap a mark, name the
movement in `gestures` of the same file: two places in parts of the tool's width
and height, and a lexicon key. The coach then shows it once, or says the words
under reduced motion. `PluginWiringTest` finds the tool by itself as soon as a
compiled title names it. Do not add it to the catalog or to `pendingTools`.

Run against the default debug catalog. Omit any solo or title selection.

```sh
./gradlew :ui:phone:testDebugUnitTest --tests '*PluginsTest'
./gradlew :surfaces:testDebugUnitTest
./gradlew :app:testDebugUnitTest --tests '*PluginWiringTest'
```

**Skipped-step check.** Omitting the shelf registration made the identity
assertion receive the card. To reproduce it in `PluginsTest`, create
`val shelf = Tool("shelf")`. With only `card` in the tools list,
`assertSame(shelf, plugins.surface("shelf"))` should fail. Add `shelf` and
verify the assertion passes while an unknown kind still returns `card`.
The checked prototype forwarded option 3 once and ignored its tried copy.
