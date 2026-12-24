# Phase 18 · Sending and live conversations

## Integrated review on 24 December

The installed conversation now uses the shell's current playback, the kit
palette and typography, and the director's revealed input. A held action
must still belong to the active host, version, thread and control. A reply
preview can be dismissed without sending anything.

The Compose review moved the travelling message's position queries to its
drawing layer. Outgoing rows retain placement coordinates and no longer
subscribe to global movement during every scroll. The gallery measures the
available width once and keys repeated album entries by sequence, page and
asset. The layout tests below measure composition counts. Device smoothness
still needs a release build on a phone.

### Sending and input validation

| Exercise | Result on the combined checkout |
| --- | --- |
| Seed 82, 500 attempted presses | The VM accepted 145 distinct versions and the journal contained exactly 145 sends. The fixture supplies 500 lines to keep the test running after each acceptance. |
| Repeated controls | Ten presses in 100 ms sent once. Two concurrent options produced one choice. Ten invocations of the mounted send control issued one cue and advanced to the next line once. |
| Composer | One initial composition and no additional compositions during 30 unrelated updates. Changing the selector refreshed the field. |
| Bottom area | Two compositions, one field and one tray. The viewport lost 158 px. The visible anchor stayed at index 50 with a 13 px offset through three checks. |
| Active time | Paused and disabled timers emitted no idle indication. A fresh input starts its own 20 and 60 second deadlines. |

### Reviewed images

A second worker inspected all 52 reference images from the joined chat and
kit modules. The 24 full conversation views include ten states in both
themes and four small-screen views at 1.3× type. There are also ten composer
views, three reply trays, four disappearing drafts, four flight samples and
seven views of notices, groups and message details. No image was blank and
no two images had identical pixels.

### Scope of the episode check

The opening exchange at script line 97 ends before the first proof. The
40th input lies later. Their hashes must be checked at separate boundaries.
A matching hash at the first proof cannot establish the longer route.

The ten ratings in `tools/device/feel-check-chat.md` remain pending-device.
An emulator cannot rate the timing of a touch, the comfort of one-handed
replies or the emotional effect of a disappearing draft.

## Earlier checks

The entries below preserve the evidence and open issues at each earlier
revision. The integrated review above gives the latest measurements.

### Earlier isolated results

The isolated chat build compiled release Kotlin and passed 69 tests across 41 named suites in the chat and model modules. It used generated sample messages with an Android host, a controlled frame clock and a local callback recorder. Production replay, approved images and device scores remain open.

### Episode proof

| Required evidence | Result |
| --- | --- |
| Opening inputs | 0 of 40 production inputs exercised |
| Conversation checkpoints | 0 of 10 verified. Each must include the thread, last three message kinds and senders, bottom control, clock and badges |
| Final world hash | The private engine walk matched on all 35 prefixes. Equality at the required UI endpoint is unverified |
| Semantic actions and virtual time | No production measurement. The isolated driver activated two enabled controls and rejected a disabled one |

The integration run needs the director, real notices and chat selectors, an independent engine replay and private choices. The comparator checks the input count, terminal line, checkpoint data and hash. It cannot supply those observations.

### Local measurements

| Exercise | Observation |
| --- | --- |
| Send press | An enabled semantics tap changed the button pixels and advanced the flight by the first 16 ms test frame, before any session reply |
| Flight | Four native layer samples at 0, 70, 140 and 220 ms. Early and late rejections returned to the original field |
| Repeated actions | 10 taps in 100 ms produced 1 send. Two concurrent option presses produced 1 choice |
| Seeded storm | 500 events, 145 accepted, 145 distinct callback versions. A production journal count is still required |
| Composer | 1 initial composition and 0 more over 30 unrelated parent updates. The composer updated when its own selector changed |
| Bottom control | 2 compositions total, one composer and one option tray. The viewport shrank by 158 px and the anchor stayed at index 50 with a 13 px offset |
| Images | 24 synthetic live renders, 636,340 bytes in total. 20 tall day and night states plus 4 small states at 1.3× text. 0 approved production goldens compared |
| Retry and message selection | A confirmed retry reopened the tray with prior choices disabled. A stale row could neither consume the send lock nor trigger the info action. |
| Read tracking | Pausing after 299 ms cancelled a pending 300 ms exposure. Returning required a fresh dwell. |
| Soft keyboard | The four bottom-control states had no text input connection. Navigation and keyboard insets were applied once during dismissal. |
| Localization | 23 keys, including complete screen-reader phrases. Compose checks exercised translated word order, disabled choices and the alternate reply action. |
| Idle hints | At most two indications per input at 20 and 60 active seconds. Paused and disabled samples emitted none |

Record all ten [phone scores](../../tools/device/feel-check-chat.md) on the device. Use 1 for very poor and 5 for excellent. All ten are pending-device. The [motion sheet](../chat-motion.md) names the timings to review.

### Clean-clone check

The corrected reference and all 69 scoped tests pass. The full gate ran 750
tasks (371 executed, 379 cached) in 87 seconds. It remains blocked. Three of
187 compiler tests failed because the restored inputs do not include the full
Episode 1 binding. The ledger check points to the same P06.09 failure. The
binding reference test checks every nested key, including the mixed-case
table names. No check was excluded.

### P07 replay

The available first-right route ended after 35 accepted inputs. All 35
prefixes agreed with the independent replayer on the world, hash and blocking
state. The target line fell inside a step. No extra inputs were manufactured.
The private evidence contains ten sampled engine observations. The production
UI still has to supply its own observations and the requested route.

### P08 integration

The P08.21 view supplies options and tried flags. The chosen words are
resolved separately, only on an enabled pick. Silent or rejected choices
never create a speech flight. Proof locations respect both thread and reveal
boundaries. Held control and rewind checks cover retired taps, disabled
accessibility actions and speech that became hidden while queued.

With the supplied private inputs, seven Episode 1 engine assertions failed
on both the combined checkout and an unmodified P08.25 checkout. All seven
failure names, exception types and messages matched. This affects two action
checks, two tool checks, two player pin checks and an interaction view check.
The approved private binding is missing. No test or visibility check was
removed. The earlier phase gate numbers above refer to the phase checkpoint.

A separate component walk matched all 35 P08.25 prefix hashes. Eighteen
semantic actions produced eighteen expected player deliveries, with thirteen
sends and five replies. The remaining seventeen inputs used the engine
policy. They covered cards, tools, proofs, a fill and forwarded messages.
The full phone route and the 40-input criterion are still open.

### P09 integration

Mounted controls and an independent replay agreed on 36 public states across 35 inputs, with 22 semantic actions and 13 direct engine actions. The 40-input proof remains open. Input confirmation rechecks the active publication, focused context and untried option. Finishing composition cannot send the same line on a stale tap.

### P11 integration

The P11 opening reached the first exchange in 147,400 virtual ms. Ten notice taps, two home taps, seven sends, one reply and four decision choices matched 12 accepted commands. The independent longer trial compared 41 accepted commands and 42 states in 599,500 virtual ms. It used 33 control-driven inputs, eight direct policy inputs and one direct route. The first 40 commands therefore do not meet the UI-only requirement. A separate send-first traversal reached the first page on 84,480 paths at depths 23 to 31. This result covers the tested priority policy. It makes no claim about arbitrary input orders.

A live guard test replayed 500 events with 133 stale presses, 75 resize invalidations and 56 competing taps. All 12 accepted actions reached the journal exactly once. An independent engine agreed at each prefix. The version adapter in this private trial still needs a home in the installed player.

Three pace cases, four real director deadline cases and two mounted gesture cases passed. Tapping the conversation outside a control can shorten an arrival or finish composition. It cannot send an already ready line. The gesture ignores scrolling, long presses, competing pointers and a replaced publication.

### Additional verification after P12.25

Seventeen scoped checks across the timeline and open conversation passed. Cancelling a visible fade settled the glyph without a new director publication. A displaced owner could not settle a newer transition. A guarded direct session projected read at the first typing publication and at the first mounted typing composition. Same-key replacement retired its old layer before a late disposal. Late registration, rewind, skin suppression and the original input style were checked.

The installed preview and timestamp sources, the required UI-only walk, device checks and the complete binding for the phase gate remain outstanding.
