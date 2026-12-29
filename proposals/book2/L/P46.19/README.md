# P46.19 · Cached release dates and version floors

Run from L's proposal directory with JDK 21. Set D to D22 P39.02, J to J34 proposals/book2/J
and JARS to the existing Kotlin 2.5.0, coroutines 1.11.0, JUnit 4.13.2 and Hamcrest 1.3 jars.
Use absolute paths.

```bash
bash P46.19/check.sh
```

The check compiles one isolated module with warnings as errors. It runs seven
AccessConfigTest methods alongside AccessPolicyTest, AccessDeliveryTest, PrefetchPolicyTest
and the standalone AccessPassTest. All fixtures are synthetic.

Bind one AccessConfig to a profile, season, save and build catalogue. Replace it on change.
Pass P46.18 RemoteConfig.current directly. The reader takes one cached value and one UTC
millisecond tick per valid request. It has no refresh, transport or store capability.
On the writer, capture Progress from that binding's authorized completion and current play.
Reject another binding's snapshot. Retire old callbacks and refresh all facts before entry.

The local catalogue maps exact versioned units to approved episode keys and optional title
dates. Supply an entry for undated episodes too. Use P43.07's aggregated, verified delivery
facts with released representing local build eligibility and appTooOld representing a hard
compatibility stop. Missing or ineligible units stay closed after the later date passes.
Only the configurable version floor exempts a started or finished chapter. A replacement
file for the same title and chapter keeps that exemption. Selection, ownership, verification
and cadence checks still apply.

J34 P43.07 declares a singleton NotReleased. This isolated adapter turns it into
AccessConfig.NotReleased with an optional date. The title page can pass its device date
formatter to displayDate and omit the field on null. Joint migration of the shared answer
and exhaustive consumers including J34 P43.11 DeliveryRow and P45.07 NeedsPass remains open.
P45.11 RevokePolicy currently calls the older policy directly. Its finish exception still
needs to share these configured facts. Keep production catalogue, writer, cache, transport,
clock, Android display, module checks and all owner and integration gates unverified.
