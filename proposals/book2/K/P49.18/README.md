# P49.18 · Errors a writer can act on

Run `bash K/P49.18/run.sh lib build-catalog` from the checkpoint root. In a checkout
replace `K` with `proposals/book2/K`. Use a fresh output directory, Bash, JDK 17+ and the
existing Kotlin 2.5.0 and JUnit 4.13.2 jars. For generation alone append `--generate`.
The runner writes diagnostics.md inside the output directory. Compare it with docs/diagnostics.md
inside this pocket and copy the generated output there when deliberately updating the catalogue.

The three tests compare literal code sets in both directions, verify the checked reference
and check P49.03 caret placement with every advice line. The draft covers 32 codes from compiler
main sources in P48.07, P48.10, P48.14 and P48.20. The two missing track codes are shared.
The source scan matches quoted uppercase codes with
underscores. It can include comments and misses forwarded results such as geometry enum names,
computed codes and other formats. The owner assignments are proposed. Watch is compiled
alongside the tests only. Real producer wiring, diagnostic source safety, all construction
sites across both books and production module boundaries remain open.

Keep P49.03, P02.03, P02.16, P25.25, Book 1 GO, approved immutable P26.01, P42.25 GO,
F0 enrollment, H3 recovery, CAST-01, level 0 and 2D. No formal acceptance.
