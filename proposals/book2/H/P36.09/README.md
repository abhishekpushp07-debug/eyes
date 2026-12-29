# Shared region vectors

Run from this pocket with the adjacent P36.08 editor. Set LIB to the absolute
directory of the existing Kotlin 2.5.0 compiler and JUnit 4.13.2 jars. Set
GEOMETRY to the absolute path to the unmodified compiler file
script/compiler/src/main/kotlin/studio/script/compiler/bind/Geometry.kt
at 5318a2bce38e7d2a08aaed51390d89613e977155. Run `bash check.sh`.

Node tests the same functions used by the editor. JVM tests use compiler
validation directly and inspect private integrals for numerical comparisons.
The isolated runner supplies only the two required data types. A compiler
module test can instead use its own types and -Dregions.file=/path/to/vectors.json.
No title or image is needed.

Keep one numeric array per line. Columns are image width and height, two
length-prefixed shapes (3 circle, 4 rectangle, 6+ polygon), an interior
point and an exterior point of the first shape, its normalized area,
intersection over smaller area, and expected rejection (1 or 0).
Both radii scale separately with the image axes. Samples are clear of the
outline by more than the JVM probe half-width of 0.000001. Boundary hit
testing is outside this contract. Include new geometry changes in these
shared expectations. Scan thresholds and document syntax remain separate.
