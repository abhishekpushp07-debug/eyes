# P46.19 · Cached release dates and version floors

Run from L's proposal directory with JDK 21. Set D to D44 P39.02, J to J50 proposals/book2/J
and JARS to the existing Kotlin 2.5.0, coroutines 1.11.0, JUnit 4.13.2 and Hamcrest 1.3 jars.
Use absolute paths.

```bash
bash P46.19/check.sh
```

The check compiles one isolated module with warnings as errors. It runs nine
AccessConfigTest methods alongside AccessPolicyTest, AccessDeliveryTest, PrefetchPolicyTest
and the standalone AccessPassTest and RevokePolicyTest. All fixtures are synthetic.

To reproduce the restored-cache case, save a signed synthetic document with minimum
version 4, release tick 12 for sample, video off and sampling 0.25. Reopen under the
same ephemeral pin and the same episode registry. Raise the build minimum from 1 to
3 and its earliest release from 7 to 11. Lower the sampling ceiling from 0.5 to 0.1.
The ceiling binds. A fresh response with those bytes fails. The restored snapshot
keeps version 4, release 12 and video off. A signed unknown release uses defaults.

On version 3, resume or replay the first episode. Both are Ready. Starting the next
one needs an update even at tick 12. On version 4 the second episode waits until
tick 12 and still requires build eligibility. The test uses a disposable in-memory
key and never writes the key or changes the production registry.

Bind one AccessConfig to a profile, season, save and build catalogue. Replace it on change.
Pass P46.18 RemoteConfig.current directly. The reader takes one cached value and one UTC
millisecond tick per valid request. It has no refresh, transport or store capability.
On the writer, capture Progress from that binding's authorized completion and the exact
P45.11 InProgress instance. After committing a removal, also pass the resulting RevokePolicy
and read ownership from the new file. Never reconstruct a play from a unit to authorize a
finish. Retire the play before replacing the save, pack or profile and on completion.
Reject another binding's snapshot. Retire old callbacks and refresh all facts before entry.

The local catalogue maps exact versioned units to approved episode keys and optional title
dates. Supply an entry for undated episodes too. Use P43.07's aggregated, verified delivery
facts with released representing local build eligibility and appTooOld representing a hard
compatibility stop. Missing or ineligible units stay closed after the later date passes.
Only the configurable version floor exempts a started or finished chapter. A replacement
file for the same title and chapter keeps that exemption. Selection, ownership, verification
and cadence checks still apply.

The revocation test starts chapter two at tick 11 with a pass, removes it from a
temporary entitlement file and applies the restored cache. The signed delay still
holds until tick 12. On version 3 only the original installed play can then finish.
The policy cannot open a missing unit, a second play or a replay. The next chapter
requires an update on version 3 and a pass on version 4. A delayed read of the old
progress after retirement loses both the finish permission and the floor exemption.

J50 P43.07 declares a singleton NotReleased. This isolated adapter turns it into
AccessConfig.NotReleased with an optional date. The title page can pass its device date
formatter to displayDate and omit the field on null. Joint migration of the shared answer
and exhaustive consumers including J50 P43.11 DeliveryRow and P45.07 NeedsPass remains open.
The service proposal passes the same configured facts through P45.11. App wiring, durable
permission after process death, production catalogue, writer, cache, transport, clock,
Android display, module checks and all owner and integration gates remain unverified.
