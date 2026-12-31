# P48.20 · The opening film, as data

Isolated compiler proposal. From a checkpoint with the existing Kotlin 2.5.0 and JUnit 4.13.2
jars, JDK 17+, Bash, patch and a fresh output path, run

```sh
bash K/P48.20/run.sh lib build-film ref
```

In a checkout use proposals/book2/K. The optional fourth argument points to K containing
P48.07 and P48.08 if those are separate. Copy the pinned technical files from
5318a2bce38e7d2a08aaed51390d89613e977155 into ref as Ids.kt and TitleManifest.kt from
kernel/src/main/kotlin/studio/kernel and script/model/src/main/kotlin/studio/script/model.
The runner checks seven hashes, including the sibling P48.10 track reader.
Only scratch copies receive the patch. It projects the ID
and manifest constructors, omits serialization and validation, substitutes unrelated value
types and compiles the existing ClipKind and videoBudget logic. Treat 1.3 as a proposed
overload marker pending ABI review. The old call and explicit null yield equal values.
Generated overloads and serialized byte parity need the complete build.

Use null only for an absent film table. The parser must reject duplicate tables and retain
all keys until checked. Supply resolved, validated IDs, movies owned by the title and raw
word and description tracks keyed by exact asset ID. Supply all from one stable title
edition. Map comparator equivalence cannot substitute for a matching ID. Pass every resolved binding,
question, pin and script reference after alias resolution. Keep tracks out of evidence too.
Check measured length before a generic P48.07 duration error hides FILM_TOO_LONG.
Budget the full file separately. Invalid sections return no film or partial rows.

The shared P48.10 reader checks format and strictly increasing times independently for
both tracks. A row can begin during the last millisecond, never at the end. The film
window extends to 120 seconds. Episode clips keep their 90-second limit. Both film
tracks must be nonblank. A sound-only words track is allowed because OpeningFilm has
no speech flag. The compiler returns the validated rows for later title text keys.

Real parser and diagnostic registration, text key allocation, edition authentication,
reference inventory, provenance, install beside episode one, template,
serialization and title compilation remain pending. No title, content, product or ledger edits.
Keep P48.08/.10, P03.05, P13.08, CAST-01, LOG_ROW, level 0, 2D, P25.25, owner GO,
approved immutable P26.01, P26.25, P35/P42 independent reviews, P42.25 GO and P50 owner GO.
