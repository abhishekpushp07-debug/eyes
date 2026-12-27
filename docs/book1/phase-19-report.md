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

In the installed album, the first picture did not match the offered
file. After a swipe, opening the second picture’s details reported one
read. The watcher reviewed 13 swipe frames and the final page. The
initial panel left part of the placeholder badge exposed. Moving the
details above the page dots kept the badge and both panels legible.
All six album and page comparisons matched with zero changed pixels.

The image draw call takes the same frozen metadata as the image slot.
Polygon targets copy their coordinates into a persistent list. The
compiler reported stable inputs for both region displays and the image
draw call. The mutation check cleared the caller’s list and replaced
the vertices without disturbing the original hit target.

The two document templates passed all four fresh comparisons covering
normal and double zoom. The other six file checks cover text order,
template resolution, alias mutation and replacement.

### Checks on the installed conversation

A counted forward links only to a unique declared source thread with
revealed messages. An ambiguous or missing source stays inert. The
current format carries no message range. The card opens the latest
revealed message explicitly, even when a saved scroll position exists.
The card previews lines only when the revealed prefix matches the count.
A list of named items keeps the punctuation inside each title.

A document needs an explicit asset identifier on the revealed message.
The query checks the current episode, the exact message instance, the
matching document declaration and any required pin. It releases the
template, page count and at most two lines of the first page. The chat
sheet keeps the filename and uses the files module to draw the excerpt.
The filename alone authorizes no preview. A full document viewer belongs
to the later Files phase. The practice episode has no typed attachment
for this path, so the installed test supplies its own two-page document.

The card displayed the page count. The reviewer then opened the
installed sheet and checked the 360 × 133 px preview with the Files
renderer. Exactly two lines appeared. The third line and the second
page remained absent.

Both the contact and group pages lead to the shared gallery. The
photo, voice and file viewers offer “Show in chat”. Before jumping,
the gallery checks that the selected row still belongs to the active
conversation. Installed text, attachment and ride rows use the same
registry for rendering and sizing.

An installed image can expose a labelled region only when its revealed
asset matches the active interaction. Choosing one label submits that
region once. Moving to a different page, losing focus or retaining a
button after the choice resolves cannot select another region.

A quoted attachment uses its exact revealed message. A replay with the
same sequence number cannot display the old caption.

A memory trim keeps the currently visible thumbnails and the full
viewer image. A shared key stays visible until its last handle closes.
Trimming before the first request leaves the image store uninitialised.

### Changes to earlier measurements

The cache counters use different scopes and cannot be added. Native memory
figures above come from the current merged code. The three episode voice
entries are placeholders even though the test envelope has measured peaks.
That envelope belongs only to the one-second test fixture.

### Joined checks on 25 December

At `fa17fabe`, 51 chat tests in 18 suites passed without skips, including
the conversation and typing checks reported in Phases 17 and 18. Two sizing
checks passed and the three unchanged WebP cases retain their prior results.
P19.02 now exercises the actual prefetch path in place of a test-only
prefetch model. Removing either the thumbnail or viewer cache guard failed
its own request count. Restoring both passed the same two-row check.

The earlier P19.03 run covered 21 cases. The latest 15 cover the resolver,
replay fixture, retries and four placeholder images. Bypassing the pack hash
check let a foreign pack resolve artwork. Both session artwork methods passed
again with the hash check restored. The release brief check remains in the
earlier component run.

The installed document check caught a copied message used as the visible
instance. The text preview check caught a leaked third line. All three
document identity checks and both line-limit checks passed after restoration.

### Files and results by pocket

Kotlin names omit the file extension. The changed files cover this
integration and include shared code when two pockets depend on it.
In the 24 December baseline, 201 distinct test methods passed in 88 suites.
A method can cover several scenarios or images. Suites shared by two
pockets count once in that total. Later targeted checks are recorded
separately above. The last column gives the passing
method count and an observation from that pocket. The phase gate
and final reference comparisons are recorded separately.

| Pocket | Changed files | Checks | Results |
| --- | --- | --- | --- |
| P19.01 | `ImageSlot`, `AppImages`, `SessionAvatars`, `AvatarSessionThreadListTest`, `ChatImageErrors`, `ImageFailureCallbackTest`, `SessionPhotoBubbleTest` | `PackFetcherTest`, `PackImageDecodeTest`, `PackImageRetentionTest`, `PackSourceImageTest`, `ImageFailureCallbackTest`, `SessionPhotoBubbleTest` | 18 passed. 32 × 24 decode. The second open hit memory. Disk caching was off. |
| P19.02 | `Sizing`, `SessionPhotoPrefetchTest` | `SizingTest`, `WebpBoundsTest`, `SessionPhotoPrefetchTest` | 6 passed. Two revealed rows sharing an image requested one 320 × 224 thumbnail and one viewer decode. A 36 dp avatar used 72 × 72 pixels. |
| P19.03 | `ArtPlaceholder`, `ArtPlaceholderView`, `PackArtwork`, `SessionArtwork`, `RevealedArtwork` test support | `ArtPlaceholderShotsTest`, `SessionArtworkTest`, `RetryArtworkTest`, `RevealedArtworkTest` | 15 passed. The registered session and the replay fixture share the same resolver. Four references cover two ratios and two themes. Release renders zero brief labels. |
| P19.04 | `PhotoBubble`, `PhotoBubbleView`, `SessionPhotos`, `PhotoPage`, `PhotoBubbleShotsTest`, `SessionPhotosTest`, `SessionPhotoBubbleTest` | `PhotoBubbleShotsTest`, `PhotoBubbleTest`, `SessionPhotosTest`, `SessionPhotoBubbleTest`, `PhotoReceiptTest`, `PhotoLateReceiptTest` | 18 passed. 5 images cover loaded and pending photos. The corrected time backing measured 7.81 to 1. |
| P19.05 | `PhotoViewer`, `ViewerGestures`, `ViewerCoverage`, `LiveAttachment`, `PhotoViewerShotsTest`, `PhotoCompositionTest` | `ZoomStateTest`, `PhotoViewerShotsTest`, `PhotoCompositionTest` | 10 passed. 3 viewer images. Opening and closing the overlay caused 0 extra bubble compositions. Replacing a viewer kept the conversation covered until the last viewer closed. |
| P19.06 | `AlbumView`, `AlbumControls`, `LiveAttachment`, `PictureRead`, `AlbumShotsTest`, `AlbumDetailsTest` | `AlbumShotsTest`, `AlbumTest`, `AlbumDetailsTest` | 4 passed. 6 images cover 2, 3, 4 and 6 tiles plus a scan and a screenshot. In a 2-page album, only the second page matched the offered file. A retained tap after a swipe made 0 changes. |
| P19.07 | `Regions`, `RegionOverlay`, `RegionListener`, `PhotoViewer`, `LiveAttachment`, `InstalledRegionsTest` | `RegionsTest`, `PackedRegionsTest`, `InstalledRegionsTest` | 8 passed. The viewer accepted one matching region. A stale callback, lost focus and a different page all yielded 0 selections. 3 shapes at 1× and 2.5× zoom. The inverse transform stayed within 0.5 px. Clearing the source left the displayed polygon unchanged. |
| P19.08 | `SessionVoice` | `ClipPlayerTest`, `ClipLifecycleTest`, `PackDataSourceTest`, `PackSourceClipTest` | 16 passed. 6 transport, 3 lifecycle, 4 data source and 3 pack source checks. |
| P19.09 | `VoiceBubble`, `VoiceBubbleView`, `VoiceBubbleShotsTest`, `SessionVoiceTest` | `VoiceBubbleTest`, `VoiceBubbleShotsTest`, `VoiceCompositionTest`, `ReservedVoiceTest`, `SessionVoiceTest` | 11 passed. 4 images. 60 position updates caused 0 extra content compositions. A 40% seek on 38 seconds reached 15.2 seconds. |
| P19.10 | No source change | `VoiceWaveformTest`, `PackedWaveformTest` | 3 passed. 2 missing-peak forms returned the same waveform. A different clip or duration changed it. |
| P19.11 | `Transcript`, `TranscriptView`, `TranscriptShotsTest` | `TranscriptShotsTest`, `TranscriptTest` | 3 passed. 2 images cover the 3-line transcript and its disabled state. Matched outer quotes disappeared while inner quotes remained. |
| P19.12 | `ForwardCard`, `ForwardCardShotsTest`, `ForwardCardTest`, `LiveAttachment`, `LiveForward`, `LiveForwardTest` | `ForwardCardShotsTest`, `ForwardCardTest`, `ForwardReplacementTest`, `LiveForwardTest` | 8 passed. 3 images cover both directions and a 2-item bundle. The installed bundle showed 2 earlier lines and opened the latest revealed message. A retained tap after focus left opened 0 routes. |
| P19.13 | `DocCard`, `DocCardView`, `EventRow`, `LiveAttachment`, `Revealed`, `MediaPreviewQuery`, `ChatServices`, `InstalledDocumentPreviewTest`, `DocCardShotsTest` | `DocCardShotsTest`, `DocCardTest`, `DocumentReplacementTest`, `InstalledDocumentPreviewTest` | 8 passed. 3 images cover the typed preview, both directions and a long name. The installed sheet received 2 lines after a tap. Stale rows and a matching filename alone revealed 0 lines. |
| P19.14 | `TypedPage`, `TypedPageView`, `TypedPagePreview`, `PlayPhone`, `TypedPageShotsTest`, `TypedPageTest` | `TypedPageShotsTest`, `TypedPageSemanticsTest`, `TypedPageTest`, `TypedPageReplacementTest`, `InstalledDocumentPreviewTest` | 10 passed. 4 images cover 2 templates at 1× and 2×. Caller edits could not alter the displayed lines. |
| P19.15 | `LocationCard`, `LocationCardShotsTest` | `LocationCardShotsTest`, `LocationCardTest` | 3 passed. 3 images cover 2 generated labels and a supplied image. |
| P19.16 | `RevealedRides`, `RideCard`, `RideCardView`, `RideCardShotsTest`, `RideCardTest` | `RideCardShotsTest`, `RideCardTest`, `RideCompositionTest`, `MediaReplacementTest` | 8 passed. 3 images follow the initial share and 2 updates. A sibling row registered 0 extra compositions. |
| P19.17 | `ChatLoopAssets`, `SessionLoops`, `LoopClip`, `LoopMetadata`, `LoopClipView`, `LoopSessionTest`, `LoopMetadataTest`, `LoopRuntimeReplacementTest` | `LoopClipTest`, `LoopSessionTest`, `LoopMetadataTest`, `LoopRuntimeReplacementTest` | 11 passed. API 27 used a still frame. Among 2 visible loops, at most 1 played. |
| P19.18 | `MediaLines`, `SessionMediaLines`, `QuotePreview` | `MediaPreviewsTest`, `MediaLinesTest`, `SessionMediaLinesTest` | 5 passed. 13 preview cases include a 38-second voice note. Captions survived without template expansion. |
| P19.19 | `MediaGrid`, `MediaGridView`, `LiveMediaGrid`, `MediaGridShotsTest`, `MediaGridCompositionTest`, `MessengerInfo`, `RouteHost`, `MessengerScreen`, `PhotoViewer`, `GalleryNavigationTest` | `MediaGridShotsTest`, `MediaGridTest`, `MediaGridCompositionTest`, `MediaLayoutTest`, `GalleryNavigationTest` | 10 passed. 3 images cover 7 photos, 2 files and the empty tab. The installed gallery opened the photo and returned to its exact message once despite a repeat tap. |
| P19.20 | `BodyRenderers`, `RegisteredBody`, `MediaBodyServices`, `LiveAttachment`, `MediaReservation`, `InstalledBodies`, `InstalledBodiesTest`, `ChatServices`, `MessageGraphics` | `BodyRenderersTest`, `RegistryCompositionTest`, `MediaSlotCaptionTest`, `MediaReservationTest`, `InstalledBodiesTest` | 8 passed. 9 registered kinds, 1 unknown fallback and 1 rejected duplicate. The host exposes one registry. All 9 installed entries resolved separately from the fallback. |
| P19.21 | `NativeImageBudgetTest`, `PackImageRetentionTest`, `PackImageStore`, `SessionPhotos`, `AppImages`, `PlayPhone` | `ImageMemoryTest`, `NativeImageBudgetTest` | 5 passed. 200 opens. The measured cache peak was 491,520 bytes against a 503,316-byte limit. |
| P19.22 | `AssetUnavailableView`, `ChatImageErrors`, `AssetFailureCompositionTest`, `ImageFailureCallbackTest` | `AssetFailuresTest`, `AssetFailureCompositionTest`, `ImageFailureCallbackTest` | 4 passed. 9 kinds × 3 faults produced 27 reserved cards with 1 diagnostic each. |
| P19.23 | `MediaAccessibilityView`, `MediaA11yCompositionTest` | `MediaA11yTest`, `MediaA11yCompositionTest`, `PackedPhotoAccessibilityTest`, `MediaWordsCompositionTest` | 7 passed. 1 named active region was selectable. Its hidden and inactive counterparts produced 0 labels. |
| P19.24 | `MediaSessionFixture`, `MediaShotFixture`, `MediaTokens`, `MediaShotsTest` | `MediaShotsTest`, `ReleaseGalleryTest` | 3 passed. 22 images include all 6 episode picture slots and 1 voice note. |
| P19.25 | `docs/book1/phase-19-report.md` | Phase gate | Passed on `b861f6dd` in 24 min 26 s. |

## Earlier component measurements

The earlier isolated harness produced these measurements. Some checks
overlap the integrated tests above. The earlier memory test tracked
allocated arrays, including the full viewer buffer.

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
| Synthetic comparisons | 49 local captures, 13 shot tests | 45 chat and 4 typed-page images from the isolated harness |
| Placeholder slot | Eight additional private captures | Two aspect ratios, light and dark, with and without development guidance |
| Timeline voice controls | 48 dp minimum height | 56 dp reservation at 1.3× font scale, with caption below |
| Compiled mini assets | 3 media files, 64 waveform levels | Both WebPs and the mono Ogg were read. The optional JSON stayed outside the packaged media. |
| Synthetic release metadata | 3 resolved references | A local synthetic operation sequence passed the compiler resolver, codec and reader with no placeholder or development brief. |

Four checks covered the preview reader and replay boundary. The reader
selected a revealed item by episode, thread and sequence. Artwork also
required the operation and page. A nested reply could not borrow the
address of a photograph later in the same step.

Seventeen playback, range and image cases covered bounded reads,
replacement and cancellation. A late callback could not resume a
replaced clip. A separate app probe verified native avatar requests at
96 and 80 pixels. Another verified session-bound audio authorization.

The earlier 61-case run across 32 suites included all 49 synthetic
comparisons. Four retained forwarding and document actions failed
against the previous revision and passed with replacement guards.
Three checks exercised loop ownership. Eight photo checks covered
late receipt registration, rewind, status replacement and close.

## Device checks

Physical playback remains pending-device. Use the
[fixture clip and listening procedure](../../titles/_fixtures/mini/assets/README.md)
on a phone. Check play, pause, seek, replacement and pitch at 1×, 1.5×
and 2×. Record focus loss, headphone removal and background playback
separately, with the phone model and Android version.

## Independent review record
- P19.01 · 18 passed, 32 × 24 px, disk cache off · 1 checked, 2 watched
- P19.12 · 8 passed, 3 images, 2 directions · 1 checked, 2 watched
- P19.13 · 8 passed, 3 images, 2 directions · 1 checked, 2 watched

## Source integration inventory

On `bb08c778`, 0 of 762 production files were unreferenced by other production files. None belonged to Phase 19.
The compiler counted total, skippable and unstable composables in that order. The results were app 23/23/0, chat 173/133/0, files 2/2/0, phone 65/56/0.

## Integrated phase check

[GitHub run 51715257982](https://github.com/abhishekpushp07-debug/eyes/actions/runs/51715257982) passed on `b861f6dd` in 24 min 26 s. The ledger check, compiler checks,
reference comparisons and title simulations passed. Worker 1 checked and worker 2 watched.
Voice playback on a phone remains pending.

## P19.24 · Development placeholder comparison

27 December 2026 · [Joined run ce0e1272](https://github.com/abhishekpushp07-debug/eyes/actions/runs/52146242118). The historical result above is not a current pass. All 22 frames were observed. The six missing-image passage pairs failed at 412 dp, three pairs per theme. The other 16 matched, including the same passages with fixture images. One MediaShotsTest failure reached ledgerCheck, with zero missing MediaShotsTest results.

The first light pair differed at 7,110 pixels. Within the two sampled note regions the reference contained 3,409 and 3,295 ink pixels. The actual count was 433 and 404, one band each. The [earlier drawing implementation](https://github.com/abhishekpushp07-debug/eyes/actions/runs/52143844613) also failed only the six missing-image frames.

The six references date to [00f0c052](https://github.com/abhishekpushp07-debug/eyes/commit/00f0c05247d13a4df9ac43e8a73e0b91ac46f724). The [next eight commits through fcdd852a](https://github.com/abhishekpushp07-debug/eyes/compare/00f0c05247d13a4df9ac43e8a73e0b91ac46f724...fcdd852a740917cc67e79028765964330b61995f) changed the compiler's image text selection without changing the media test or those references. The compiler now selects a player-facing description or public label. The implementation at 317af5c1 already included this change. Restoring its drawing code cannot restore the earlier compiler inputs.

An independent SDK 37 probe with synthetic 240 × 180 px cards produced one and three lines with identical 69 px text space and 8 px timestamp clearance. That supports a text difference as a possible cause. It does not identify text in any reference. E and D should verify the six ordered public inputs and label bounds privately before a reference decision. Retain the original comparisons, release protections and accessibility checks.
