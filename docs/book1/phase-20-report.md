# Phase 20 progress

Two of 25 pockets are done. Twenty-three await earlier marks and review. The evidence picker now meets its first-frame budget. The phase gate remains open.

## Reviewed results

| Pocket | Verified checks |
| --- | --- |
| P20.08 | PinCardShotsTest=6, verified_pixels=860160, pixel_changes=0, font=1.3, mutation_delta=11505 |
| P20.24 | JVM#1=5, regression_cases=6, failures=0, skipped=0, new_keys=31, group_overrides=1, API_checks=1 |

## Joined evidence

P20.11 checked 127 chat labels, including title overrides, and found no answer labels. The check caught a revealing default and the same fault in a localized resource. In the Episode 1 replay at normal speed, typing began 3200 ms after acceptance, 2850 ms after a near miss and 2500 ms after an unlisted answer. Confirmation arrived with the first reply at 3550 ms and rejection at 3408 ms. The near miss gave no proof cue.

P20.19 reached all 90 authored decisions across six episodes. The two paths took 82 direct and 102 seeded inputs. P20.20 matched the expected world and pin inventory on all five Episode 1 journeys. Each final world matched an independent replay.

| Episode 1 proof route | Inputs | Final world hash |
| --- | ---: | --- |
| Inspector accepts the group information | 13 | `86d7549851682c15ec5102ad89df823a5b91b454d11d6dbea5094a13d18e14d3` |
| Five names leave the question open with patience unchanged | 13 | `58bcc0ebdc41676078ed307046ef6d98b754874877e089c732facd658ee6f988` |
| An unlisted message costs one pip | 14 | `3af39b1cf9a6c293d0b722c9a54966223b439b60be4e9ff2eb2d2d44554f37cb` |
| Ask Father first, then show the last message | 19 | `33e04df0ed604725066e878f50fac06377bd1d335f0071fe154a85a08c1fbcde` |
| Show Father immediately and reach the 10:28 message | 35 | `cc141cf547f0af8a512c8a3267f7f401581975c90455d9541e3a4c81158fa9fa` |

P20.07 restored a pending selection on the second photograph without changing the journal. A retained tile action previously crashed after the detail opened. The same failure occurred on Back and on a message source after leaving the detail. The first guard still accepted Remove immediately after Back on a message, document line and signed page. Opening a source exposed the same gap on the line, page and group introduction. Both paths now check whether the detail is still visible before changing a bookmark. E checks the final viewer.

P20.09 passed the [16 ms first-layout check](../blockers/P20.09.md) at e5627849. With 60 prepared pins and three warmups, the median was 13.540693 ms across nine measured openings on SDK 37. Seven took less than 16 ms. Both motion settings showed the correct heading, count, search and active and disabled tiles on the first fully visible frame. A second tap did not send a second answer. Touch to full draw on a phone remains pending.

The 63 reference images cover evidence (26), the chat pin row, proofs and patience (17), and choices and retries (20). The installed Episode 1 conversation showed the granted title once and added no story input. The watcher reviewed it alongside the four frames of the trip to the dock.

## Pehla saboot

Inspector ki baat aate hi us par ungli pheriye. Unki baat saamne rehti hai aur 48 ms mein saboot ki suchi khulti hai. Group ki jaankari chunte hi unki baat ke saath card dikhta hai. Card lagne ke 250 ms baad khud bheja jaata hai. Use baatcheet mein pahunchne mein aur 220 ms lagte hain. Bhejne ke 950 ms baad Inspector likhna shuru karti hain. 1,300 ms par unka pehla jawaab aata hai. Is chhote se intezaar mein unki baat pakadne ka ehsaas aana chahiye.

These timings use normal playback. Reduced motion skips the entrance and flight. The confirmation sound and vibration requests coincide with the first reply. The phone playtest is pending. On the first phone build, play this exchange and judge whether catching the Inspector feels satisfying.

## Remaining work

| Pocket | Work | Awaiting |
| --- | --- | --- |
| P20.01 | The decision sheet | P19.25 |
| P20.02 | Where an outcome plays | P20.01 |
| P20.03 | Weighty choices | P20.01 |
| P20.04 | A pin arrives | P19.04 |
| P20.05 | Pins the player must take | P20.04 |
| P20.06 | The evidence app | P20.04 |
| P20.07 | Pin detail | P20.06 |
| P20.09 | The evidence picker | P20.06 |
| P20.10 | Swipe, attach, send | P20.09, P18.09, P18.14 |
| P20.11 | What the answer feels like | P20.10 |
| P20.12 | Patience, shown quietly | P20.11 |
| P20.13 | Knowing that a line can be challenged | P20.10, P18.14 |
| P20.14 | Saving anything the player finds | P20.06, P18.10 |
| P20.15 | The dock and badges | P20.04 |
| P20.16 | Using a pin from where it lives | P20.07, P20.10 |
| P20.17 | Wrong answers on a retry question | P20.01 |
| P20.18 | Hints | P20.17 |
| P20.19 | Every choice in six episodes is answerable | P20.01, P20.02 |
| P20.20 | Episode 1's proofs through the interface | P20.10, P20.11, P18.21 |
| P20.21 | Goldens | P20.06, P20.07, P20.09, P20.10 |
| P20.22 | Picker and sheet on a device | P20.09, P17.21 |
| P20.23 | Evidence for screen readers | P20.10 |
| P20.25 | Phase 20 gate | P20.19, P20.20, P20.21 |

The named source and test files are present. A waiting row can include individual results. It still needs its prerequisites and final review. Older notes in `docs/blockers` describe the pre-integration snapshot. Use the ledger for current status.
