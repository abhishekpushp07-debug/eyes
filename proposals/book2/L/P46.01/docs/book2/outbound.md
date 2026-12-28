# Proposed outbound list

Deny every unlisted kind. The first three rows depend on P44.01 and P45.19.
The last five apply to studio services. No connection or deployment is enabled by this proposal.

| Kind | What | Where | When | Why | Permission |
| --- | --- | --- | --- | --- | --- |
| CloudSave | Save snapshot | Platform saved games | Signed in at a save sync | Restore progress | Cloud save opt-in |
| AchievementUnlock | Earned achievement ID | Platform games | Signed in at hub or title page | Record an achievement | Games sign-in with reporting disclosed |
| Purchase | Product ID only | Store billing | One Buy press | Open the store sheet | That Buy press |
| UsageBatch | Episode events, ordinals, buckets, app and title versions, language, day, batch reference | Studio collector | Idle and online, at least five minutes between attempts | Understand play and difficulty | Adult usage grant |
| CrashReport | Scrubbed crash fields and report reference | Studio collector | Next start, up to five per day | Diagnose failures | Diagnostics granted at incident and send |
| DeletionRequest | References for previously sent objects | Studio collector | On request or next online opportunity | Remove raw objects | Explicit delete request |
| ConfigurationFetch | Fixed path | Studio configuration host | At most daily | Apply verified restrictions | No purpose grant for path only under architecture §4.5 |
| StatisticsFetch | Completed episode path | Studio statistics host | Title page, at most daily per episode | Show shared choices | Usage granted and title enabled |

Store account queries for ownership use the store's account context. Detail queries name products.
Neither query attaches progress, choices, device data or settings. They grant no permission to buy.
Studio HTTP requests would also expose the app version as the user agent under P46.07.
P46.07 and the outbound gate must keep configuration requests free of player data.
