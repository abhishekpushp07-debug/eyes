# P48.06 · Synthetic clip measurements

This Python 3.11+ draft checks descriptions of generated test media. It never opens
the positional file, reads a title, invokes an encoder, writes a sidecar or accesses a network.
All three identifiers use lower-case fixture slugs. Supply only neutral test labels and JSON.
Run from this directory with the standard library.

```sh
python3 -B -m unittest discover -s tests -v
PYTHONPATH=tests python3 -B -c 'import json, test_video_intake as t; print(json.dumps(t.report()))' |
  python3 -B intake.py test sample --as demo --kind clip --source generated --by fixture --licence test-only
```

The second command prints a canonical JSON rehearsal marked `SYNTHETIC_METADATA_ONLY`.
For film use `t.report("film")` and `--kind film`. Exit 2 indicates invalid input.
See `report()` for the input schema and neutral placeholders. The declared lock and file
digests undergo format checks only. The generated-only fixture requires a tool, model,
`nobody_real=true` and a null consent reference. Never supply a person's details.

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
