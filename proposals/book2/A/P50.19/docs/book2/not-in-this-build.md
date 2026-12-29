# What is unavailable in this build

This is a proposed checklist for the beta. Each line describes a synthetic walk from Home and the screen it expects. No beta screen, translation, picture or voice has been approved here. The method names belong to `studio.app.NotInBuildTest`.

| Unavailable item | Walk from Home | Expected screen in the example | Test |
| --- | --- | --- | --- |
| Episodes after six | My game → Episodes | Episode 6 is selectable. Episodes 7 and 8 each say they are not out yet. Repeat via Mon jeu → Épisodes for the French wording. | `laterEpisodes` |
| A second download channel | My game → Downloads | “Get episodes here.” with only “Download episode 6” | `oneChannel` |
| A separate server check of purchases | My game → Purchases | “Your store keeps your purchases.” with only “Restore purchases” | `storeOnly` |
| Incomplete or unreviewed languages | Settings → Language | “Language” offers only English and Français in this sample. Three languages missing one or both checks stay hidden. | `reviewedLanguages` |
| Final picture where a sketch is allowed | Play → Picture | “Sketch” with the named sample. Without an exact name match, only “Picture description” appears. | `pictureByName` |
| Final voice where a sample is allowed | Play → Recording | “Sample voice” with the named sample. Without an exact name match, only “Written version” appears. | `voiceByName` |
| 3D objects | Play → Examine | “Front view” shows a 2D image only. | `flatObject` |
| Friends | Settings → Profile | “Your profile” with no friend list or invitation | `localProfile` |
| Leaderboards | Settings → Achievements | “Your achievements” with no rankings | `personalAchievements` |
| Sharing game progress | My game → Progress | “Saved on this phone.” with no sharing action | `privateProgress` |
| A desk on large screens, planned for Phase 79 | Play → Examine, expand to 1024 dp, return to 360 dp | One phone stands alone in the wide window. “Front view” and the 2D image persist. | `phoneOnly` |

Each walk compares all the text, buttons and their availability, media names and panes at entry and again after 30 seconds on a simulated clock. Neither observation permits a loading indicator. Back must restore each prior menu. A separate optional tester feedback action is outside the progress screen.

The real interface still needs the same walks using the released catalogue, reviewed words and independent owner decisions for each placeholder. The example names grant no permission. A screen alone cannot establish which services ran. Delivery and purchase checks also need independent service observations.
