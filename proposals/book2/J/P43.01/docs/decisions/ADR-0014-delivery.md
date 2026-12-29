# ADR-0014 · Episode delivery

**Proposed.** P42.25 GO, P10.21, P03.18, P26.03 and the Book 2 entry checks remain prerequisites. No new dependency is authorized here.

Use Play Asset Delivery for the first channel. Google Play handles transfer, resumption and transport integrity without a studio server or an app network permission for the transfer. Keep the Google Play library in `:services:play`. The app coordinates work off the story path through `PackDelivery` in pure Kotlin `:services:core`. The engine reads local content through its existing `PackSource`. Installed episodes must play offline without waiting for a service.

The first episode's entire unit ships in the base. Other units are on demand. A unit is available only after every required file for the selected title version passes local verification against its manifest. Preserve the existing pack reader, engine API check and title version rules. Partial files and receipts grant no access. A verified download cannot mark a chapter complete. Only recorded completion of the preceding chapter of that title unlocks the next one.

A foreground request takes priority. Schedule at most one file globally. Entering an available chapter can stage its immediate successor. After finish or return between chapters, check recorded completion again. Recheck room and network before dispatch. Default to unmetered prefetch. One-time mobile approval covers only the requested file. The owner may choose a different durable default.

## Constraints

- [Google Play Console size limits](https://support.google.com/googleplay/android-developer/answer/9859372?hl=en) allow at most 100 asset packs per bundle and 1.5 GB compressed download per individual pack. The proposed compiler additionally limits the build to 100 units including base units and 60 MB per unit. Count units independently of chapter count.
- [Android Developers on asset updates](https://developer.android.com/guide/playcore/asset-delivery#asset-updates) explains how app updates invalidate downloaded packs before patching. A pack travels with the app version. Publishing a new episode through this channel requires an app update. Resolve the current location again and verify the new version before exposing it.

Defer a studio-hosted channel to Book 3. It could distribute episodes independently of app updates, but the studio would need its own delivery infrastructure and signed manifests before trusting independently distributed content. No second channel or server is included here.
