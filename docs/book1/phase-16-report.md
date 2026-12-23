# Phase 16 verification status

The episode list comparison is blocked on the real director, view selectors, compiled title and registered chat
routes. The comparator checks thread order, preview category, grapheme length and unread count without printing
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
