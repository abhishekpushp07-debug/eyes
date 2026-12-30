# Proposed outbound list

Deny every unlisted kind. The first three rows depend on P44.01 and P45.19.
The last five apply to studio services. No connection or deployment is enabled by this proposal.

| Kind | What | Where | When | Why | Consent |
| --- | --- | --- | --- | --- | --- |
| CloudSave | Current save and its progress summary for one title | Player's own saved-games storage | At episode end or on leaving the app, if changed and at least one minute since the last upload | Recover progress on another phone | Signed in to the same profile with explicit cloud-save consent still on |
| AchievementUnlock | Platform ID of an earned achievement | Platform games service for that profile | At the title page or hub, outside the fiction | Record a completed milestone | Player has chosen to sign in to that games profile and remains signed in |
| Purchase | Product ID only | Store billing | One Buy press | Open the store sheet | That Buy press |
| UsageBatch | Episode events, ordinals, buckets, app and title versions, language, day, batch reference + User-Agent (app version only) | Studio collector | Idle and online, at least five minutes between attempts | Understand play and difficulty | Adult usage grant |
| CrashReport | Scrubbed crash fields and report reference + User-Agent (app version only) | Studio collector | Next start, up to five per day | Diagnose failures | Diagnostics granted at incident and send |
| DeletionRequest | References for previously sent objects + User-Agent (app version only) | Studio collector | On request or next online opportunity | Remove raw objects | Explicit delete request |
| ConfigurationFetch | Fixed path + User-Agent (app version only) | Studio configuration host | At most daily | Apply verified restrictions | Held for review of the path-only exception in §4.5 |
| StatisticsFetch | Completed episode path + User-Agent (app version only) | Studio statistics host | Title page, at most daily per episode | Show shared choices | Usage granted and title enabled, pending P46.11 path-only review |

Store account queries for ownership use the store's account context. Detail queries name products.
Neither query attaches progress, choices, device data or settings. They grant no permission to buy.

P46.07 adds the app version in the User-Agent header to all five studio requests, even without a body.
Architecture §4.5 exempts only the fixed configuration path. P46.11 also limits statistics to a path.
Keep both fetches disabled until the owner resolves the header question and the outbound gate verifies
the permitted fields and consent for each request. Configuration must carry no player data.
