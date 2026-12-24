# P13.08 optional catalog days

The title page needs the story date of each reached episode. The current title metadata omits it. P13.07 keeps the library from opening episode packs. Adding a field to the serialized catalog would also change canonical bytes and require a compatibility plan for old readers.

This patch writes `catalog.days` beside the packs during the existing atomic publication of a title. The compiler projects verified header dates into catalog order using season and episode numbers. Each entry is a signed 32-bit big-endian day offset from 1970-01-01. It contains no story text, identifiers, flags, or local times. The existing index records length and SHA-256. Its schema and the bytes of all title and episode packs stay the same.

The platform reads this optional file from the selected directory on the IO dispatcher. It checks the index, byte count, digest and calendar range. Missing, damaged or legacy companions leave the installed title readable with no invented dates. A locally installed title never borrows dates from an older bundled copy. Only the exact selected catalog object may retrieve the reached prefix. Ambiguous episode IDs omit dates. Both bridge variants request their reached count. Locked rows display only the episode number and an accessible lock icon.

| Episodes | Calendar bytes | Added index bytes | Added bytes before packaging |
| ---: | ---: | ---: | ---: |
| 2 | 8 | 109 | 117 |
| 6 | 24 | 110 | 134 |

The compiler tests compare each stored day against the corresponding emitted episode, re-encode the original packs, verify exact file and index entry sizes, and check repeat emits including the index hash. The platform tests exercise both bundled titles, prefix visibility, missing and corrupt data, and a replacement install without any episode files. The app test checks the dates exposed by the startup catalog and the reached count.

## Applying the overlays

Use `phase13/reach/date` for the standalone source tree or `phase13/reach/date-integrated` for the save-aware source tree. Both contain the same six compiler and platform files. The latter adapts the two app files to the save-aware bridge and exercises the real slot, progress loader and reset. An installation without the companion requires a new title bundle to display dates. Existing screenshot fixtures that directly construct a title from a bare catalog continue to omit dates.

## Evidence

The standalone check passed two compiler tests, five platform tests and one app test. Test results are in `phase13/evidence/date`. Re-reading all eight compiled episode headers independently reproduced the day entries. The original ten packs and all original index records matched byte-for-byte. The separate bundled-discovery experiment addresses startup title enumeration, independent of the companion format.
