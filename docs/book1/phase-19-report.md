# Phase 19 media checkpoint

## Integrated review on 24 December

The chat route now obtains its picture and voice slots from the active session.
Photos and voice controls must refer to an actual revealed message. A saved
page from another run, a later message or a detached host cannot authorize a
new request. The episode pack supplies image descriptions and voice metadata.

### Pack inventory

The six compiled development packs contain ten message assets. The table
counts each asset in an album separately. Every image and voice entry still
has its placeholder flag. The art briefs also cover six missing pin cards,
which are separate from the message assets.

| Episode | Images | Voice notes | Placeholder entries | Final files |
| --- | ---: | ---: | ---: | ---: |
| 1 | 6 | 1 | 7 | 0 |
| 2 | 0 | 0 | 0 | 0 |
| 3 | 0 | 1 | 1 | 0 |
| 4 | 0 | 0 | 0 | 0 |
| 5 | 1 | 0 | 1 | 0 |
| 6 | 0 | 1 | 1 | 0 |
| Total | 7 | 3 | 10 | 0 |

The commissioned artwork and recordings will determine the final appearance
and sound. The small test images are original corner markers from the media
fixtures. They live under the chat test resources so release packs and the
canonical title fixtures stay unchanged.

### Independent checks

The media module passed 40 tests in 12 suites. The file app passed six
typed-page checks across three suites. Both engine preview tests passed.
These counts exclude chat tests, reference comparisons and device checks.

| Check | Observation |
| --- | --- |
| 200 cache actions with native decoding | 20 immediate reopens hit memory. All 64 opened streams closed. |
| Coil cache, simulated small memory class | 491,520 bytes at peak against a 503,316-byte limit. Two visible keys and 24,576 bytes remained after trim. |
| Earlier array budget | 1,327,104 bytes included one full viewer buffer. The Coil counter measures cached objects only and excludes decoder temporaries. |
| Oversized viewer | A 512 × 512 request above the floor budget opened no stream. |
| Clip transport | Six player scenarios, three lifecycle scenarios, four data-source checks and three pack-source checks passed. Device playback at all three rates remains pending. |
| Voice fixture | The peaks tool reproduced the supplied 1,000 ms envelope with 64 matching levels. |
| Typed pages | Both templates expose line order and text to accessibility services. |

### Failure handling and scrolling

In the failure matrix, each of nine attachment types received empty bytes,
corrupt data and a file of the wrong type. All 27 cards kept their
240 × 180 reservation. Each produced one diagnostic, with no repeated
load on retry. Voice failures exposed the transcript. Separate checks
confirmed that cancellation escapes to the caller.

The Compose review removed per-frame position tracking from photographs
and swipe actions. Hit testing now reads placement coordinates on demand.
A single layout pass places album tiles, and visibility changes control
loop eligibility. The viewer handled 120 gesture updates without composing
the image again. Sixty waveform frames caused no extra voice content
compositions. The measured gallery tests passed with repeated asset IDs.

### Reviewed images

Another worker inspected 61 chat references and four typed-page references.
The 22 conversation scenes include the six episode image slots and its
voice note, album and document layouts, both themes and small-screen
examples at 1.3× type. Three images show the viewer and 36 focus on the
cards and gallery. The four file views exercise two page styles at two zoom
levels. Missing artwork stays visible as a placeholder. The supplied test
images serve only to check framing and decoding.

### Corrections during the joined review

The watcher found low contrast behind white times on pale photographs.
The previous gradient gave ratios from 1.64 to 2.61 on the reviewed
sample. The revised timestamps and check marks have a dedicated dark
backing that the watcher measured at 7.81 to 1. The watcher approved
the revised images and 63 extra motion samples across opening, closing,
voice, pulse and ride changes. The slot boundary carries the frozen
picture metadata in a `PhoneImage`. Sizing, prefetch and the pack reader
still use the asset reference. The correction changed five photo cards and twelve
conversation views. A fresh comparison on the joined build matched all five
photo cards and all 22 conversation views, including the 17 revisions.

The image draw call takes the same frozen metadata as the image slot.
Polygon targets copy their coordinates into a persistent list. The
compiler reported stable inputs for both region displays and the image
draw call. The mutation check cleared the caller’s list and replaced
the vertices without disturbing the original hit target.

The two document templates passed all four fresh comparisons covering
normal and double zoom. The other six file checks cover text order,
template resolution, alias mutation and replacement.

### Changes to earlier measurements

The cache counters use different scopes and cannot be added. Native memory
figures above come from the current merged code. The three episode voice
entries are placeholders even though the test envelope has measured peaks.
That envelope belongs only to the one-second test fixture.

### Files and results by pocket

Kotlin names omit the file extension. The changed files cover this
integration and include shared code when two pockets depend on it.
Across the focused runs, 189 distinct test methods passed in 82 suites.
A method can cover several scenarios or images. Suites shared by two
pockets count once in the total. The last column gives the passing
method count and an observation from that pocket. The phase gate
and final reference comparisons are recorded separately.

| Pocket | Changed files | Checks | Results |
| --- | --- | --- | --- |
| P19.01 | `ImageSlot`, `AppImages`, `SessionAvatars`, `AvatarSessionThreadListTest`, `ChatImageErrors`, `ImageFailureCallbackTest`, `SessionPhotoBubbleTest` | `PackFetcherTest`, `PackImageDecodeTest`, `PackImageRetentionTest`, `PackSourceImageTest`, `ImageFailureCallbackTest`, `SessionPhotoBubbleTest` | 17 passed. 32 × 24 decode. The second open hit memory. Disk caching was off. |
| P19.02 | No source change | `SizingTest`, `WebpBoundsTest` | 6 passed. 2 thumbnail requests used 1 bucket at 320 × 224. The 36 dp avatar requested 72 × 72. |
| P19.03 | `ArtPlaceholder`, `ArtPlaceholderView`, `PackArtwork`, `RevealedArtwork`, `PlaceholderPhoto`, `ArtPlaceholderGoldenTest` | `ArtPlaceholderShotsTest`, `ArtPlaceholderGoldenTest`, `ArtPlaceholderCompositionTest`, `SessionArtworkTest`, `ArtPlaceholderTest`, `PackArtworkTest`, `RetryArtworkTest`, `RevealedArtworkTest` | 21 passed. 4 images cover 2 aspect ratios and 2 themes. The release path composes 0 brief labels. |
| P19.04 | `PhotoBubble`, `PhotoBubbleView`, `SessionPhotos`, `PhotoBubbleShotsTest`, `SessionPhotosTest`, `SessionPhotoBubbleTest` | `PhotoBubbleShotsTest`, `PhotoBubbleTest`, `SessionPhotosTest`, `SessionPhotoBubbleTest`, `PhotoReceiptTest`, `PhotoLateReceiptTest` | 17 passed. 5 images cover loaded and pending photos. The corrected time backing measured 7.81 to 1. |
| P19.05 | `PhotoViewer`, `ViewerGestures`, `ViewerCoverage`, `LiveAttachment`, `PhotoViewerShotsTest`, `PhotoCompositionTest` | `ZoomStateTest`, `PhotoViewerShotsTest`, `PhotoCompositionTest` | 10 passed. 3 viewer images. Opening and closing the overlay caused 0 extra bubble compositions. Replacing a viewer kept the conversation covered until the last viewer closed. |
| P19.06 | `AlbumView`, `AlbumShotsTest` | `AlbumShotsTest`, `AlbumTest` | 3 passed. 6 images cover 2, 3, 4 and 6 tiles plus a scan and a screenshot. |
| P19.07 | `Regions`, `RegionOverlay`, `RegionsTest` | `RegionsTest`, `PackedRegionsTest` | 6 passed. 3 shapes at 1× and 2.5× zoom. The inverse transform stayed within 0.5 px. Clearing the source left the displayed polygon unchanged. |
| P19.08 | `SessionVoice` | `ClipPlayerTest`, `ClipLifecycleTest`, `PackDataSourceTest`, `PackSourceClipTest` | 16 passed. 6 transport, 3 lifecycle, 4 data source and 3 pack source checks. |
| P19.09 | `VoiceBubble`, `VoiceBubbleView`, `VoiceBubbleShotsTest`, `SessionVoiceTest` | `VoiceBubbleTest`, `VoiceBubbleShotsTest`, `VoiceCompositionTest`, `ReservedVoiceTest`, `SessionVoiceTest` | 11 passed. 4 images. 60 position updates caused 0 extra content compositions. A 40% seek on 38 seconds reached 15.2 seconds. |
| P19.10 | No source change | `VoiceWaveformTest`, `PackedWaveformTest` | 3 passed. 2 missing-peak forms returned the same waveform. A different clip or duration changed it. |
| P19.11 | `Transcript`, `TranscriptView`, `TranscriptShotsTest` | `TranscriptShotsTest`, `TranscriptTest` | 3 passed. 2 images cover the 3-line transcript and its disabled state. Matched outer quotes disappeared while inner quotes remained. |
| P19.12 | `ForwardCard`, `ForwardCardShotsTest`, `ForwardCardTest` | `ForwardCardShotsTest`, `ForwardCardTest`, `ForwardReplacementTest` | 6 passed. 3 images cover both directions and a 2-item bundle. |
| P19.13 | `DocCard`, `DocCardView`, `EventRow`, `DocCardShotsTest` | `DocCardShotsTest`, `DocCardTest`, `DocumentReplacementTest` | 5 passed. 3 images cover the typed preview, both directions and a long name. |
| P19.14 | `TypedPage`, `TypedPageShotsTest`, `TypedPageTest` | `TypedPageShotsTest`, `TypedPageSemanticsTest`, `TypedPageTest`, `TypedPageReplacementTest` | 7 passed. 4 images cover 2 templates at 1× and 2×. Caller edits could not alter the displayed lines. |
| P19.15 | `LocationCard`, `LocationCardShotsTest` | `LocationCardShotsTest`, `LocationCardTest` | 3 passed. 3 images cover 2 generated labels and a supplied image. |
| P19.16 | `RevealedRides`, `RideCard`, `RideCardView`, `RideCardShotsTest`, `RideCardTest` | `RideCardShotsTest`, `RideCardTest`, `RideCompositionTest`, `MediaReplacementTest` | 8 passed. 3 images follow the initial share and 2 updates. A sibling row registered 0 extra compositions. |
| P19.17 | `ChatLoopAssets`, `SessionLoops`, `LoopClip`, `LoopMetadata`, `LoopClipView`, `LoopSessionTest`, `LoopMetadataTest`, `LoopRuntimeReplacementTest` | `LoopClipTest`, `LoopSessionTest`, `LoopMetadataTest`, `LoopRuntimeReplacementTest` | 11 passed. API 27 used a still frame. Among 2 visible loops, at most 1 played. |
| P19.18 | No source change | `MediaPreviewsTest`, `MediaLinesTest`, `SessionMediaLinesTest` | 5 passed. 13 preview cases include a 38-second voice note. Captions survived without template expansion. |
| P19.19 | `MediaGrid`, `MediaGridView`, `LiveMediaGrid`, `MediaGridShotsTest`, `MediaGridCompositionTest` | `MediaGridShotsTest`, `MediaGridTest`, `MediaGridCompositionTest`, `MediaLayoutTest` | 9 passed. 3 images cover 7 photos, 2 files and the empty tab. |
| P19.20 | `BodyRenderers`, `RegisteredBody`, `MediaBodyServices`, `LiveAttachment`, `MediaReservation` | `BodyRenderersTest`, `RegistryCompositionTest`, `MediaSlotCaptionTest`, `MediaReservationTest` | 7 passed. 9 registered kinds, 1 unknown fallback and 1 rejected duplicate. |
| P19.21 | No source change | `ImageMemoryTest`, `NativeImageBudgetTest` | 5 passed. 200 opens. The measured cache peak was 491,520 bytes against a 503,316-byte limit. |
| P19.22 | `AssetUnavailableView`, `ChatImageErrors`, `AssetFailureCompositionTest`, `ImageFailureCallbackTest` | `AssetFailuresTest`, `AssetFailureCompositionTest`, `ImageFailureCallbackTest` | 4 passed. 9 kinds × 3 faults produced 27 reserved cards with 1 diagnostic each. |
| P19.23 | `MediaAccessibilityView`, `MediaA11yCompositionTest` | `MediaA11yTest`, `MediaA11yCompositionTest`, `PackedPhotoAccessibilityTest`, `MediaWordsCompositionTest` | 7 passed. 1 named active region was selectable. Its hidden and inactive counterparts produced 0 labels. |
| P19.24 | `MediaSessionFixture`, `MediaShotFixture`, `MediaTokens`, `MediaShotsTest` | `MediaShotsTest`, `ReleaseGalleryTest` | 3 passed. 22 images include all 6 episode picture slots and 1 voice note. |
| P19.25 | `docs/book1/phase-19-report.md` | Phase gate | Awaiting gate |

## Earlier checks

The entries below preserve the measurements and open issues at each earlier
revision. The integrated review above gives the current inventory and tests.

### Earlier isolated measurements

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
| Typed pages | 6 original lines × 2 templates × 2 zooms | 7 tests, 24 index and text pairs, 4 matched references and a source mutation check |
| Mini images | 2 lossless WebP files at 64 × 48 | Only the lower-right 8 × 8 mark moved |
| Mini voice | 1,000 ms, 64 peaks | Mono Opus, 48 kHz, target 32 kbps |
| Synthetic comparisons | 49 local captures, 13 shot tests | 45 chat and 4 typed-page images, no approved title baseline |
| Placeholder slot | Eight additional private captures | Two aspect ratios, light and dark, with and without development guidance |
| Timeline voice controls | 48 dp minimum height | 56 dp reservation at 1.3× font scale, with caption below |
| Compiled mini assets | 3 media files, 64 waveform levels | Both WebPs and the mono Ogg were read. The optional JSON stayed outside the packaged media. |
| Synthetic release metadata | 3 resolved references | A local synthetic operation sequence passed the compiler resolver, codec and reader with no placeholder or development brief. |
| Verified conversation goldens | 0 | Awaiting integrated host and reviewed baselines |

### Private inventory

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

### Work still required

The live phone host still needs the media slots, query adapters and shared
renderer registry. Verify actual memory, decoder failures and row
composition there, then compare approved conversation baselines before
closing the phase. Physical playback needs a device receipt for play,
pause, seek, replacement and all three speeds. The fixture README gives
the procedure.

### Fresh-clone gate

The mandatory gate ran 758 tasks in 107 seconds with 346 executed and 412
restored from cache. The reports record 760 passes out of 763 tests and
zero skips. All 87 engine tests passed. Three of 192 compiler tests still
require the private Episode 1 binding absent from the supplied inputs.
The ledger check reported the same P06.09 failure. No test was excluded.
Restore the authoring file in a private checkout and repeat the gate
before acceptance.

### P08 integration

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

### P09 integration

P19.18 is resolved. All four delivered preview surfaces agree on caption and leading glyph. Only the restricted director phrase is available before reveal. The session keeps operation addresses separate from the world and drops them on restart or close. Image loading through the final app service graph remains open.

### P10 integration

The app image adapter shares one lazy loader and binds slots by title. Three local pack cases and four session photo cases cover replacement, sizing and reveal limits. Three clip-source cases cover independent ranges, unknown lengths and stale editions. The focused media suite passed 23 cases including the three image and three clip cases. Final app installation, P18.25 and phone playback are pending.

### P11 integration

The P11 media overlay passed 30 chat cases and two private app probes. The earlier 23 media cases remain separate evidence. One probe verified native avatar requests at 96 and 80 pixels and the other verified session-bound audio authorization. Mounted controls use recording services. Physical playback, application installation, approved references, default transcript preferences and the debug menu remain unverified.

A later combined check covered seven session photo cases, three mounted photo bubble cases, five mounted voice cases and the app audio probe. These counts overlap the earlier runs. Media sender labels now respect anonymous callers. Pause disables retained controls and the same active owner works again on resume.

### Additional verification after P12.25

The scoped run passed 61 cases across 32 suites, including all 49 synthetic frame comparisons. Four stale forward and document actions failed against the previous branch and passed with the replacement guards. Three cases covered loop ownership. The page tests measured A4 layout, scale, duplicate lines and template changes. A separate eight-case photo run checked late receipt registration, rewind, status replacement and close. That run overlaps one conversation case.

The actual Coil cache peaked at 491,520 of 503,316 bytes with 20 memory hits during 200 actions. The test simulated a small memory class and triggered retention directly. All 64 opened streams closed. These numbers exclude decoder temporaries. The viewer lifecycle, device playback, approved references and the title binding required by the gate remain outstanding.
