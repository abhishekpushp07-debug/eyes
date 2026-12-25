# Phase 20 report

The phase gate passed. 23 of 25 pockets are done. P20.22 needs phone measurements and P20.25 needs the owner’s playtest.

## Reviewed results

| Pocket | Verified checks |
| --- | --- |
| P20.01 | SHOT#1=16 images in 2 themes, JVM#1=6 decision and card tests |
| P20.02 | JVM#1=3 routing tests, contexts=3, revealed items=2 |
| P20.03 | JVM#1=2 tests, 300 ms=0 sends, 600 ms=1 send |
| P20.04 | SHOT#1=1 installed conversation, 4 flight frames and 2 dock counts, JVM#1=2 drop cases and 3 mounted dock checks |
| P20.05 | JVM#1=2 offer tests, glint=8000 ms, glints without hints=0 |
| P20.06 | SHOT#1=6 images with 0, 1, 6 and 30 pins and two filters, JVM#1=2 board tests and 1 new composition per grant |
| P20.07 | SHOT#1=4 images covering text, a photo, 2 prior contacts and a player pin, 21 distinct board checks, 3 saved sources protected, 0 automatic confirmations |
| P20.08 | PinCardShotsTest=6, verified_pixels=860160, pixel_changes=0, font=1.3, mutation_delta=11505 |
| P20.09 | JVM#1=60 pins, 10 warmups, 9 openings, 16 ms median limit passed at c9b6f2c4, SHOT#1=3 picker images |
| P20.10 | JVM#1=3 flow cases, 1 send after 250 ms, SHOT#1=12 chat images |
| P20.11 | JVM#1=4 feedback tests and 3 timed paths, chat labels=127, verdicts=0 |
| P20.12 | SHOT#1=4 headers with pips hidden, 3, 2 and 0 lit, JVM#1=1 policy case and 5 header checks |
| P20.13 | JVM#1=3 modes, idle boundary=25000 ms, before=24999 ms |
| P20.14 | JVM#1=2 player pin cases, capacity=60, dispatches on save 61=0 |
| P20.15 | JVM#1=1 dock test, pulses per new grant=1 |
| P20.16 | JVM#1=3 destination cases and 2 action cases, proof presentations=1 |
| P20.17 | SHOT#1=4 images in 2 themes, JVM#1=2 retry tests, automatic choices=0 |
| P20.18 | JVM#1=3 hint tests, requests=2, revealed hints=2 |
| P20.19 | JVM#1=6 episodes, direct=82, seeded=102, distinct=90 |
| P20.20 | JVM#1=5 matching proof worlds and inventories, accepted=13, declined=13, unlisted=14, later=19, bypass=35 |
| P20.21 | SHOT#1=4 Episode 1 board and detail captures, phase references=63 |
| P20.22 | Pending phone measurements. BUILD#1=1 picker benchmark compiled, setup calls=4, DEV#1=pending-device |
| P20.23 | JVM#1=6 spoken control checks, queued announcements per grant=1 |
| P20.24 | JVM#1=5, regression_cases=6, failures=0, skipped=0, new_keys=31, group_overrides=1, API_checks=1 |
| P20.25 | Owner playtest pending. BUILD#1=1 green gate at c9b6f2c4, 2394 passed, 0 failed, 0 skipped, DOC#1=5 matched routes, 90 answerable choices and 63 images, DEV#1=pending-device |

## Joined evidence

P20.11 checked 127 chat labels, including title overrides, and found no answer labels. The check caught a revealing default and the same fault in a localized resource. The joined Episode 1 replay used normal speed. All delays below start when the answer is sent. The 250 ms spent showing the attachment comes before this point. The card’s flight happens during the wait for the reply.

| Answer | Typing starts | First reply | Feedback at first reply |
| --- | ---: | ---: | --- |
| Group information | 950 ms | 1300 ms | Confirmation |
| Near miss | 600 ms | 4200 ms | No proof cue |
| Unlisted answer | 500 ms | 1158 ms | Rejection |

P20.19 reached all 90 authored decisions across six episodes. The two paths took 82 direct and 102 seeded inputs. P20.20 matched the expected world and pin inventory on all five Episode 1 journeys. Each final world matched an independent replay.

| Episode 1 proof route | Inputs | Final world hash |
| --- | ---: | --- |
| Inspector accepts the group information | 13 | `86d7549851682c15ec5102ad89df823a5b91b454d11d6dbea5094a13d18e14d3` |
| Five names leave the question open with patience unchanged | 13 | `58bcc0ebdc41676078ed307046ef6d98b754874877e089c732facd658ee6f988` |
| An unlisted message costs one pip | 14 | `3af39b1cf9a6c293d0b722c9a54966223b439b60be4e9ff2eb2d2d44554f37cb` |
| Ask Father first, then show the last message | 19 | `33e04df0ed604725066e878f50fac06377bd1d335f0071fe154a85a08c1fbcde` |
| Show Father immediately and reach the 10:28 message | 35 | `cc141cf547f0af8a512c8a3267f7f401581975c90455d9541e3a4c81158fa9fa` |

P20.07 restored a pending selection on the second photograph without changing the journal. A retained tile action previously crashed after the detail opened. The same failure occurred on Back and on a message source after leaving the detail. The first guard still accepted Remove immediately after Back on a message, document line and signed page. Opening a source exposed the same gap on the line, page and group introduction. Both paths now check whether the detail is still visible before changing a bookmark. E checks the final viewer.

P20.09 passed the [16 ms first-layout check](../blockers/P20.09.md) in the approved run at c9b6f2c4. The separate worker measured nine openings with 60 prepared pins after ten warmups. The report confirms the budget without publishing a median. Both motion settings showed the correct heading, count, search and active and disabled tiles on the first fully visible frame. A second tap did not send a second answer. Touch to full draw on a phone remains pending.

The 63 reference images cover evidence (26), the chat pin row, proofs and patience (17), and choices and retries (20). The installed Episode 1 conversation showed the granted title once and added no story input. The watcher reviewed it alongside the four frames of the trip to the dock.

## Pehla saboot

Inspector ki baat aate hi us par ungli pheriye. Unki baat saamne rehti hai aur 48 ms mein saboot ki suchi khulti hai. Group ki jaankari chunte hi unki baat ke saath card dikhta hai. Card lagne ke 250 ms baad khud bheja jaata hai. Use baatcheet mein pahunchne mein aur 220 ms lagte hain. Bhejne ke 950 ms baad Inspector likhna shuru karti hain. 1,300 ms par unka pehla jawaab aata hai. Is chhote se intezaar mein unki baat pakadne ka ehsaas aana chahiye.

These timings use normal playback. Reduced motion skips the entrance and flight. The confirmation sound and vibration requests coincide with the first reply. The phone playtest is pending. On the first phone build, play this exchange and judge whether catching the Inspector feels satisfying. If it falls flat, adjust the pause and the volume of the confirmation cue, then play the same exchange again.

## Full gate

[Full gate at c9b6f2c4](https://github.com/abhishekpushp07-debug/eyes/blob/10de158ff40ee0f9962f1c7362825547bcd4a2b2/docs/checks/gate.md) passed on 25 December at 16:46 IST in 16 min 56 s. All 2,394 tests passed with 0 skipped. All reference images matched. Coverage, ledger and timing checks passed. Edition 15 accepts this run for Phases 20–22. The mount scan found 0 unmounted files in Phases 20–22. The Compose inventory found 0 unstable parameters across 83 declarations in the four D areas. The owner still needs to judge the first exchange on a phone.
