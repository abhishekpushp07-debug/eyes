# Add a title to the library

Run these commands in the same shell from the repository root.

```sh
./gradlew :script:cli:installDist
export PATH="$PWD/script/cli/build/install/studioc/bin:$PATH"
```

Replace [demo-two](../../titles/demo-two/title.toml) with your own title ID.

1. Copy [the template](../../titles/_template/) to a **new** folder under
   `titles/`. For all build modes, start the ID with a lowercase letter.
   Use lowercase ASCII letters and digits with single hyphens between groups.
   Keep it unique, at most 48 characters and stable for saved games.
2. In `title.toml`, put the matching `id` before the first table. Set
   `name`, `version`, `engineApi` and `locale`. List seasons and episodes in
   reading order. Set `me` in `[vocab]` and keywords in `[vocab.tools]`.
   Declare the phone apps in `[[apps]]` and order them in `[phone]`.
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

Debug discovers manifests in `titles/` and `titles/_fixtures/`, skipping
`_template` by default. Release needs an explicit selection. Play to a save,
switch titles, then return. Check that each resumes separately. See the
[app](add-an-app.md) and [tool](add-a-surface.md) guides for new capabilities.

A practice title lives in `titles/_fixtures/<id>/`. The release check reads its folder name and its ID from there and
refuses a release that holds either as a folder of its assets, even if `studio.titles` asked for it. Any short ID will do.
Its cast and vocabulary forbid no words to other modules.

**Skipped-step check.** Leaving out `cast.toml` made `studioc check` exit 1
with `PARSE_TOML`. To repeat the check in an empty temporary directory, run
the following in the same shell. Expect the error at `cast.toml:1`.

```sh
probe=$(mktemp -d) &&
printf '%s\n' "id='desk'" "name='Desk'" version=1 engineApi=1 'seasons=[]' > "$probe/title.toml" &&
studioc check "$probe"
```
