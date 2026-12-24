# Phase 19 media checkpoint

**Integration remains blocked.** The title's playability with placeholders
has not been demonstrated. Final visuals and voice performances will depend on
commissioned assets. The mini fixtures are synthetic and contain no story data.

## Independent measurements

| Check | Result | Scope |
| --- | --- | --- |
| Focused tests | 127 passed, 0 failed, 0 skipped | 58 suites, excluding predecessor tests, separate image comparisons and private inventory checks |
| Pack decoding | 64 × 48 to 32 × 24, memory hit on reopen | Native Robolectric, preserved alpha values 0, 128 and 255 |
| Image memory | 200 actions, 20 immediate reopen hits | JVM tracked byte arrays |
| Peak allocated | 1,327,104 bytes | 98,304-byte cache plus one 1,228,800-byte viewer |
| After close and trim | 24,576 bytes | Two visible thumbnails retained, delayed close at 1,000 ms |
| Fault matrix | 27 cases, 27 diagnostics, 0 escaped exceptions | 9 kind keys × 3 invalid inputs, Compose size 240 × 180, voice transcript expanded |
| Photo viewer | 120 gesture updates, 0 extra image compositions | Isolated native Compose layer and sibling overlay |
| Voice note | 60 sampled frames, 0 extra content compositions | Isolated player position callback |
| Typed pages | 6 original lines × 2 templates × 2 zooms | Native semantics, 24 index and text pairs |
| Mini images | 2 lossless WebP files at 64 × 48 | Only the lower-right 8 × 8 mark moved |
| Mini voice | 1,000 ms, 64 peaks | Mono Opus, 48 kHz, target 32 kbps |
| Synthetic comparisons | 49 local captures, 13 shot tests | 45 chat and 4 typed-page images, no approved title baseline |
| Placeholder slot | Eight additional private captures | Two aspect ratios, light and dark, with and without development guidance |
| Timeline voice controls | 48 dp minimum height | 56 dp reservation at 1.3× font scale, with caption below |
| Compiled mini assets | 3 media files, 64 waveform levels | Both WebPs and the mono Ogg were read. The optional JSON stayed outside the packaged media. |
| Synthetic release metadata | 3 resolved references | A local synthetic operation sequence passed the compiler resolver, codec and reader with no placeholder or development brief. |
| Verified conversation goldens | 0 | Awaiting integrated host and reviewed baselines |

## Private inventory

The compiler and reader accepted all six development packs. The generated
briefs account for every message image and voice reference. All seven image
references and three voice references currently use placeholders. Six
additional art brief rows describe missing pin cards. They are counted
separately from message images. The private handoff contains the episode
totals without descriptions, dialogue or asset names.

The preview query now looks up the revealed item by episode, thread and sequence.
Four checks cover the reader and replay boundary. A media asset still requires
its own instruction and page mapping. A sequence is an item identifier.

The VM supplies an origin only for a media line in the main instruction stream.
It carries the episode, operation index and content hash independently from
the saved world. An accepted player send has an origin. A nested reply cannot
borrow a later photo's address. Rendering checks the active episode, selected
thread, revealed sequence, item identity, page and verified pack. One typed
provider supplies the same registry entry for reservation and drawing. A
minimum height leaves room for the transcript below the control at large type.

## Work still required

The live phone host still needs the media slots, query adapters and shared
renderer registry. Verify actual memory, decoder failures and row
composition there, then compare approved conversation baselines before
closing the phase. Physical playback needs a device receipt for play,
pause, seek, replacement and all three speeds. The fixture README gives
the procedure.

## Fresh-clone gate

The mandatory gate ran 758 tasks in 107 seconds with 346 executed and 412
restored from cache. The reports record 760 passes out of 763 tests and
zero skips. All 87 engine tests passed. Three of 192 compiler tests still
require the private Episode 1 binding absent from the supplied inputs.
The ledger check reported the same P06.09 failure. No test was excluded.
Restore the authoring file in a private checkout and repeat the gate
before acceptance.

## P08 integration

A rewind can reuse the same thread, sequence and content. The artwork,
preview and gallery checks bind the exact currently revealed item. An old
accessibility action cannot open or jump to a replacement. Two tests used
a real release pack, a replay and a carried bookmark. Reply outcome photos
remain unaddressable even when a main photo follows in the same step.

Seventeen focused playback, range and image tests passed, including six new
cases. Bounded reads stop at the declared clip end. Late player callbacks
cannot resume a replaced clip and direct image decodes are cancelled when
the owner closes. Device audio and integrated presentation still need
verification. The gate figures above are for the earlier P19.25 checkpoint.

Mounted replacement checks cover a ride status transition, voice
controls, a retained evidence action and a comparison choice. All passed.
The synthetic comparison harness reproduced all 49 prior images.

## P09 integration

P19.18 is resolved. All four delivered preview surfaces agree on caption and leading glyph. Only the restricted director phrase is available before reveal. The session keeps operation addresses separate from the world and drops them on restart or close. Image loading through the final app service graph remains open.

## P10 integration

The app image adapter shares one lazy loader and binds slots by title. Three local pack cases and four session photo cases cover replacement, sizing and reveal limits. Three clip-source cases cover independent ranges, unknown lengths and stale editions. The focused media suite passed 23 cases including the three image and three clip cases. Final app installation, P18.25 and phone playback are pending.

## P11 integration

The P11 media overlay passed 30 chat cases and two private app probes. The earlier 23 media cases remain separate evidence. One probe verified native avatar requests at 96 and 80 pixels and the other verified session-bound audio authorization. Mounted controls use recording services. Physical playback, application installation, approved references, default transcript preferences and the debug menu remain unverified.

A later combined check covered seven session photo cases, three mounted photo bubble cases, five mounted voice cases and the app audio probe. These counts overlap the earlier runs. Media sender labels now respect anonymous callers. Pause disables retained controls and the same active owner works again on resume.

## Additional verification after P12.25

The scoped run passed 61 cases across 32 suites, including all 49 synthetic frame comparisons. Four stale forward and document actions failed against the previous branch and passed with the replacement guards. Three cases covered loop ownership. The page tests measured A4 layout, scale, duplicate lines and template changes. A separate eight-case photo run checked late receipt registration, rewind, status replacement and close. That run overlaps one conversation case.

The actual Coil cache peaked at 491,520 of 503,316 bytes with 20 memory hits during 200 actions. The test simulated a small memory class and triggered retention directly. All 64 opened streams closed. These numbers exclude decoder temporaries. The viewer lifecycle, device playback, approved references and the title binding required by the gate remain outstanding.
