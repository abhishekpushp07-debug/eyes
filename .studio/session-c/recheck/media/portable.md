# Media verification at 0897fab

Use a clean disposable checkout of commit `0897faba7bca9eeddd2cedf0ea7df3d28e42ef13` with the same verified session inputs. Keep all privately supplied assets and synthetic comparison references outside version control. The source overlay contains only synthetic tests and scoped implementation changes.

## Reproduction

Run these commands from that checkout. Here `REVIEW` is this directory and `HANDOFF` is the separate local handoff archive. The runner uses the installed SDK, JDK 21, offline Gradle cache and the common Gradle lock. The helper checks archived fingerprints before copying the synthetic comparison sources and references. It expects the P08 overlay for current gallery identity support.

```sh
python3 "$REVIEW/prepare-private.py" "$HANDOFF" "$REVIEW/shots"
python3 "$REVIEW/verify-mini.py" "$REVIEW/mini"
"$REVIEW/replay.sh"
python3 "$REVIEW/receipts.py" . "$REVIEW/replayed"
python3 "$REVIEW/shot-receipts.py" . "$REVIEW/replayed"
```

The helper restores the four existing mini files without re-encoding. The waveform comparison needs Python 3, Pillow and ffmpeg. The dry-run source hashes are listed in `evidence/synthetic-inputs.tsv`. No original title data is needed in the review directory. The test source and local golden files are copied into a disposable checkout only.

## Measurement limits

The native image workload is a controlled stress test. It uses a simulated 4 MiB Android memory class to force eviction. Its measured peak is Coil's cache counter. It excludes decoder temporaries and whole-process memory. The explicit retention scheduler verifies the requested one-second delay and drives expiration directly. A separate callback from an installed viewer or operating system is still needed.

The page test mounts native Compose at a fixed viewport with 1.3 font scale. It checks A4 paper bounds, custom margins, separate logical line indices, repeated text, zoom and replacement. Template data is supplied locally to the component. The pack schema has not been extended by this check.

`evidence/historical.tsv` contains earlier runs, several of which cover the same suites. Do not sum them. The phase ledger and full project gate were not changed or run by this review. The private synthetic comparisons do not confer owner approval of the title visuals. No physical phone playback was performed.

## Review results

The final focused results include 61 passing JVM tests across 32 suites, with no failures, errors or skips. Media accounts for 24 tests, files for six and chat for 31. These figures include 13 synthetic screenshot tests that matched 49 archived images. Twelve named suites account for 45 matches and the separate development placeholder suite accounts for four. The files suite was also run earlier. Its earlier count is excluded to avoid counting it twice.

Four mounted document and forward tests first failed on the unchanged source. After replacement, stale actions returned success. After removal they threw exceptions. The patch scopes touch and screen reader actions to the mounted content. Both document tests and both forward tests then passed. Three additional loop tests checked handover for equal metadata, a late failure and stale disposal. The loop tests exercise playback ownership without measuring animated decoding on hardware.

The eight source files and their owning pockets are in `evidence/sources.tsv`. The native image test also covers over-budget prefetch for P19.02. The screenshot harness and old test runs in `evidence/historical.tsv` remain private references. The source checks applied to this candidate used ktlint and the project detekt rules across eight files. They found no issues. Both the candidate source hashes and the archive manifest have been verified.
