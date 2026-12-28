# Scan selection and fallback

Keep P31.02 and P31.05 alongside this folder. Run
`bash check.sh /path/to/compiler-libs /path/to/serialization-core.jar` with the libraries listed in P31.02.

Pass the bound fallback document, a one-based page and normalized regions for just that page. The image key
is present only after a successful decode. The host inverts pan, zoom and letterboxing before hit testing.
The first containing region in reading order wins in an overlap. Shared edges belong to the region that
starts there. The outermost right and bottom image boundaries remain reachable. The compiler owns overlap
limits and release checks. Partial or unordered mappings use the fallback.

The screen reader and reader view take transcript.lines. Only search and selection produce an outline.
Use longPress to open the typed line menu. A tap consumes a line hit and attempts an answer only when
offered. Its return value reports a hit. The shared typed dispatcher owns current-question checks and
exactly-once writes. Resolve showPictureOwed through the development lexicon.

The tests exercise normalized rectangles, a synthetic dispatcher and measured fallback slots. The real
P19.07 hit tester, image viewer, question dispatcher, accessibility and ScanPageShots remain open.
