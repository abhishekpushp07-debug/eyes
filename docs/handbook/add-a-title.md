# Add a title to the library

Run these commands in the same shell from the repository root.

```sh
./gradlew :script:cli:installDist
export PATH="$PWD/script/cli/build/install/studioc/bin:$PATH"
```

The checks below use
[Last Light](../../titles/demo-two/title.toml) so you can try them immediately.
Use your own ID when checking a new title.

1. Copy [the template](../../titles/_template/) to a **new** folder under
   `titles/`. Choose a unique lowercase ID. Keep it stable because saves use it.
2. In `title.toml`, match the folder ID, set the display name, version, engine
   API and language. List the seasons and episodes in reading order. Set
   `[vocab]` for the player's name and tool keywords. Declare the phone apps
   in `[[apps]]` and order them in `[phone]`.
3. Give each contact and thread a stable ID in `cast.toml`. Map the names
   the writer uses. Put interface wording in `lexicon.toml`. Keep cue
   mappings in `sounds.toml` when the title needs them.
4. Replace the starter episode in the **new** folder with the approved script.
   For the demo the manifest points at `seasons/s1/e1.txt`. Keep private
   notes out of assets. Record media rights in `assets/LICENSES.md`.
5. Check and compile, then build the hub variant with the default full catalog.

```sh
studioc check demo-two
studioc compile demo-two
studioc doctor demo-two
./gradlew :app:assembleDebug
```

The debug catalog discovers folders containing a manifest. The release
catalog needs an explicit selection. Check the title in the library, play
to a save, switch titles, then return. Confirm each resumes its own progress.
The demo uses title data alone. A new phone capability has a separate
[app](add-an-app.md) or [tool](add-a-surface.md) guide.

**Skipped-step check.** Leaving out `cast.toml` made `studioc check` exit 1
with `PARSE_TOML`. Restore that file before chasing errors in dialogue.
