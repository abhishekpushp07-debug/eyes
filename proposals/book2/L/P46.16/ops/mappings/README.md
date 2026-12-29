# P46.16 · Reading a crash

## Proposed retention

For every release, keep the R8 mapping as a restricted build artefact and copy
it to the owner's private storage. Both use the same immutable path under their
mapping root, `<appVersion>/<buildId>/mapping.txt`. Keep both for the supported
lifetime of that build and 30 days after its last accepted report, whichever is
later. Never commit a mapping or an export. Confirm retention with the owner.
Keep raw exports within the collector's original 30-day window and delete them
when analysis ends or deletion is requested.

## Offline reproduction

From P46.16, run `python3 -B tools/crash/tests/test_group.py`. It creates a
temporary synthetic retrace command and fixtures. No Android SDK is needed
for this check.

For an approved offline analysis, put the build tools' `retrace` on PATH.
Verify that the mapping tree matches the release build artefacts first.
Read one compact UTF-8 P46.09 crash object per JSONL line in original order.
Keep the collector's bytes intact. Whitespace changes, duplicate or unknown
fields and values outside its synthetic registry invalidate a row. The tool
also requires a positive system version and at least one frame. Only the
accepted frame names reach the retracer.

```bash
set -o pipefail
sh tools/crash/retrace.sh "$MAPPING_ROOT" "$REPORTS_JSONL" | python3 tools/crash/group.py
```

The retrace step emits one projected JSON object or unreadable marker per
line. The summary reads only that stream. A raw export sent straight to the
summary is unreadable. The projection contains only appVersion, buildId,
model, systemVersion and frames. The summary ranks
the ten largest groups by the first two restored methods, breaking ties by
method names. A single method forms its own group. Unreadable entries are
listed by one-based line number, including absent mappings, malformed rows,
empty stacks, tool failures and ambiguous output. No fallback across builds.

The export fixture accepts only SampleModel and studio.sample.Main.run.
Restored fixture tests cover both P46.14 models and studio method grammar.
A projected shape alone proves neither provenance nor restoration. A wrong file
at the right path cannot be detected by these tools. Verify provenance, real
R8 output without source lines, package preservation, the export format and
the approved model list before integration. P13.21 and P46.15 remain open.
No release, storage, signing or live check was performed.
