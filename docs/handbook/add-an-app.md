# Add an app to the phone

A launcher entry names an **instance** of a registered app **kind**.
The example below uses a simple notes screen. Work in an existing Android
feature module, such as `apps/files` for a document tool.

1. In the title's `title.toml`, add the definition below alongside the other
   apps. Preserve those entries. Place the ID in the phone grid or dock.
   Use the ID for navigation and the kind for registration.

   ```toml
   [[apps]]
   id = "shelf-notes"
   kind = "notes"
   label = "Shelf notes"
   ```

2. Add `Notes.kt` in the module's `src/main/kotlin/` package. Implement
   [AppPlugin](../../ui/phone/src/main/kotlin/studio/ui/phone/plugin/AppPlugin.kt).
   Return `"notes"` for `kind`, `"app.notes"` for `labelKey` and
   `Icons.File` from the kit for `defaultIcon`. Add localized wording to
   the title lexicon as needed. A screen with no unread items returns
   `0` from `badge(state)`.
3. In `Screen(route, host)` resolve the manifest entry by both
   `route.app` and kind. Read revealed rows through `host.session`.
   Open with `host.nav.open(id, AppRoute(id))`. Push a detail route only
   after resolving its thread and row. Use `host.nav.back()` to return.
   Keep a missing target on the list screen.
4. Register the plugin once in both application lists in
   [PluginWiring.kt](../../app/src/main/kotlin/studio/app/PluginWiring.kt),
   in `install` for playback and `build` for the catalog check. Add tests
   beside `FilesPluginTest` for launcher visibility, route ID, icon, badge
   and Back. Verify duplicate kinds fail registration.

Run against the default debug catalog. Omit any solo or title selection.

```sh
./gradlew :apps:files:testDebugUnitTest
./gradlew :app:testDebugUnitTest --tests '*PluginWiringTest'
```

**Skipped-step check.** With the notes app missing from the registry,
`plugins.launcher(listOf(definition))` returned an empty list. The same
definition with its plugin installed returned one entry and the File icon.
