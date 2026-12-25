FAULTS: 12

Checked at `1a2d73ae` (`studio/b-08-13`) and `6f8bc3c3` (`studio/e-23-24`); lines are those of the second. Where nothing is said, both branches have the fault. "Run" means: the real `RootHost`, `SessionHolder`, `TitleBoot`, `HubController`, `Loader`, `CrashGuard`, `SettingsStore`, `AssetPackSource` and `Links`, compiled here with small stand-ins for Android and Compose, on the real packs, in virtual time. "Read" means: followed in the code, not run. The letter behind each pocket is its tier.

## P13.20 [S] · app/src/main/kotlin/studio/app/RootHost.kt:140, 156 and RootScreen.kt:118
What is wrong: in the edition with one title only Episode 1 can be played. The next episode begins only through `play`, and only the library of the other edition calls `play`. In the solo edition the button "continue" at the end of the episode closes the app, and the next start opens the finished episode again, for ever.
Seen by: run with `SOLO_TITLE` set and a save with Episode 1 finished: four starts, four times "episode 1, EPISODE_ENDED", and "continue" closes the app each time. The same save in the library edition: Episode 2 at once. `SoloRootTest` looks only at the first state. On `b-08-13` nothing starts a next episode yet; the way came with Session C and passed the solo edition by.
Smallest repair: when a next episode exists, "continue" in the solo edition leaves with `host.exit { host.play(soloTitle) }` in place of `finish()`. Tried: Episode 2 plays. A test: a solo start on a save with Episode 1 finished must reach Episode 2.

## P15.07 [U], P13.06 [U] · engine/src/main/kotlin/studio/engine/session/Restore.kt:60
What is wrong: who puts his phone away at the end of an episode comes back to a dead phone. While the app lives, the ending stands there with its last line and "continue". When Android has ended the process meanwhile (the next day it nearly always has), the title comes back without the ending: an empty lock screen, behind it a phone on which nothing happens any more, and no word that the episode is over. Only Back leads on. In the solo edition Back closes the app.
Seen by: run through `RootHost` at the end of Episode 1 of mini: alive "ending there", after Home and back "there", after the end of the process "none", locked, no notice, no question. A finished episode is restored with `DirectorSnapshot(ended = true)`, and `SessionEnding.kt` shows the ending only when `director.ending` is set (read). Only `e-23-24` has this screen.
Smallest repair: restore the ending from the last `Op.Lock` with `endsEpisode` of the pack. Tried (one line): the ending is there after the restart; 420 engine tests green, red only the two that were red before (`ApplyTest`, `InteractionViewTest`).

## P13.01 [U], P13.18 [S] · app/src/main/AndroidManifest.xml:19 and StudioActivity.kt:27
What is wrong: a second copy of the app can lie on top of the first, and then the story says "This story is already open. Close it before trying again." for ever. The activity has no `launchMode` and no `onNewIntent`. On Android 8 to 13 this is the first evening: install, press "Open", play, press Home, tap the icon. Android starts a second activity there, because the installer's intent names the package and the launcher's does not. The first one, stopped below, still holds the save. On every version the same comes from an internal link while a story is open, which is what P13.18 is built for. Only Back helps, and nobody says so. In the solo edition the sentence fills the whole screen.
Seen by: run: two `RootHost` on one graph, the first stopped with a story open: the second shows "Continue", and four of four tries end in that sentence. The rule of Android: its own source, `ActivityStarter.java` ("different intent ... new instance on top") and `isSameIntentFilter` in `TaskRecord.java` or `Task.java` of Android 8 to 13, each looked up; Android 14 corrects it. The app itself was not started.
Smallest repair: `android:launchMode="singleTop"` (there is only one activity) and `onNewIntent`, which hands the link to the running host. One line in `ManifestTest`.

## P13.15 [S] · app/src/main/kotlin/studio/app/Recovery.kt:43 and RootHost.kt:85
What is wrong: after one crash the app says "The app closed unexpectedly" at every start, also when nothing has crashed since. The record is deleted only when the player goes back to the library or closes the activity. Most people press Home, and Android ends the process later. So the next start does not return to the story but to the library with a false message, every time. After two quick crashes safe mode stays on in the same way: no effects, no 3D, for weeks.
Seen by: run: two crashes, then "Continue", play, Home, end of the process, four days in a row: four times the message, four times effects off, four times the library although the saved title was handed over. `RecoveryTest` looks only at a second start of the activity in the same process.
Smallest repair: a record is shown once. `load` marks it as seen and keeps only the count and the time for the next crash; safe mode ends with the first start after it that lives longer than a minute.

## P13.12 [S] · ui/hub/src/main/kotlin/studio/ui/hub/SettingsScreen.kt:168 and app/src/main/kotlin/studio/app/PlayPhone.kt:71
What is wrong: three things. (1) From inside a story there is no way to the settings. The order asks for it, and `b-08-13` has the button; on `e-23-24` the only caller of the screen is a placeholder that hides its button while it says "opening", and it always says that. Text size, sound, pace and auto-send can be changed only after leaving the story. (2) "Quality" (auto, low, high) does nothing on either branch: it is saved and shown, and no file reads it. (3) The solo edition has no settings at all: no way to turn the sound off or the text larger.
Seen by: search of all main files for `settingsVisible` and for `quality`; read.
Smallest repair: one entry in the shade or on the home screen of the phone. `quality` goes where `forcedTier` goes already (`PhoneFeedback.kt`, `currentTier`), or the row is taken out. The settings screen needs a module of its own that both editions use.

## P13.16 [S] · app/src/main/kotlin/studio/app/WindowPolicy.kt:10
What is wrong: a phone that is held sideways when the app starts stays sideways. The rule asks whether the window is 600 dp wide, and every phone is, when it lies on its side. Then nothing locks it upright, and the story phone becomes a column of 231 dp in the middle of the screen. The order says: phones are portrait. The same after split screen in landscape.
Seen by: run: 915 x 412 and 640 x 360 give "free", 412 x 915 gives "portrait"; the 231 dp are calculated from `phoneBounds`. `WindowPolicyTest` knows only the upright phone and the open Fold.
Smallest repair: `smallestScreenWidthDp` in place of `screenWidthDp`. Tried: phones upright in both positions, Fold and split screen free. These two sizes into the test.

## P13.06 [U] · app/src/main/AndroidManifest.xml, app/src/main/kotlin/studio/app/RootScreen.kt:94
What is wrong: "predictive back shows the hub behind the phone as the gesture progresses" does not happen on Android 14 and 15. There an app must ask for it in the manifest, and this one does not; only from Android 16 on it is on by itself. The page simply closes. The same for every sheet and every page of the phone that follows the finger.
Seen by: read; search for `enableOnBackInvokedCallback`: nowhere. Android's source: `ParsingPackageUtils.java` takes `false` when the line is missing on 15, and `targetSdk` above 35 on 16.
Smallest repair: `android:enableOnBackInvokedCallback="true"` on the application.

## P13.14 [S], P10.23 [S] · engine/src/main/kotlin/studio/engine/session/PackSource.kt:35
What is wrong: one title that cannot be read takes the whole library away: "Your library couldn't open", and "Try again" changes nothing. The good stories cannot be played either. So the card "This story needs a newer version of the app" can never come for a title: such a title already stops the library, before anybody can tap it. `TitleBootTest` reaches the card with a reader of its own that leaves out this check.
Seen by: run with the real `AssetPackSource` over real folders: one changed byte in one title, a title that asks for engine 2, and an empty folder of a broken download: each time no title at all, also after "Try again". Today all titles come with the app, so this waits for the first download or a damaged file.
Smallest repair: the catalog leaves out what it cannot read, or shows it as a card with its reason and its one action; an error only when nothing can be read.

## P13.09 [S] · ui/hub/src/main/kotlin/studio/ui/hub/HubController.kt:78
What is wrong: when "Restart episode" or "Reset all progress" cannot be done, the player reads "Your library couldn't open." Nothing is wrong with the library, and he is not told that his episode was not restarted. After "Try again" everything looks as before.
Seen by: run: restart with a full disk, and a reset that cannot delete: the state is `Error` both times.
Smallest repair: load the shelf in any case and hand out the refusal once, as one line: "The episode couldn't be restarted. Nothing was changed."

## P13.11, P13.12, P13.15, P13.18 [S] · tests that stay green
What is wrong: five things these orders ask for can be broken while every test stays green. The code is right today.
- `SessionHolder.kt:123`: a story is closed without `Close`. Then an answer given just before Back is lost: 40 of 40 visits, with the line 0 of 40. `SessionHolderTest` asks only whether a save with the right title exists; the order says "flushes its save first".
- `SessionHolder.kt:41`: the story runs on when the app goes into the background while it opens. No test does that.
- `RootHost.kt:139`: the link is ignored. `LinksTest` tests a helper that says where a link would lead; nobody opens the app with one.
- `RootHost.kt:85`: after a crash the story opens again by itself. No test starts the app with a record, none names the message or its two buttons.
- `HubBridge.kt:91-104`: the volume of the voices is written from the atmosphere, auto-send is never saved. No test writes a setting through the screen's own way.
Seen by: one break after the other against the 29 tests of the shell that run here, and a search of the tests that need Android: none touches these places.
Smallest repair: an answer, then Back, then the number of inputs in the save; a stop during the boot; three starts through `RootHost` (a link, an unknown link, a crash record); one round trip `Settings` to `HubSettings` and back with twelve different values.

## P13.06 [U] · app/src/main/kotlin/studio/app/RootHost.kt:98
What is wrong: Back during the return into a story can leave an empty screen for good. If the library finishes loading in the moment in which the exit is still running, it is never created (`if (!exiting)`), and nothing draws it later. Back once more ends it.
Seen by: run: 1,500 random lives (open, double tap, back, home, kill, recreate, link, reset, play), 37,432 steps: six end like this, all with a slow disk (up to 400 ms for each access). Everything else in these lives was right: one reader at a time, nothing plays in the background, every kill comes back with what was shown, Back always leads out, Play always leads in. The same on both branches.
Smallest repair: create the library always. Tried: 1,500 lives, none.

## P13.10 [U], P10.12, P13.08, P13.12, P13.15, P13.24 [S] · small ones together
- `SessionHolder.kt:48`: when the next episode cannot be opened, the card offers "Try again", but the button opens the finished episode. When reading takes more than five seconds, the card says that there is too little space. Run, `e-23-24` only.
- `Settings.kt:62`: `.boolean` throws an exception that `decode` does not catch. One changed letter in `true` or `false` of `settings.json` ends the app at every start (52 of 666 damaged files), where the code promises to begin with fresh settings. Rare, but only deleting the app's data helps.
- `CrashGuard.kt:177`: in the release R8 gives the classes other names, so hardly a frame begins with `studio.`: the list of the ten frames stays almost empty, and the record is worthless where it is needed. Write the frames as they are, or keep all that are not Android's or Kotlin's. Read.
- `CrashGuard.kt:158`: safe mode needs two crashes less than a minute apart. A story that breaks 40 seconds after each start never gets there if the player waits two minutes in between. Three crashes, run: never. With 6 seconds in place of 60 the tests stay green.
- `HubScreen.kt:48`: nobody fills the place for the cover, and no later order names it. The library will show letters, also when a title brings a cover.
- `settings-*`: six rows (game sound, three volumes, vibration, intensity) have no line that explains them; the order asks for one on each, and on `b-08-13` every row has one.
- `hub-flow-page-1-*`: the page of the owner's own title has no paragraph and no age note, only a gap, because `titles/tareekh/title.toml` brings neither. The page should leave the empty line out; the two texts are the owner's.

Looked at: P13.02, 03, 06, 09, 10, 11, 12, 14, 15, 16, 18, 20, 23, in part 01, 07, 08, 17, 19, 21, 24, 25. Mounted: no file of `app`, `ui/hub` or `platform` is on the list; repair 39 holds, the way from a failure to its card, the fault screen and the two toasts is really shown. Failure, screen, way out: rows with a wrong sentence or no way out are entries 3, 4, 8, 9 and the first small one, and the known ones about saves (`phase-10.md`). All 36 pictures of hub, title page, settings and problems seen: none cut, nothing overlaps; measured inks from 9.5 up. There is none at 360 x 640, and none of the library above scale 1.0; the orders do not ask for them. Release: one exported activity, no permission, backup limited to saves and settings, no debug class on the way, no reflection that needs a rule; only the crash record depends on names.
Broken on purpose: 33 places, 13 seen, 20 not seen. Ten of the 20 are the entry about the tests and the fourth entry; the others change nothing (`Pause` writes by itself), are seen by a picture test that cannot run here, or belong to entry 9. In S pockets (P13.07, 09, 11, 12, 14, 15, 18, 20): 26 breaks, 10 seen.
Faults in S pockets: entries 1, 4, 5, 6, 8, 9, 10 and all but one of the small ones; entry 3 touches P13.18. In U pockets: 2, 3, 7, 11.
Not run here: everything on Android (entries 3 and 7 rest on Android's own source for its part, entry 5 on reading), Robolectric, the APK, R8, the phone numbers of P13.25; of the cold-start script only the syntax was checked.
