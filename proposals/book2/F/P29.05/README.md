# Unsaved group member

P29.05 is an isolated chat draft. Use `fromCast` with the validated P29.03 player and tapped member, the current P29.04 identity and the directory built from the same cast. The written mask must resolve to that member's exact ID before applying title formatting. An authored alias can select the member. Only the full mask identifies a number. The host supplies the marker including spacing, groups in common and any revealed profile fields. The older `fromGroup` entry point still supports prevalidated, preformatted values.

On each Message tap, pass this messenger's declared threads and currently visible row IDs. A CHAT, SMS or UNKNOWN_NUMBER thread can open only if the member is its sole distinct peer after excluding the player. A GROUP stays a group even with one peer. Missing or ambiguous matches return one localized line. Call delegates the peer ID to the host's episode-scoped unwritten-call handler.

The JVM test uses synthetic contacts and P29.06 ThreadBirth rows before a private arrival, after it, after restoring it and after rewinding past it. Only the test sees the engine's internal type. The host row subscription, title loader, phone profile, call handler, episode evidence and both Android screenshots remain open.

## Reproduce from the repository root

Use JDK 21. Set LIB to the absolute directory of the Kotlin 2.5.0 embeddable compiler and runtime jars, JUnit 4.13.2 and Hamcrest Core 1.3. Set SERIAL to the absolute path to the existing kotlinx-serialization-core-jvm-1.10.0.jar.

Run `LIB="$LIB" SERIAL="$SERIAL" bash proposals/book2/F/P29.05/check.sh`. This compiles the three proposal dependencies alongside P29.05, using the P29.04 extraction of Contact, TypingProfile and ContactKind. It does not test generated serializers or module integration.
