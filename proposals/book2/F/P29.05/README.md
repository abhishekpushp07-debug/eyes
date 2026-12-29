# Unsaved group member

P29.05 is an isolated chat draft. Use `fromCast` with the validated P29.03 player and tapped member, the current P29.04 identity and the directory built from the same cast. The written mask must resolve to that member's exact ID before applying title formatting. An authored alias can select the member. Only the full mask identifies a number. The host supplies the marker including spacing, groups in common and any revealed profile fields. The older `fromGroup` entry point still supports prevalidated, preformatted values.

Use one `UnsavedContact.Host` per contact surface. Pass `bindMember` the current member row's `InfoLine.bookmark` from `GroupProjection`, its group and messenger IDs, the page and the full thread table. Use only the current-members section. Preserve evidence selection and long-press behavior. A missing bookmark, mismatched cast ID or invalid source declaration revokes any previous binding.

Read a fresh `GroupRows` on each Message or Call tap on the UI thread. Pair `Selectors.groupInfo(group)` and `Selectors.threadRows` from the same revealed state. Supply null if either is unavailable or their consistency is uncertain. The two flows do not themselves certify a shared revision. A host that combines the most recent emissions without a consistency check can mix states during rewind. Rebind on group, page, episode, identity or declaration changes and call `clear()` on disposal.

Both actions require the current member in `VisibleInfo.members` and a visible group row. This allows a later join and excludes a removed peer even when the initial roster still names them. A duplicate, undeclared or kind-mismatched row suppresses actions. Only one visible CHAT, SMS or UNKNOWN_NUMBER in the group's messenger with exactly that peer apart from the player can open. No match or multiple matches produce one lexicon line. Call delegates to the episode's unwritten-call handler. Older `bind` callers supply visible IDs and rely on static membership. The older Message entry point expects pre-scoped rows and declarations.

The JVM checks use synthetic contacts, real `InfoPage.reveal` membership transitions, pinned `ThreadRow` values and P29.06 ThreadBirth rows across two messengers. Only tests see the engine's internal ThreadBirth type. Mounting the member click, collecting consistent session state, title loading, profile rendering, live call routing, episode evidence and both Android screenshots remain open.

## Reproduce from the repository root

Use JDK 21. Set LIB to the absolute directory of the Kotlin 2.5.0 embeddable compiler and runtime jars, JUnit 4.13.2 and Hamcrest Core 1.3. Set SERIAL to the absolute path to the existing kotlinx-serialization-core-jvm-1.10.0.jar.

Run `LIB="$LIB" SERIAL="$SERIAL" bash proposals/book2/F/P29.05/check.sh`. The check compiles P29.03, P29.04 and P29.06 sources with the draft and pinned model. It extracts contact and thread declarations, ClaimId, Receipt, ThreadRow and the chat InfoTarget from their original files. It excludes Compose, the session implementation, generated serializers and module integration.
