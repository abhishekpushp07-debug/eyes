# Document transcription check

Keep P31.02 and P31.03 alongside this directory. Use the classpath in P31.02 and the kernel source
from this checkout. From here run
`bash check.sh /path/to/compiler-libs /path/to/serialization-core.jar /path/to/kernel/src/main/kotlin/studio/kernel/Fold.kt`.

Supply one episode with all its pin descriptions and messages plus the bound documents. Omit the file
ID for pins with other sources. The table retains script spelling and actual transcript lines on a
mismatch. Additions are unique folded words in document order. A missing quotation alone is a note
when the description contains no quotation marks. Extra vocabulary is checked independently.
The parser expects decoded, non-nested quotes. The real compiler adapter, release gate and mini pack
remain unverified. All test inputs are synthetic.
Use double quotation marks for passages containing possessive apostrophes after a plural noun. Single quotes there are ambiguous.

## Check resolved document bindings

Run `bash binding.sh LIB CORE BASE` from this folder, with P31.02 and P31.03 adjacent.
Use the compiler directory and serialization jar from P31.02 and reference
`5318a2bce38e7d2a08aaed51390d89613e977155`. An optional fourth argument supplies the
compiler tree of that same revision separately.

Call BindingFile.transcription with one episode, the template declarations, previously bound
legacy documents indexed by id, and the release flag. A document's pin associates it with
the corresponding episode description. Preserve existing file references and reject conflicting
or ambiguous assignments. Structural errors return Outcome.Err. On success inspect Table.failed
for release differences and report the rows to the compiler only.

The test uses the temporary P31.03 BindingFile patch and positioned table fixtures, plus the
reference Fold. The caller must supply the complete episode vocabulary and trusted legacy
bindings. Runtime Tomlj, title parsing, the mini pack and release gate are still open.

For the typed checks without a serialization jar, run `bash binding.sh LIB - BASE`.
This strips serialization annotations from a temporary model copy. It does not check the codec.
For example, a decomposed accent immediately before a possessive apostrophe used to turn
the missing quote in `cafe\u0301's 'blue gate'` into `s 'blue gate`. The report must retain
`blue gate` when the document says only `blue`. A decoded line break in a second document's
field must instead stop comparison at the offending source line in both build modes.
