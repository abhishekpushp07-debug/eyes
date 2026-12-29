# Unsaved group member

P29.05 is an isolated chat draft. Use `fromCast` with the validated P29.03 player and tapped member, the current P29.04 identity and the directory built from the same cast. The written mask must resolve to that member's exact ID before applying title formatting. An authored alias can select the member. Only the full mask identifies a number. The host supplies the marker including spacing, groups in common and any revealed profile fields. The older `fromGroup` entry point still supports prevalidated, preformatted values.

Use one `UnsavedContact.Host` per contact surface. On the UI thread, bind the page, active app ID, source group ID, full ThreadDef table and a function reading the current visible row IDs across messengers. Rebind when the page, cast, group, episode or declarations change and clear on disposal. Supply null while rows are unavailable. A captured set cannot report rewinds.

The binding checks source membership and unique IDs, then retains only direct candidates hosted by the source app. A CHAT, SMS or UNKNOWN_NUMBER thread must have the member as its sole distinct peer after excluding the player. Each tap reads fresh rows. Missing or ambiguous matches return one localized line. Call delegates the peer ID to the episode-scoped unwritten-call handler. A superseded binding or unavailable source group yields no action. The older Message entry point expects rows and declarations already scoped by its caller.

The JVM tests use synthetic contacts and P29.06 ThreadBirth rows across two messengers before a private arrival, after it and after rewind. They also check restore. Only the test sees the engine's internal type. The live subscription, title loader, phone profile, call handler, episode evidence and both Android screenshots remain open.

## Reproduce from the repository root

Use JDK 21. Set LIB to the absolute directory of the Kotlin 2.5.0 embeddable compiler and runtime jars, JUnit 4.13.2 and Hamcrest Core 1.3. Set SERIAL to the absolute path to the existing kotlinx-serialization-core-jvm-1.10.0.jar.

Run `LIB="$LIB" SERIAL="$SERIAL" bash proposals/book2/F/P29.05/check.sh`. This compiles the three proposal dependencies alongside P29.05, using the pinned thread declarations and the P29.04 extraction of Contact, TypingProfile and ContactKind. It does not test generated serializers or module integration.
