# P49.09 · Maps from the screen back to the script

Run `bash K/P49.09/run.sh lib build-map` from the checkpoint root or
`bash proposals/book2/K/P49.09/run.sh lib build-map` from the checkout root.
Supply JDK 17+, the existing Kotlin 2.5.0 and JUnit 4.13.2 jars and a fresh directory.

For a development emit only, request a private .devmap side file. Supply the checked
release bit, immutable P49.02 generation and exact emitted pack digest. Capture line
counts and binding line widths from that same pinned parser revision. Supply a source
line per instruction in order and a span per applied binding in application order,
with independent totals. The map assumes one seasons/<season>/eN.txt or .story file
and one sibling eN.bind.toml per episode. A binding span is a one-based UTF-16 starting
column and a length on one line. Resolve its text only in that same writer revision.
The map contains no diagnostic source lines. Missing, invalid or stale maps provide no
lookup. Never use them to play a pack. Scan unpacked release entries by name and magic.

The cache comparison uses a separate test namespace and the P49.02 ordered witness
slot for synthetic map bytes. Production integration must preserve existing evidence
and retain the map separately. Match each source reference before lowering, preserve
stable instruction and binding associations and keep development outputs private.

Six synthetic JVM tests only. The playback comparison folds neutral opcode bytes.
Actual parser, binder and emitter, mini, VM world hash, CLI, side file delivery and
the release spoiler scan remain open. Retain P49.02, P04.11, P25.25, Book 1 GO, approved
immutable P26.01, P42.25 GO, CAST-01, level 0 and 2D fallback. No formal acceptance.
