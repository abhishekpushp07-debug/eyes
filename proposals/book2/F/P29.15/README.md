# Names at reveal time

Use `Naming.start` with a validated cast and fold only revealed events in order. The event kind is `contact.named`. Supply the exact masked `number`, the new `name` and optional `saved` as "true" or "false". Missing saved preserves the current value. Keep the returned stamp on each message and notice at arrival. Read the current stamp for headers, lists and group members. Search receives visible private threads only.

From the checkout root use JDK 21, LIB as in P29.04 and SERIAL pointing at kotlinx-serialization-core-jvm 1.13.0. Run `bash proposals/book2/F/P29.15/check.sh`. Tests reuse the P29.04 model, with ContactKind, SysEvent and frozenMap extracted without wire machinery. Tests live in engine so script model does not depend on engine.

Title pattern decoding, durable replay, UI wiring and the mini scenario are pending.

For a digits-only search, spaces and hyphens inside the displayed number are optional.
Masks still separate runs of digits. The event lookup always requires the exact number.
The host extracts Contact.id, name and aliases from Cast.kt for NumberDirectory.fromCast.

Call searchDirect with the current revealed ThreadDef rows and the validated
player ID. This adapter ignores group, app and archive rows even when only one
peer is present. Duplicate IDs and ambiguous peers are omitted. It never
searches authored headings. Use the map overload only with resolved private
peers. The same command extracts ThreadDef and ThreadKind from Threads.kt and
uses frozenList for the synthetic search cases.

For a settled inbox use searchInbox with the P29.06 ThreadBirth snapshot and a
current, player-visible ThreadDef lookup at the same cursor. Return null for
a withdrawn or ambiguous route. On rewind restore Naming and membership from
the same prefix. The search uses destination order and never the source group.
The host command above also reads P29.06 ThreadBirth.kt.

For a new live prefix start RevealedInbox with the initial Naming. Pass each
accepted reveal, its resolved destination definition (null withdraws that
destination), and any simultaneous naming event to advance. Threadless events
take a null destination and preserve membership. A null result rejects the
whole step, including duplicate delivery. Keep the previous snapshot on
rejection or rewind. The caller supplies current visibility at each destination
update. For restore or rewind, supply
only the settled prefix to RevealedInbox.resume with the original cast naming.
A Step pairs each reveal with its then-visible destination and optional event.
The prefix may contain negative seeds and arrive grouped by thread. Duplicate
positions and mismatched destinations reject the entire restore. Mounted
delivery, Find acknowledgement and mini validation remain open.

Use directStamp(thread, player) on the current RevealedInbox for a direct
header or list row. Keep its immutable result on a notice at delivery.
To reproduce the peer switch, run the command above. NamingTest reuses one
thread for two numbered peers, replays reversed history and rewinds to the
first reveal. Only the current peer matches by name or masked digits.

For a person view retained across reveals call personStamp(thread, player,
contact) on the current snapshot with the original contact ID. A null result
means clear that view. The same test command covers a threadless rename,
replacement by a different masked peer, then removal. The old
notice retains its original mask. Phone lifecycle wiring remains pending.

To check shared names, run the same command with the Kotlin 2.5.0 test jars.
Two hosts carry three distinct chat IDs for two contacts named Blue. Rename the
first contact to Blue Sky. Live and restored search must still find three hits
for Blue, two for Sky and one for the second masked suffix. The old notice
keeps Blue. This exercises the inbox projection only. Host receipts, locale
changes and mounted navigation still require their own checks.
