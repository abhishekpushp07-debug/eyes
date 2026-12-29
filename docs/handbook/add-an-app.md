# Add an app to the phone

Add a notes screen in `apps/files`. Use its ID for routes and kind for registration.

1. In the title's `title.toml`, add the definition below alongside the other
   apps. If the title uses implicit defaults, explicitly list the entries
   from `AppDef.defaults` you want to keep. The first `[[apps]]` replaces
   the defaults. If any episode uses `K |`, keep exactly one app with
   `kind = "ledger"`. Its ID and label can differ from `ledger`.
   Add `"shelf-notes"` to `grid` or `dock` under `[phone]`.
   An undeclared placement ID triggers `SEMANTIC_APP_UNKNOWN`.

   ```toml
   [[apps]]
   id = "shelf-notes"
   kind = "notes"
   label = "Shelf notes"
   ```

2. Add `Notes.kt` in the module's `src/main/kotlin/` package. Implement
   [AppPlugin](../../ui/phone/src/main/kotlin/studio/ui/phone/plugin/AppPlugin.kt).
   Return `"notes"` for `kind`, `"app.notes"` for `labelKey` and
   `Icons.File` for `defaultIcon`. The launcher displays `AppDef.label`
   from the manifest. Localize in-app text separately in `lexicon.toml`.
   Return `0` from `badge(state)` when there are no unread items.
3. In `Screen(route, host)` resolve the manifest entry by both
   `route.app` and kind. Read revealed rows through `host.session`.
   The launcher opens `AppRoute(id)`. Push a detail with
   `host.nav.push(AppRoute(id, thread, seq.toLong()))` after checking the
   thread belongs to this app and the row is revealed. Keep missing
   targets on the list. Use `host.nav.back()` to return.
4. Register the plugin once in both application lists in
   [PluginWiring.kt](../../app/src/main/kotlin/studio/app/PluginWiring.kt),
   in `install` for playback and `build` for the catalog. In `PluginWiringTest`,
   check both registries with the definition below. Test route ID, badge
   and Back beside `FilesPluginTest`. Verify duplicate kinds fail registration.

**In Book 3** step 4 is different. Do not edit `PluginWiring`. Your phase owns
one file in [book3](../../app/src/main/kotlin/studio/app/book3/PhaseWiring.kt),
for example `P58Wiring.kt`. Return the app from `apps(at)` and the same kind
from `catalog(title)`. `at` holds the title, the episode, the session, the
playback tools and the verified media. Badge and routes come with the plugin.
A film plays through `at.tools.media?.video`, the one player of the phone. While
it is null, show stills. Never open a player of your own.

Run against the default debug catalog. Omit any solo or title selection.

```sh
./gradlew :apps:files:testDebugUnitTest
./gradlew :app:testDebugUnitTest --tests '*PluginWiringTest'
```

**Skipped-step check.** Use
`AppDef(AppId("shelf-notes"), "notes", "Shelf notes")` as `definition`.
Omitting the notes plugin made `plugins.launcher(listOf(definition))`
return an empty list. With registration restored, expect exactly
`listOf(definition)`. Check `plugins.app("notes")?.defaultIcon` separately
against `Icons.File`.
