# P31.17 · Paper pins

Run `bash check.sh LIB CORE` here with siblings P31.02, P31.05 and P31.06. LIB contains
Kotlin 2.5.0 compiler and runtime jars, JUnit 4.13.2 and Hamcrest Core 1.3. CORE is
kotlinx-serialization-core-jvm 1.10.0. Use JDK 21. Omit CORE for the original board tests alone.

The technical reference at 5318a2bce38e7d2a08aaed51390d89613e977155 gives :app direct access
to :apps:evidence, :apps:files and :script:model. Keep src in evidence and app/src in the app.
The check compiles four separate jars in strict API mode without friend access. To reproduce the previous failure,
compile the old board alone, then compile
`internal fun width(size: studio.apps.evidence.pin.PaperPin.Size) = size.width`
against that jar. PaperPin was internal to evidence.

Supply paperCards with a fixed snapshot of revealed directory entries and eligible pins.
Keep one serial board per content revision, visibility, theme, width, density, font scale and
card size. Discard callbacks from the old board when replacing it. Use each directory id for
navigation. FileStart resolves to document line one, even after a decorative page. A player's
line or marked words require an exact page and document-wide line.

The app measures each referenced visible document once at reading width. Slots preserve
generated numbering, rules and cell boundaries. Player pins take the original line and
the resolved system family. The quote omits italic, skew and spacing when both hands fall
back to serif. Draw each sheet at its supplied scale in source order, then return one
card-sized image or null. A mismatched image size leaves the cache empty.
The owner supplies the image dimensions and the real drawing and navigation callbacks.

This is a synthetic JVM draft. Font availability, metrics, drawing and navigation use doubles.
Real judgment data, Android, image memory, fallback handwriting styling, the live picker,
P20.07, P20.08, details wiring and the typed, register and stack PaperPinShots remain open.
P25.25, owner GO and the approved immutable P26.01 baseline still gate integration.
