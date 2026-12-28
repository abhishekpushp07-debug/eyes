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
