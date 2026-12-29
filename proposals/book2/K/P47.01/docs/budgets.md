# Budgets · edition 2 draft 1

Proposed in [ADR-0019](decisions/ADR-0019-budgets-II.md). No measurements or approvals.
A number is a maximum unless qualified. A dash means no comparator, never zero or a pass.
A star marks a missing check. Keep every raw reading with its run ID and original unit.

## Book 1 targets

Floor device: 4 GB RAM, 60 Hz, Helio G85 or Snapdragon 680 class. Reference device: 8 GB RAM, 120 Hz, Snapdragon 7 series class. Numbers are targets set by this plan; each is measured in the named phase and changed only by ADR.

P47.02 adds Lite for a low-memory flag or at most 3 GB. Retain Mid between Floor and Reference.
Keep base and effective tier separate. Effects may step down with battery saver.
“same” repeats the Floor cell's full scope. The JVM / floor pairs do not set Reference timings.
Shared host and package checks apply once, independent of device. Never start 3D on Lite.

| Budget | Lite | Floor | Mid | Reference | Measuring pocket | Phone key |
| --- | --- | --- | --- | --- | --- | --- |
| Cold start to first hub frame | — | 700 ms | — | 400 ms | P13.25, P25.07 | coldMs |
| Open a title to its lock screen | — | 900 ms | — | 500 ms | P13.10, P25.07 | lockMs |
| Chat scroll, frame time P95 | — | 16.6 ms | — | 8.3 ms | P25.07 | scrollP95Ms |
| Janky frames in scripted scroll | — | 1 percent | — | 0.5 percent | P25.07 | jankPercent |
| Touch to visible response | — | 1 frame | — | 1 frame | P12.09 | touchFrames |
| Memory (PSS) in a chat | — | 180 MB | — | 220 MB | P25.08 | chatPssMb |
| Memory (PSS) with 3D viewer open | — | 260 MB | — | 320 MB | P25.08 | viewerPssMb |
| Engine: apply one input (JVM) | — | 2 ms P95 | — | same | P07.15* | — |
| Pack decode and verify (JVM / floor) | — | 15 ms / 30 ms | — | same | P06.22 | decodeMs |
| Save load, mid-episode (JVM / floor) | — | 40 ms / 80 ms | — | same | P10.08 | loadMs |
| Search a whole season | — | 10 ms | — | same | P21.03 | — |
| Base download, arm64, no title media | — | 15 MB (3D stack at most 6.5 MB) | — | same | P13.22, P25.09 | — |
| Episode pack, script only | — | 60 KB compressed | — | same | P06.22, P25.09 | — |
| Episode media, average | — | 8 MB | — | same | P06.10 | — |
| Robot campaign, 24,000 runs | — | 0 faults, 0 dead ends, under 90 s on CI | — | same | P11.25, P25.04 | — |
| Absolute hub PSS delta on return | — | 10 MB | — | 10 MB | P25.08 | returnMb |

Asset limits: photograph WebP, longest side 2048 px, 450 KB; depth map half resolution, 8-bit; voice Opus mono, 48 kbps; cue 120 KB; model glTF binary, 20,000 triangles, 1 MB.

P37.01 also requires the stricter model delivery cap of 700 KB, three materials and 1024 px textures.
Use P21.03 for the JVM median under 10 ms on a three-term query across 5,000 messages.
Preserve the P17 scroll, P24 viewer and P25 campaign routes. P07.15 still needs a per-input timer.

## Phone runs

P47.22 keys connect these proposals to the dry plan. Late frames exceed one refresh interval.
Use the worst part where the task specifies a limit per part. Keep device, build, date and run ID
for each observation. Compare each physical phone separately. Do not score a diagnostic without a target.

| Budget | Lite | Floor | Mid | Reference | Measuring pocket | Phone key |
| --- | --- | --- | --- | --- | --- | --- |
| Search typing, ms | — | — | — | — | P25.07 | typingMs |
| Compare peak, bytes | — | — | — | — | P25.07 | comparePeakBytes |
| Effects frame, ms | — | — | — | — | P25.07 | effectsFrameMs |
| 3D viewer load, ms | — | — | — | — | P25.07 | viewerLoadMs |
| Recorder late frames | — | 2 | — | — | P27.24 | recorderLate |
| Recorder caption recompositions between arrivals | 0 | 0 | 0 | 0 | P27.24 | recorderCaptionChanges |
| Recorder memory change, runs 1 and 10, MB | 2 | 2 | 2 | 2 | P27.24 | recorderGrowthMb |
| Call layer arrival, frames | 2 | 2 | 2 | 2 | P28.24 | callFrames |
| Call late frames | — | 2 | — | — | P28.24 | callLate |
| Call ringing recompositions | 0 | 0 | 0 | 0 | P28.24 | ringChanges |
| Call layer to audio, ms | — | 80 | — | — | P28.24 | callAudioMs |
| Zoomed page pinch, late frames | — | 2 | — | 0 | P31.24 | paperLate |
| Zoomed page to sharp render, ms | 150 | 150 | 150 | 150 | P31.24 | sharpMs |
| File to first page, ms | — | <200 | — | — | P31.24 | firstPageMs |
| Forensics late frames per part | — | 2 | — | 0 | P32.23 | loupeLate |
| Recompositions while moving the loupe | 0 | 0 | 0 | 0 | P32.23 | loupeChanges |
| Stream window late frames | — | 3 | — | — | P33.24 | streamLate |
| Chat recompositions caused by window motion | 0 | 0 | 0 | 0 | P33.24 | streamChatChanges |
| Case board late frames per part | — | 2 | — | — | P34.23 | caseLate |
| Case board memory growth, runs 1 to 10, MB | 2 | 2 | 2 | 2 | P34.23 | caseGrowthMb |
| Busiest thread first frame, ms | — | 250 | — | — | P35.24 | seasonThreadMs |
| Season history in memory after each step, MB | — | — | — | — | P35.24 | seasonHistoryMb |
| Picture micro preview, frames | — | 1 | — | — | P36.24 | previewFrames |
| Decoded picture, ms | — | 120 | — | — | P36.24 | pictureMs |
| Scene depth, frame cost | — | frame budget or shed | — | — | P36.24 | sceneFrameMs |
| Two live objects, added MB | — | — | — | <110 | P37.24, P37.14 | pairMb |
| Preloaded object state switch, ms | — | 120 | 120 | 120 | P37.24 | objectSwitchMs |
| Voice reveal to first sound, warm, ms | 80 | 80 | 80 | 80 | P38.24 | warmVoiceMs |
| Guidance on versus off, frame delta, ms | — | — | — | — | P40.24 | guidanceDeltaMs |
| Language switch to every visible row, ms | — | 300 | — | — | P42.24 | languageMs |
| Verify 12 MB in background, ms | — | 600 | — | — | P43.24 | verify12MbMs |
| Delivered episode first open, verified to first line, ms | — | — | — | — | P43.24 | deliveredOpenMs |
| Cold start with services versus Book 1, ms | — | <40 | — | — | P45.24 | servicesDeltaMs |
| Dropped frames during store connection | 0 | 0 | 0 | 0 | P45.24 | storeDrops |
| Profile cold start, ms | — | — | — | — | P47.07 | profileColdMs |
| Profile first open, ms | — | — | — | — | P47.07 | profileFirstOpenMs |
| Stress chat frame P95, ms | 16.6 | 16.6 | — | 8.3 | P47.16 | stressChatP95Ms |
| Stress board, ms | — | — | — | — | P47.16 | stressBoardMs |
| Stress search, ms | — | — | — | — | P47.16 | stressSearchMs |
| Stress papers, ms | — | — | — | — | P47.16 | stressPapersMs |
| Stress scene, ms | — | — | — | — | P47.16 | stressSceneMs |
| Stress recording, ms | — | — | — | — | P47.16 | stressAudioMs |
| Battery drain in standard mode | — | — | — | — | P47.19 | standardDrain |
| Battery drain in lighter mode | — | — | — | — | P47.19 | lighterDrain |
| Clip tap to first moving frame, ms | — | 600 | — | 300 | P48.24 | firstFrameMs |
| Finger lift to exact frame, ms | — | 300 | — | 150 | P48.24 | seekMs |
| Step back across a key frame, ms | — | 200 | — | 100 | P48.24 | stepBackMs |
| Dropped frames per minute | 3 | 3 | 3 | 3 | P48.24 | droppedPerMin |
| Wrong printed frames in 50 seeks | 0 | 0 | 0 | 0 | P48.24 | wrongSeeksOf50 |

Also require Reference P95 within one display interval for recorder, call, stream and each case part
(P27.24, P28.24, P33.24, P34.23). For P36.24 shed depth without a visible jump.
P35.24 also reuses the Book 1 lock, scroll and search budgets. P43.24 times a copied pack
against the base separately. Verification time excludes first open. The index cap below covers
only the index. Neither verification nor index limits supply targets for the wider observations.
P40.24 requires guidance percentiles within measured noise. P47.07 needs paired profile runs.
P47.19 retains both drain readings, brightness and screen time. Keep diagnostics unscored until
their comparator and collection method are settled. The Lite stress chat target comes from P47.16.

## Shared checks

These limits do not vary by tier. Keep each route's own evidence even when a phone also reports the value.

| Budget | Limit | Measuring pocket |
| --- | --- | --- |
| Stored result | <6 KB | P35.04 |
| Whole save before compression, five complete plus one in progress | <48 KB | P35.04 |
| Bound campaign | 24,000 seasons, zero faults and dead ends, <120 s on CI | P35.16, P50.04 |
| Micro preview | 32 bytes | P36.04 |
| Arrival notifications | 1 per title per day, 3 across titles | P39.06 |
| Usage queue | 256 KB, 200 batches, 7 days | P46.06 |
| Raw telemetry retention | 30 days | P46.09*, P46.10* |
| Choice shares | at least 50 players, round to 5% | P46.10 |
| Season search index | <3 MB | P47.09 |
| Loaded cues | 6 MB ceiling, stress peak <6 MB | P47.11 |
| Heap delta after seasons 2 and 3 | 5 MB from season 1 | P47.17 |
| Frames drawn at rest in 5 s | 0 | P47.18 |
| Arm64 base with first script | 15 MB retained, ADR bound 18 MB | P47.20 |
| Episode video, small inside episode unit | 8 MB | P48.08 |
| Episode video, large in separate Wi-Fi unit | 24 MB | P48.08 |
| Opening film | 120 s, 12 MB | P48.20, P48.08 |
| Live decoders | 1 | P48.04 |
| Incremental compile (P49.02) | <300 ms | P49.24, P49.02 |
| Clean compile | <3 s | P49.24 |
| Route to a reachable line | <2 s | P49.24 |
| Reach check on save | <1 s | P49.24 |
| Check | <60 s | P49.24 |
| Storyboard of one episode | <120 s | P49.24 |

Keep both campaigns. The second covers all six episodes on bound packs and includes the beta rerun.
The large video unit is optional and never requested by Lite. P46.09 and P46.10 still need proof of expiry.
The six tool timings run on the builder machine class. Record CI results separately.

## External limits · Google Play

[Android vitals](https://developer.android.com/google/play/vitals) read 2026-12-29.
Stay below each applicable threshold. These are published limits only. No store results were read.

- User-perceived crashes affect 1.09% of daily active users at the overall threshold and 8% per phone model.
- User-perceived application not responding (ANR) affects 0.47% overall and 8% per phone model.
- P47.24 rehearses local session shares. Its denominator differs from daily active users.
  A local watchdog, session share or automated pre-launch report cannot establish a store rate.

The games memory thresholds are a preview. Track daily P90 over a rolling seven days.
Here 1 GB equals 1024 MB. For API 33 and later use anonymous RSS plus swap in GB.
The bands use usable RAM in MB, independent of rendering tier. Lower bounds are inclusive.
For foreground, user-perceived services and background respectively the thresholds are

- 3200 to below 4800 MB — 2.25 / 2 / 2 GB
- 4800 to below 6800 MB — 2.75 / 2.5 / 2.5 GB
- 6800 to below 9216 MB — 3.5 / 2.75 / 2.75 GB
- 9216 to below 14336 MB — 4 / 3.2 / 3.2 GB
- 14336 to below 18432 MB — 5 / 3.5 / 3.5 GB

No cached or out-of-band RSS threshold is assumed. For API 36 and later, bitmap thresholds
across all tiers are 200 MB for user-perceived services, 200 MB in background and 400 MB cached.
No foreground bitmap limit is listed. P47.05 cache sums and P25.08 PSS cannot measure these rates.
External monitoring and a fresh policy check are open.
