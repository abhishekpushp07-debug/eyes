# P48.06 · Synthetic clip measurements

This Python 3.11+ draft checks descriptions of generated test media. It never opens
the positional file, reads a title, invokes an encoder, writes a sidecar or accesses a network.
All three identifiers use lower-case fixture slugs. Supply only neutral test labels and JSON.
Run from this directory with the standard library.

```sh
python3 -B -m unittest discover -s tests -v
PYTHONPATH=tests python3 -B -c 'import json, test_video_intake as t; print(json.dumps(t.submission()))' |
  python3 -B intake.py test sample --as demo --kind clip --source generated --by fixture --licence test-only
```

The second command prints a canonical JSON rehearsal marked `SYNTHETIC_METADATA_ONLY`.
For film use `t.submission("film")` and `--kind film`. Exit 2 indicates invalid input.
See `report()` for the input schema and neutral placeholders. A repeated file digest must
describe the same dimensions, byte count and file type. The two movie sizes therefore
need distinct digests. The generated-only fixture requires a tool, model,
`nobody_real=true` and a null consent reference. Never supply a person's details.

### Independent observations

Pass a single JSON object on stdin with exactly `report`, `checked_sources`,
`observations` and `lock`. The CLI calls `verify_outputs` on the raw report and
the two independent lists, then compares SHA-256 of the supplied synthetic tool
lock text encoded as UTF-8, including any final newline, with `report.lock_sha256`.
A raw report alone or a mismatch yields no stdout. The printed metadata includes
`voice_receipt_sha256` over the canonical checked source record, or null for silence.
Only a successful producer acceptance adds `voice_receipt_policy=p38.02-v2` to voiced
metadata before computing the pin. The reader rejects CLI previews and older voiced
receipts, including v1, which lacked the staged byte check. Reaccept voiced receipts
with the original inputs and retain the new pin. Silent metadata stays byte-for-byte unchanged.
The raw receipt, observations and lock text stay private. The `validate` call used for P48.24
seek planning checks only the report. See `submission()` and `OutputObservationTest`.

- For a voiced run supply one previously checked P38.02 voice receipt shared by both
  sizes. Keep its asset, kind, bytes, sha256, frames and rate together. A second copy
  fails even with the same ID. The comparison assumes no trim or padding and checks the
  exact sample count against the common frame count and rate. Silence uses an empty list.
  P38.02 voice IDs start with a lowercase ASCII letter and allow up to 128 lowercase
  letters, digits, underscores or hyphens. Private sidecar keys are reserved. The
  entire voice container must fit 6,000 bytes per second using the producer's decoded
  duration rounded to nine decimals. For one frame at 30 fps that gives 199 bytes.
  This limit applies only to the source voice, before muxing. Check provenance
  independently before supplying the receipt.
- Supply one observation per output with name, width, height, bytes, sha256 and voice.
  Voice is the source receipt observed at mux for that movie, or null for a silent
  movie or image. Collect file facts from the actual output and bind the mux observation
  to that output digest. Never derive these inputs from the report being checked.

The tests use synthetic records. The caller supplies all four fields. Agreement cannot
authenticate a tool lock, establish which tools ran, measure files or prove an actual mux.

### Checking a synthetic handoff

At the trusted producer, pass the submission JSON as immutable bytes, with the exact
input and output bytes used for measurement. Supply the expected lock text and
checked voice record independently of the submission. Supply the exact immutable
`bytes` staged for the mux. Acceptance checks their length and SHA-256 against the
receipt before comparing the mux observations. For silence pass `None` as the record
and omit `voice_bytes` or set it to `None`. Even empty bytes fail for a silent run.

```python
metadata, pin, snapshot = accept_outputs(
    submission_json, outputs, input_bytes=original, checked_source=voice, voice_bytes=staged, lock=lock,
    title="test", file="sample", asset_id="demo", kind="clip", source="generated",
    by="fixture", licence="test-only",
)
```

Only a complete match returns a receipt. Retain the pin separately with the expected
title, asset and kind. It covers the exact metadata bytes including the final LF,
the producer declarations, the voice receipt digest and every output measurement.
Changing the checked voice and both observed mux records together changes the pin
even when the declared file bytes stay identical. The CLI has no access to the
producer's bytes. Its output alone cannot establish acceptance or prove which
bytes the mux actually used.

Pass the metadata, independently retained pin, lock and complete set of synthetic
bytes to the reader boundary.

```python
checked = consume_outputs(metadata, pin, lock, outputs, title="test", asset_id="demo", kind="clip")
```

Use only the returned read-only snapshots of immutable bytes for all later reads.
A missing, extra, replaced or mutable output fails the entire set. This includes
both movie sizes, the strip and poster for a clip, or the movie and poster for a film.
A header digest alone cannot detect changes beyond the header. See `DeliveryTest`.
The pin must come from the trusted acceptance call, never from the incoming bundle.
The function cannot authenticate that call, prove the observations, verify a real tool
lock or ensure a downstream reader actually uses the result. No compiler wiring here.

### Report limits

- P48.05 frame numbers are zero based. At integer rates of 1–1,000 fps, count the final
  visible frame when checking distance from the last keyframe. A partial second gets a still.
- P48.12 draws one packed strip. Its width times height must allow at least one pixel
  per listed still, including the last partial second. This checks capacity only. Packing
  order, image quality and the actual pictures used by P48.19 still need verification.
- Both dimensions of each movie must fit the unsigned 16-bit fields read by P48.07.
  The boundary test checks 65,535 and 65,536 in both orientations.
- The P41.14 input lists large brightness swings already detected by a hypothetical probe.
  A fourth swing inside any half-open one-second window fails, including across second boundaries.
- Null voice means silence. P38.02 accepts −19.5 through −18.5 LUFS inclusive and a
  true peak strictly below −2 dBTP. Decimal reports retain their precision at both
  limits. Metadata block counts must be zero on every declared file.

P48.06 remains open. Real encoding, two-run media byte equality, measurement of H.264,
keyframes, sound, metadata removal and flashes, poster and strip production, lock verification
and private provenance records remain untested. The formal SIM requires actual media checks.
Preserve P48.01, P36.02, P36.23, P38.02 and P41.14 dependencies. Keep P25.25, owner Book 1 GO,
approved immutable P26.01 book2-start, P42.25 GO, CAST-01, 2D fallback and level 0 intact.
