# Phase 19: Chat IV: photographs, voice notes, documents and other attachments

**Goal.** Evidence in this game is mostly media: a photograph whose corner matters, a voice note with a drill in the background, a typed judgment. Build the pipeline that loads them from packs without stalling a frame, the bubbles that show them, the viewers that let the player look closely, and placeholders good enough that the game is playable before a single real picture exists.

**After this phase.** Every media message of Episode 1 renders: six photographs (as labelled placeholders until art arrives, or as real images when present), one voice note that plays with a waveform and a transcript, forwarded bundles, a shared-ride card and a document card. A photograph opens full screen with pinch zoom and its file details.

**Exit gate**

- All media bubbles and viewer states match their goldens
- Opening and closing the photo viewer recomposes no conversation row; image cache hit on second open (counters)
- A missing or corrupt asset shows a placeholder and logs a diagnostic, never a crash (fault-injection test)
- Voice note plays, pauses, seeks and changes speed on a device with the fixture clip (pending-device)
- Image memory cache stays within its budget across 200 opens (measured on the JVM with a fake decoder)

**Reads.** Part 6 (memory budgets, asset limits), docs/assets.md, Part 7.10 (media tags), Law 8, Law 9

## P19.01 [U] :media: Image loading from packs

Depends on: P18.25, P10.21

Files:
- `media/src/main/kotlin/studio/media/image/ImageSetup.kt`
- `media/src/main/kotlin/studio/media/image/PackFetcher.kt`
- `media/src/test/kotlin/studio/media/PackFetcherTest.kt`

One Coil `ImageLoader` for the app, created in the graph: no network components and no disk cache (assets are local files), a memory cache sized to 12 percent of the app's memory class on the floor tier and 20 percent on the reference tier, hardware bitmaps on, crossfade off by default. `PackFetcher` resolves the URI scheme `pack://<titleId>/<assetId>` to a stream from `PackSource.openAsset`, so UI code never sees a file path or an `AssetManager`. Decoding happens off the main thread at the size the layout asks for, never larger. The loader fills the `ImageSlot` of `PhoneHost`; modules that draw images depend on the slot, not on Coil.

Contract:
```kotlin
interface ImageSlot { @Composable fun Image(asset: AssetRef, sizePx: IntSize, modifier: Modifier, contentDescription: String?) ; fun prefetch(asset: AssetRef, sizePx: IntSize) }
```

Done when:
- [JVM] PackFetcherTest under Robolectric: a `pack://` URI for a fixture WebP decodes at the requested size; an unknown asset id yields an error result, not an exception; no request touches the network stack

## P19.02 [S] :media: Decode sizes and prefetch

Depends on: P19.01

Files:
- `media/src/main/kotlin/studio/media/image/Sizing.kt`
- `media/src/test/kotlin/studio/media/SizingTest.kt`

Rules that keep memory flat. A bubble thumbnail is decoded at its exact pixel size on screen. The full-screen viewer decodes at the window size times the maximum zoom of 3, capped at the source size and at 4096 px on the long side. Avatars decode at 2 times their dp size. When a media row enters the lazy list's cache window, its thumbnail is prefetched; when a photograph message is revealed, the viewer-size decode is prefetched at low priority so the first open is instant. All sizes are rounded to a small set of buckets so cache keys repeat.

Done when:
- [JVM] SizingTest: the same photograph requested from two bubbles of slightly different widths maps to one bucket; viewer size never exceeds the cap; prefetch requests are issued once per asset

## P19.03 [U] :apps:chat: Placeholders for missing art

Depends on: P19.01, P06.11

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/media/ArtPlaceholder.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/ArtPlaceholderShotsTest.kt`

A title must be playable before its art is made. For an asset marked `placeholder` in a development pack, draw a card of the right aspect ratio: a quiet diagonal-hatched surface tinted from the asset id's hash, the kind ("PHOTO"), the sender and time, and in development packs only, the art brief text in small type so a tester knows what the picture will show. A corner label reads "PLACEHOLDER". Release packs cannot contain placeholders (the compiler refuses), and the renderer also refuses to draw brief text when the build is not debuggable, as a second lock on Law 9.

Done when:
- [SHOT] `ArtPlaceholderShots`: 4:3 and 3:4 placeholders with a long brief, in both themes
- [JVM] with the debuggable flag off the brief text is not composed

## P19.04 [S] :apps:chat: Photo bubbles

Depends on: P19.01, P17.14

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/media/PhotoBubble.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/PhotoBubbleShotsTest.kt`

A photograph in a conversation: the image fills a rounded rectangle at the size reserved in P17.14, with the time and ticks overlaid at the bottom right on a subtle gradient, an optional caption below inside the same bubble, and the forwarded label above when present. While loading it shows the surface colour, not a spinner. Tap opens the viewer with a shared-bounds transition; long press selects the message like any other. A photograph that is the source of a story pin is not marked in any way.

Done when:
- [SHOT] `PhotoBubbleShots`: landscape, portrait, with caption, forwarded, incoming and outgoing, loaded and loading states

## P19.05 [U] :apps:chat: The photo viewer

Depends on: P19.04, P12.06

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/media/PhotoViewer.kt`
- `apps/chat/src/main/kotlin/studio/apps/chat/media/ZoomState.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/ZoomStateTest.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/PhotoViewerShotsTest.kt`

Full-screen viewing on black. The image flies from its bubble to centre (shared bounds on one layer) and back on close. Gestures: pinch to zoom from 1 to 3 times around the pinch centre; drag to pan with edges clamped and a little rubber-band; double tap toggles between 1 and 2 times at the tap point; a vertical drag at zoom 1 dismisses with the image following the finger and the background fading. All gesture state is in `ZoomState`, a plain class with pure functions for clamp and fling targets, and is applied in `graphicsLayer`, so a 120 Hz gesture recomposes nothing. A top bar shows sender and time; actions are "Save as evidence" and "Info".

Contract:
```kotlin
class ZoomState(val contentSize: IntSize, val viewport: IntSize) { fun onGesture(centroid: Offset, pan: Offset, zoom: Float); fun settle(velocity: Velocity): SettleTarget }
```

Done when:
- [JVM] ZoomStateTest: pinch about a point keeps that point under the fingers; pan clamps at edges for three zoom levels; double tap zooms to the tap point
- [SHOT] `PhotoViewerShots`: fitted, zoomed with info panel, mid-dismiss

## P19.06 [S] :apps:chat: Albums and scans

Depends on: P19.05

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/media/Album.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/AlbumShotsTest.kt`

A message with several images (`[2 photos]`, `[screenshots]`, `[scans]`) shows a grid bubble: two side by side, three as one large and two small, four as a square grid, more than four with a "+n" tile. The viewer pages horizontally between them with a snap fling and page dots. Screenshots are drawn with the device-frame-free rounded corners of a screenshot; scans are drawn on a paper-coloured mat with a slight shadow line so they read as paper. Kinds come from the media tag; nothing else differs.

Done when:
- [SHOT] `AlbumShots`: grids of 2, 3, 4 and 6; a screenshot and a scan in the viewer

## P19.07 [U] :apps:chat: Regions on a picture

Depends on: P19.05, P06.05

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/media/Regions.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/RegionsTest.kt`

Bindings declare named regions on an image in coordinates from 0 to 1. Provide the mapping both ways between image coordinates and screen coordinates under any zoom and pan, and hit-testing with a slop of 12 dp for rectangles, circles and polygons; when regions overlap the smallest wins. The viewer exposes `onRegionTap(regionId)`; with nothing listening, taps do nothing and regions are invisible. A debug-only overlay outlines regions with their ids. This is the foundation of the compare tool and of pinning a detail of a photograph, and it never reveals where the regions are.

Done when:
- [JVM] RegionsTest: taps inside, on the edge within slop and outside each shape at zoom 1 and 2.5 with pan; overlapping regions resolve to the smaller; the mapping round-trips within half a pixel

## P19.08 [U] :media: Audio player for clips

Depends on: P19.01

Files:
- `media/src/main/kotlin/studio/media/audio/ClipPlayer.kt`
- `media/src/main/kotlin/studio/media/audio/AudioSlot.kt`
- `media/src/test/kotlin/studio/media/ClipPlayerTest.kt`

One Media3 ExoPlayer instance (core module only, no UI, no streaming modules) owned by the graph and created on first use. `ClipPlayer` plays a pack asset by id through a `DataSource` over `PackSource.openAsset`, exposes state as a flow (idle, loading, playing, paused, ended, error), position as a value read on demand, and supports seek and speeds 1, 1.5 and 2 with pitch preserved. It requests audio focus when it starts and pauses on focus loss, on headphones being unplugged and when the app goes to the background. It fills the `AudioSlot` of `PhoneHost`. Sound effects are not played through this player (Phase 23).

Done when:
- [JVM] ClipPlayerTest with a fake ExoPlayer facade: state transitions for play, pause, seek, end and error; background pause; starting a second clip stops the first
- [DEV] the fixture Ogg plays on a phone at all three speeds (pending-device)

## P19.09 [U] :apps:chat: Voice note bubble

Depends on: P17.14, P19.08

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/media/VoiceBubble.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/VoiceBubbleTest.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/VoiceBubbleShotsTest.kt`

A voice note: play or pause button, a waveform of about 40 bars that fills with the accent colour as it plays, the remaining time, a speed chip cycling 1, 1.5 and 2 times, and under it a "Transcript" toggle that expands the transcript text inside the bubble. The waveform is one `Canvas`; progress is read in the draw phase from the player's position so playback does not recompose the bubble. Dragging on the waveform seeks. Only one voice note plays at a time; starting another stops the first. For a title that sets it, transcripts are expanded by default (accessibility and silent play).

Done when:
- [SHOT] `VoiceBubbleShots`: idle, playing at 40 percent, transcript expanded, placeholder clip
- [JVM] VoiceBubbleTest with a fake player: sixty position updates cause zero recompositions; seek maps drag position to time

## P19.10 [S] tools: Waveform peaks

Depends on: P19.09, P06.10

Files:
- `tools/assets/peaks.py`
- `docs/assets.md`

A waveform needs loudness peaks, and decoding audio at run time just to draw 40 bars is waste. `tools/assets/peaks.py` (Python with ffmpeg available on the artist's machine) reads an Ogg file and writes `<name>.peaks.json`: 64 values from 0 to 255 and the exact duration in milliseconds. The compiler includes the peaks file in the asset's metadata when present. When absent, the bubble draws a deterministic pseudo-waveform from the asset id's hash and the script's stated duration, which is what placeholders use. Document the command in `docs/assets.md`.

Done when:
- [SIM] running the tool on the fixture clip writes a peaks file with 64 values
- [JVM] a voice bubble with no peaks file draws the same pseudo-waveform on every run

## P19.11 [S] :apps:chat: Transcripts

Depends on: P19.09

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/media/Transcript.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/TranscriptShotsTest.kt`

The transcript is the story text the script pairs with the voice note. Show it as plain text inside the bubble in the body-small style with the speaker's own quotation marks removed. A voice note without a transcript shows the toggle disabled with "No transcript" (the compiler warns). Search indexes transcripts as part of the message, so a word spoken in a voice note can be found by search and the result opens the note with the transcript expanded. For screen readers the transcript is read as the message content.

Done when:
- [SHOT] `TranscriptShots`: a three-line transcript expanded; the disabled state
- [JVM] the transcript text has no surrounding quotes

## P19.12 [S] :apps:chat: Forwarded bundles

Depends on: P17.14, P16.21

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/media/ForwardCard.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/ForwardCardShotsTest.kt`

`[forwarded: Court Room 6, 14 messages]` is a card, not text: a forward glyph, the source name and "14 messages", and when the source is a visible thread, the first two lines of the bundle in small type. Tapping opens the source conversation at the first message of the range when the binding identifies it, otherwise at its latest. A bundle forwarded to someone else by the player is an outgoing card with the same look. A forward of named items (`[forwarded: Stage, 16.02 · Stage, 19.31]`) lists the item titles.

Done when:
- [SHOT] `ForwardCardShots`: a group bundle with count, a two-item bundle, outgoing and incoming

## P19.13 [S] :apps:chat: Documents in a conversation

Depends on: P17.14

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/media/DocCard.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/DocCardShotsTest.kt`

A document message is a file card: a page glyph, the file name, its page count and kind, and a faint preview of the first lines when the document is a typed page. Tapping opens the document viewer of the files app (Phase 21); until then it opens a placeholder sheet with the file name. The `msg.media` event form (`sent a document`) and a `Doc` body use the same card. The card's width is fixed so that a file name of any length truncates in the middle, keeping the extension visible.

Done when:
- [SHOT] `DocCardShots`: a one-page typed document with preview lines, a long file name, incoming and outgoing

## P19.14 [U] :apps:files: Typed pages without a PDF library

Depends on: P06.07, P12.03

Files:
- `apps/files/src/main/kotlin/studio/apps/files/doc/TypedPage.kt`
- `apps/files/src/main/kotlin/studio/apps/files/doc/DocTemplates.kt`
- `apps/files/src/test/kotlin/studio/apps/files/TypedPageShotsTest.kt`

Documents in this game are structured text rendered natively, not PDF files: smaller, searchable, selectable line by line, and themeable. `TypedPage` draws a page of A4 proportion on the paper colour with a template chosen by the document's `template` id. Ship two templates: `plain` (system serif, normal margins) and `typewriter` (system monospace, a wide left margin, numbered paragraphs with a closing bracket after each number, a footer line). A title maps its own template ids to these with parameters (margins, numbering style, header text) in its manifest, which is how Tareekh gets its court-typed look without any court-specific code. Lines are individually addressable for selection and for targets.

Done when:
- [SHOT] `TypedPageShots`: the same six-paragraph text in both templates, at zoom 1 and 2
- [JVM] each rendered line exposes its index and text through semantics

## P19.15 [S] :apps:chat: Location pins

Depends on: P17.14

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/media/LocationCard.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/LocationCardShotsTest.kt`

A `[location pin]` message is a card with a stylised map tile and the place label. The tile is an image asset when the binding supplies one, otherwise a generated abstract tile (a few roads and blocks drawn from the label's hash in token colours) with a pin in the centre. No real map service is contacted and no coordinates are shown unless the script gives them. Tapping does nothing in Book 1; a maps app is a later phase.

Done when:
- [SHOT] `LocationCardShots`: generated tile with a short and a long label; with a supplied image

## P19.16 [S] :apps:chat: A shared ride that updates

Depends on: P17.11

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/media/RideCard.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/RideCardShotsTest.kt`

`ride.shared` creates a live card in the conversation: a car glyph, "Ride shared by" with the name, and a status line; each later `ride.update` event from the same sender changes the status line of that same card with a cross-fade and leaves a small timestamped trail of earlier statuses below it, newest first, at most three. The updates also raise notices like any item. The card is the one place where a later event changes an earlier row; implement it as a row whose content reads a small per-ride state keyed by sender, not by editing history.

Done when:
- [SHOT] `RideCardShots`: after the share, after one update, after two updates
- [JVM] an update recomposes only the card

## P19.17 [S] :apps:chat: Video loops

Depends on: P19.04

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/media/LoopClip.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/LoopClipTest.kt`

The `[video loop ...]` tag is a short silent moving image. Support it without a video player: an animated WebP asset of at most 2 MB and 6 seconds, drawn with `ImageDecoder` as an animated drawable on API 28 and later, looping while at least half visible and paused otherwise; on API 26 and 27, and under reduce motion, show the first frame with a small "loop" glyph. Memory for an animated image counts against the image budget; at most one loop animates at a time.

Done when:
- [JVM] LoopClipTest: on a simulated API 27 the static path is taken; scrolling the row off screen pauses it; two loop rows on screen animate only the more visible one

## P19.18 [S] :engine: Media in previews and notices

Depends on: P09.09, P16.02

Files:
- `engine/src/main/kotlin/studio/engine/query/MediaPreviews.kt`
- `engine/src/test/kotlin/studio/engine/MediaPreviewsTest.kt`

Complete the preview phrases for every body kind, from the lexicon with a leading glyph name the UI maps to an icon: photo, n photos, screenshot, scan, voice note with duration as m:ss, document with file name, forwarded messages with count or item titles, location with label, ride update with status, video loop. A caption, when present, follows the phrase. Used by the conversation list, notices, the shade and quoted replies, so all four always agree.

Done when:
- [JVM] MediaPreviewsTest: one case per kind; `[voice note, 0.38]` previews with duration 0:38; a captioned photo shows phrase then caption

## P19.19 [S] :apps:chat: A conversation's media, in one place

Depends on: P19.04, P16.12

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/media/MediaGrid.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/MediaGridShotsTest.kt`

From a contact's or group's info page, "Media" opens a three-column grid of the revealed photographs, scans and screenshots of that conversation, newest first, with voice notes and documents on two further tabs as lists. Tapping an item opens its viewer; from the viewer "Show in chat" jumps to the message. Only revealed items appear. The grid uses the thumbnail bucket so it shares cache entries with the conversation.

Done when:
- [SHOT] `MediaGridShots`: seven images; the documents tab with two files; the empty state

## P19.20 [S] :apps:chat: Message body renderers as a registry

Depends on: P19.04, P19.09, P19.12, P19.13, P19.15, P19.16, P19.17

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/media/BodyRenderers.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/BodyRenderersTest.kt`

Register every body renderer by kind in one `Registry` exposed through `PhoneHost`: text, photo, album, voice, forward, doc, location, ride, loop. The timeline asks the registry and falls back to the generic attachment placeholder for an unknown kind. A future title or phase adds a kind (a contact card, a poll, a payment request) by registering one renderer and one preview phrase, with no change to the timeline. The registry also supplies each kind's reserved-size function used by P17.14.

Done when:
- [JVM] BodyRenderersTest: all nine kinds resolve; an unregistered kind resolves to the placeholder with its reserved size; registering a duplicate kind fails with the kind named

## P19.21 [U] :media: Memory stays flat

Depends on: P19.02, P19.05

Files:
- `media/src/test/kotlin/studio/media/ImageMemoryTest.kt`
- `media/src/main/kotlin/studio/media/image/Trim.kt`

Prove the image pipeline cannot grow without bound. With a fake decoder that allocates tracked byte arrays, script 200 actions: scroll through a conversation with 40 photographs, open and close the viewer for 20 of them, zoom, open the media grid. Assert the memory cache never exceeds its configured size, viewer-size bitmaps are released within one second of closing the viewer, and a trim-memory signal empties everything except what is on screen. Wire `Trim` into the session holder's memory callbacks.

Done when:
- [JVM] ImageMemoryTest: peak tracked bytes at or under the cache budget plus one viewer image; after trim only visible thumbnails remain

## P19.22 [U] :apps:chat: Broken and missing assets

Depends on: P19.03, P19.08

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/media/AssetFailures.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/AssetFailuresTest.kt`

Any asset can be missing, truncated or not what its name says. Each renderer handles failure the same way: show the placeholder card for its kind with a small "unavailable" label, keep the reserved size, log one diagnostic with the asset id and reason through `Log` (no story text), and count it in a per-session counter the debug menu shows. A voice note that fails to load shows its transcript, already expanded. Nothing retries in a loop. The fault-injection test feeds every renderer a zero-byte file, random bytes and a file of the wrong type.

Done when:
- [JVM] AssetFailuresTest: 27 cases (nine kinds by three faults) each show the placeholder and log once, with zero exceptions

## P19.23 [S] :apps:chat: Describing pictures

Depends on: P19.04

Files:
- `apps/chat/src/main/kotlin/studio/apps/chat/media/MediaA11y.kt`
- `apps/chat/src/test/kotlin/studio/apps/chat/MediaA11yTest.kt`

A picture's description for screen readers is the binding's `alt` text. The art brief is never used as alt text, because it can describe what the player is meant to discover. Without alt text the description is "Photo from name" with the time. Regions with an `altLabel` are exposed in the viewer as a list of selectable items ("differences you can choose"), which is the accessible way to answer a compare question. Voice notes are operable with play, pause and seek actions, and the transcript is reachable without playing.

Done when:
- [JVM] MediaA11yTest: alt text present and absent cases; region labels listed in the viewer semantics; a development pack's brief text never appears in any semantics node

## P19.24 [S] :apps:chat: Media goldens

Depends on: P19.20

Files:
- `apps/chat/src/test/kotlin/studio/apps/chat/MediaShotsTest.kt`

Goldens of whole conversations containing each media kind with placeholders and with the small real fixture assets: the Episode 1 passages with the stage photographs, the ritual photograph and the voice note; the viewer over a conversation; an album; a document card with a typed page open in the placeholder sheet; `PhoneTall` in both themes and `PhoneSmall` at font scale 1.3 for the voice note and the album.

Done when:
- [SHOT] `MediaShots` verifies its goldens; count recorded

## P19.25 [S] :apps:chat: Phase 19 gate

Depends on: P19.21, P19.22, P19.24

Files:
- `titles/_fixtures/mini/assets/README.md`
- `docs/book1/phase-19-report.md`
- `docs/ledger.csv`

Add to the mini title three tiny original assets made for testing (a 64 by 48 WebP with visible corner marks, a second one with one corner mark moved, and a one-second Ogg tone) with a note of how they were made, so every media path has a real file to exercise. Report: goldens, memory test peaks, failure matrix, and the list of media in Episodes 1 to 6 with their placeholder status from the art and voice briefs. Tell the owner plainly: the game is now playable with placeholders, and what it will look and sound like depends on the art and voice he commissions from those briefs.

Done when:
- [BUILD] `gate` green
- [DEV] voice playback check on a phone (pending-device)
- [DOC] report with figures and the media list
