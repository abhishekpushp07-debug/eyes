# The keeper of the join (agent 2): where he stands, 31 December 2026, 02:50 UTC

**First line after the waking:** the run of round eighteen is through (02:00:28 to 02:44:56, all steps, no pause). It is red, so it is not joined. Go on in `/home/user/keeper-merge`, branch `keeper/round18` = 112ce77dd: the mends below, then only the red classes again, then guards, ktlintCheck and ledgerCheck.

**Landed:** round seventeen, c49890819, joined by the CTO as 0db6601ed (decision 176).

**Round eighteen is a trial:** branch `book3/round18-trial`, commit 112ce77dd, on test since 02:00:28 in `/home/user/keeper`. Nothing of it goes onto `book3/joined` before the CTO has looked.

| In it | Commit |
|---|---|
| S09, S15, S12, S01 | c182496a7, f39b5302c, f5273a629, 358ecd2a4 |
| S14, S04, S05 | d54726e0a, 726c0ab63, 1cbb6ef8b |
| S02 (0be7bda52 first, then its newest) | ef2eb3d08 |
| The builder's last fault of 161 | af3b1fd73 as 91e79dc99 |
| `shards.py` leaves its results where `ledgerCheck` looks, with a test | in the join |

**Steps of the run,** each with a line in `r18.txt` and a log `r18-<step>.log`: guards with all test sources and APK; StrandsTest alone; 20 Android modules whole (`r18-android.txt`, a line for each module and its reds below it); pure whole with titles; the convention module; ktlintCheck; ledgerCheck.

**Numbers on 112ce77dd:** guards, seams, API, all test sources, APK exit 0 · StrandsTest 11, 0 failed · Android 20 modules, 5,070 tests, 6 failed (`:app` 508/3, `:surfaces` 1,533/2, `:ui:kit` 78/1, the other seventeen 0) · pure 5,148 tests, 10 failed, 1 skipped · convention 135, 0 failed · ktlintCheck red in one file · ledgerCheck red.

**Red, by crew. The cause is read from the message only, nothing has been run again alone:**

| Whose | Test | What it says |
|---|---|---|
| keeper | WordKeysTest | my two days `aaj`, `kal` in P52Words count as keys without words: they need another place in the word files |
| keeper | IntakePageTest | the golden page after the clash of S01 and S04 was put together by hand: read the new page, then renew it |
| S14 | CueRouterTest, KitShotsTest (`kit-sounds`) | the new sound `ui.paper` |
| S14 | AbilitiesTest, PhaseOfTest, SilenceTest | the tool `statement`: other crews' lists do not have it, or have it otherwise |
| S14 | P70RoadsTest, TableTest (picture `table-window` night 1.5) | "No matches found."; picture changed |
| S03 | P61AuditTest.theStripAndTheFaces | two texts of the strip lie over each other at letters 1.5 |
| S02 | TableWordsTest, StoryFormsTest | `phones.phone.folders` has no `@Words`; the form of a date |
| S02 with S04 | MoveInTest | the new warning STORY_PHONE_UNSURE on a season that moves in |
| not known yet | HostileChaptersTest, EngineApiTest, ToolsTwoShotsTest (picture `cross-order` night 1.0) | find the commit first |
| S02 | ktlintCheck | HandOverVoiceTest.kt lines 97 and 183: my own ktlint did not find these, so `ktlintCheck` decides |

**ledgerCheck** names beside the reds above: missing results for P19.05 ZoomStateTest and P19.07 RegionsTest in `:apps:chat`, P23.08 SoundSettingsTest and SoundSettingsShotsTest in `:ui:hub`, P66.18 SettledTest in `:script:compiler`. From 320 missing results these five are left; look first whether the tests stand in another module.

**Expected, not a fault of a crew:** `ledgerCheck` names the twelve forms P63.26 to P63.39 "not in pockets.json" until `pockets.py` goes above 25 (the builder, after seventeen). Allowed red by name: ChannelSheetShotsTest in a whole run of `:surfaces` and ReplayerTest's speed limit beside another build, both only if green alone.

**Look twice at** the walks of S02 (ThreePhonesWalkTest, BackTomorrowTest): in SearchHand.kt, HeldPhone.kt, ConversationSearch.kt and LineAndButtonTest.kt the side of the trial stayed, not S02's.

**Then:** name each red test to its crew in one list to the CTO; a hash that breaks something goes back and the round goes on without it, or its small mend is run again alone; merge the newest `book3/joined`, guards once on that very commit, name the head. What came after 02:00 is round nineteen.
