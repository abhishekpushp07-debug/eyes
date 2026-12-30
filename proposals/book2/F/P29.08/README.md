# Receipt validation

Run `LIB=/absolute/path/to/jars bash proposals/book2/F/P29.08/check.sh` from the repository root with JDK 21, Kotlin 2.5.0 embeddable compiler and runtime, kotlin-test and kotlin-test-junit, JUnit 4.13.2 and Hamcrest Core 1.3.

Supply a resolved outgoing line, the app's tick capability, the title's receipt phrase map and narration beats from the same outcome. Provide no line for silent options. Validation preserves unbound defaults, rejects unsupported read states and returns one warning on conflicting wording. The draft does not infer a line from an option index.

Stage reader, pack transport, real choice anchors and app rendering remain open. The synthetic tests exercise the validator only.

To reproduce a missed warning, bind `sent` and supply the receipt word `leído` for `read` with the narration
`LEI\u0301DO.` (a combining acute accent). The check above verifies that both Unicode spellings give the
same warning. Accent removal and longer words remain distinct.
