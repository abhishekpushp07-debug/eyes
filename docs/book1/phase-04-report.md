# Phase 04 · Story compiler front end

All six original scripts match their SHA-256 entries. Kotlin produced the same trees as the
six stored fixtures and a fresh reference parse of all eight scripts, including mini.
The original checker passed 149 checks with zero failures.

## Script parity

| Title | Episode | Physical lines | Nonblank | Unparsed | Items | Words | Messages | Pins | Proof prompts | Other choices | Options | Tree match |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|
| tareekh | 1 | 360 | 320 | 0 | 276 | 4850 | 143 | 6 | 4 | 14 | 43 | yes |
| tareekh | 2 | 210 | 195 | 0 | 157 | 3909 | 79 | 8 | 2 | 12 | 37 | yes |
| tareekh | 3 | 201 | 184 | 0 | 137 | 3618 | 52 | 8 | 6 | 10 | 46 | yes |
| tareekh | 4 | 254 | 230 | 0 | 180 | 5046 | 73 | 6 | 4 | 11 | 49 | yes |
| tareekh | 5 | 281 | 255 | 0 | 210 | 4878 | 60 | 3 | 4 | 11 | 44 | yes |
| tareekh | 6 | 248 | 222 | 0 | 186 | 4135 | 67 | 4 | 5 | 7 | 35 | yes |
| mini | 1 | 74 | 74 | 0 | 60 | 522 | 10 | 3 | 2 | 4 | 13 | yes |
| mini | 2 | 37 | 37 | 0 | 31 | 225 | 9 | 1 | 2 | 0 | 5 | yes |

## Tareekh and Part 7.9

| Measurement | Expected | Observed |
|---|---:|---:|
| Source lines | 1,554 | 1,554 |
| Unparsed | 0 | 0 |
| Messages | 474 | 474 |
| System lines | 131 | 131 |
| Pins | 35 | 35 |
| Choices | 90 | 90 |
| Options | 254 | 254 |
| Ledger lines | 14 | 14 |
| Branch blocks | 89 | 89 |
| Distinct expressions | 60 | 60 |
| Assigned flags | 69 | 69 |
| Threads | 26 | 26 |
| Speaker tokens | 26 | 26 |
| Bytes | 153,462 | 153,462 |
| Typed system lines / kinds | 72 / 29 | 72 / 29 |
| Narration lines / beats | 59 / 160 | 59 / 160 |
| Pin range / never right | P01–P35 / 20 | P01–P35 / 20 |
| Reply / card / proof / tool | 29 / 26 / 14 / 21 | 29 / 26 / 14 / 21 |
| GHADI / COMPARE / TALAASH / JIRAH | 7 / 3 / 8 / 3 | 7 / 3 / 8 / 3 |
| Commit / retry / patience | 56 / 21 / 13 | 56 / 21 / 13 |
| Say label / quoted / none | 83 / 3 / 168 | 83 / 3 / 168 |
| Outcome segments | 407 | 407 |
| Message / continuation / delayed / player | 173 / 23 / 6 / 22 | 173 / 23 / 6 / 22 |
| System / narration / foreign speaker | 11 / 158 / 14 | 11 / 158 / 14 |
| Quoted separators | 2 | 2 |
| Ledger pages / pages in Episode 2 | 5 / 0 | 5 / 0 |
| Meter controls | M+ / M- | M+ / M- |
| Chat / group / unknown number / Files | 21 / 3 / 1 / 1 | 21 / 3 / 1 / 1 |
| Photo / voice / forwarded bundle / forwarded label | 7 / 3 / 7 / 5 | 7 / 3 / 7 / 5 |
| Voice transcripts | 3 | 3 |
| Art briefs / on pins / on photo messages | 9 / 6 / 3 | 9 / 6 / 3 |
| Rule cards / locations | 7 / 7 | 7 / 7 |
| Owner checks passed / failed | 149 / 0 | 149 / 0 |
| First-right lines, episodes 1–6 | 250 / 139 / 114 / 147 / 110 / 132 | 250 / 139 / 114 / 147 / 110 / 132 |
| Simulations with one Episode 5 ending | 4,000 / 4,000 | 4,000 / 4,000 |
| Ending distribution | 2,545 / 946 / 509 | 2,545 / 946 / 509 |

The raw parser also counted 1,406 nonblank lines, 1,146 items, 152 switches, 66 notes,
6 notifications, 89 closing delimiters and 26,436 words. The text-based proof keyword count
is 25. Presentation classifies 14 proof choices and separately classifies tool choices.
The presentation, outcome and event breakdowns come from reference semantics over the
matched trees. These counts are a baseline for the implementation of lowering.

## Resolution and performance

The resolver assigned contexts and instants to 1146 items. It resolved all
474 message speakers across 26 threads. Lenient and strict
modes each returned 0 warnings and 0 errors. Voice pairing removed 3 transcript bubbles
before indexing branch ranges. Of 69 flags, 31 were never read.

The compiler suite passed 96 tests across 36 classes with 0 skipped and 0 failed.
It checks 95 mini coverage rows and 60 diagnostic fixtures. Compiler line coverage was
1,506/1,529 (98.496%). The Gradle gate exited 0.

The JVM median for six scripts was **46.243756 ms** against a limit of 150 ms.
The benchmark loads the manifest and cast once, warms up 6 times, then measures
11 complete reads, parses and resolutions. Run `./gradlew :script:compiler:benchmarkFrontEnd`
to regenerate the measurement. An earlier concurrent run measured 163.407057 ms.
The final implementation lexes decoded lines directly and constructs the diagnostic
source text only for an author callback. The reported benchmark ran separately from
coverage and tests with one Gradle worker.

## Authoring decisions

The manifest declares a scene transition in episode 5 at line 135 so a later speaker
does not inherit a preceding chat. This changed the title metadata golden. No author scripts were edited. Raw
thread registers still match the reference. Diagnostic inputs use the editable
`.story` extension. A failed episode remains in the season as a stub. The front end
returns no pack bytes until the later emission stage exists.
