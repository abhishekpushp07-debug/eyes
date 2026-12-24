# Phase 16 verification status

The episode list comparison still needs registered chat routes and the integrated episode host. The comparator checks thread order, preview category, grapheme length and unread count without printing
private values.

| Check | Result |
| --- | --- |
| First group, second group and ending | 0 of 3 real checkpoints run |
| Component checks | 32 chat, six engine, eight compiler and three model tests passed in isolation |
| Synthetic previews | 15 local renders matched on repeat, including a 360 dp layout with 1.5× text |
| List isolation | 40 composed rows. One reveal changed one row. A reveal plus reorder changed one row. |
| Typing | 100 changes each recomposed one preview line, with 0 whole-row updates |
| Header | 50 message-count changes, 0 extra header reads or avatar compositions |
| Production goldens | 0 approved |
| Production gate | The clean clone passed 749 tasks at the initial checkpoint. Episode checks remain blocked. |

The private title data has supplied no verified info-page checkpoint here. Missing descriptions are omitted.
No membership, removal time or creator is inferred to fill a gap. There is no invented story content for the
owner to approve. Compare the authored labels and timestamps against the local pack before accepting the page.

## P06 compiler integration

Once P06.07 became available, the compiler and reader passed six seed binding
tests, seven info binding tests, three mini-pack emitter tests and three reader
tests. The archive and three older messages appear once in the shared title pack.
The emitter rejects unknown seed threads before replacing output. Empty optional
fields are omitted when encoding legacy-shaped V1 values. Nested info targets
require valid rows. These checks resolve P16.06. P16.10 still requires the
private Episode 1 binding and reveal checks described in its blocker.

## P07 engine integration

The combined run passed 21 engine tests and 12 compiler tests. The default
and carried world cases now check both the original empty-history condition
and the actual mini archive. Seed rows have negative sequence numbers, never
add unread counts and cannot create a presence signal. The same title history
is available to proof resolution and emission. P16.07 and P16.09 are resolved.

A separate private Episode 1 trial verified five row targets, five dates and
two removal clocks using a proposed cast extension. It leaves the page hidden.
It supplies no production reveal point or choice bindings. P16.10 remains open.

Two further engine checks rebuild membership from the revealed prefix.
An unrevealed removal cannot leak into a rewind. Before the first story clock,
membership changes are visible without fabricating dates.

## P08 integration

A shared anchor search keeps sender policy distinct between UI search and
proof responses. Four seed and proof checks passed. Three additional tests
verified hidden, absent and visible info targets through typed input, nested
selections, legacy numeric journals and ordinary phone actions. The VM
provides an upper bound. A screen still needs its displayed reveal boundary.
The real page still lacks a reviewed cast mapping and reveal point.

The message link helper now checks the captured episode and requires an
exact visible row for a held bookmark. Two route checks passed. A private
two-episode probe found that an unqualified positive sequence in the
inventory can still match a different message after carry. The saved history
owner must retain the originating episode. Negative archive rows remain
stable for the loaded title.

## P09 integration

P16.02 is resolved. The selector matched the first 20 mini reveals and a single typing change. Rewinds and a value-equal replay are isolated by playback and source identity. Chat registration and approved episode frames remain open.

## P11 integration

The earlier hidden P16.10 candidate is superseded. The private Episode 1 binding passed compilation, pack reading and all 24 choice prefixes up to the evidence drop. Twelve paths reached it at the earlier sequence and twelve after a retry. The selector checks the displayed grant and revealed membership before exposing any rows. Eight engine and five group projection and UI tests passed. Three private list observations contained 6, 7 and 16 rows. The independent accepted journal and world hash match. The first group has no explicit creation event in this edition. Six viewport profiles included 174 accessible rows. The header handled fifty live messages without an extra header composition. References and installed routing remain open.

Anonymous thread or contact metadata now suppresses the preview sender and avatar. Both visible and former group members use a typed contact lookup before labels are built. Mounted trials covered anonymous direct conversations, group rosters, shared typing and notices. Public implementation tests use synthetic identities.

## Additional verification after P12.25

The first integrated return from a notification lost the saved scroll offset. The list now waits for the resumed selector to publish before its first measurement. A new regression retained the first key and eight-pixel offset. A real session walk preserved an eight-pixel offset at insertion. Shade selection, conversation and Back restored the pre-shade key and offset. It selected the first unread item and returned home with an empty journal.

The active mark changed at 300 ms, with another thread left unread. The compiler fixture contained six thread kinds. Installation, process persistence and accessibility focus still require their owners.
