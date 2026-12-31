# ADR-0013 · One script, many tables

Proposed design for isolated review. This changes no pack version or reader.

## Decision

The script owns the original words and structure. Resolve each source anchor exactly
once before translation. Stop on a missing or ambiguous anchor. Compile branches,
options, flags, targets and timing once. Give every visible field a key, including
names, descriptions and captions. Store one structure and a source table alongside
the translated tables in the pack. A language table maps keys to text and cannot
supply control flow. Keep text references in saves and the world hash as keys and
stable IDs. Reopening history in another language resolves those references again
without replaying actions.

Use BCP 47 tags. For this language set, declare the original as `hi-Latn` (Hindi
in Latin script with English mixed in), Hindi in Devanagari as `hi` and English as
`en`. These are distinct tags. Keep the manifest's existing `en` default for a
legacy pack with no locale. See [Language rules](../book2/languages.md).

Reuse the same picture in every language. Carry its words as selectable keyed text
and keep that text readable in the 2D fallback. Keep voices in their performed
language. Present translated captions as subtitles with the original cue timing.

## Alternatives

1. Separate scripts duplicate control flow. A missed edit can send a translated
   choice down the wrong branch.
2. A sentence used as its own key merges equal words with different speakers or
   meanings. An edit can detach a saved reference from the line it described.
