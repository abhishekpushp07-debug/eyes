# Studio Script · P49.19 local draft

Use only in an authorized local VS Code development host. Point its
`--extensionDevelopmentPath` at this folder. Select **Studio Script** for an untitled
buffer. Episode file associations target numbered files under `seasons/*/` only.
The four snippet prefixes are `pin`, `option`, `proof` and `branch`.

For a local watch task, set `"problemMatcher": "$studio-watch"` and use the workspace
root for relative paths. Each complete four-line P49.03 diagnostic yields a problem at
its one-based line and column. The source, caret and advice remain in terminal output.
The matcher treats a pasted U+2028 or U+2029 in the source, problem or advice as part of the line.
The column still counts UTF-16 units. The tests simulate adjacent CRLF diagnostic blocks.
The draft has no executable activation code or background task lifecycle handling.
Keep out of product builds and extension marketplaces. Local use only.

## Reproduce

From the checkpoint root run `bash K/P49.19/run.sh lib build-editor`. In a checkout
use `proposals/book2/K` in place of `K`. Supply a fresh output path, Bash, JDK 17+,
the existing Kotlin 2.5.0 jars with their supporting jars, and Node 22+.
The runner renders a neutral diagnostic with P49.03 and P49.18, then runs eight
Node checks. Running `node K/P49.19/tools/editor/tests/grammar.test.js` alone uses a
fixed diagnostic instead.

The checks exercise JSON registrations and a JavaScript simulation of single-line
TextMate rules, captures and includes. They cover the 12 synthetic line kinds from the
DSL reference, six result forms, twelve media forms and the four snippet defaults.
The timed clip check covers every duration from 1 to 90 seconds in P48.09.
In `09:08 A: [forwarded] [video, 0.42] sample` both tags receive the media scope
and the caption stays separate. A loop keeps its existing scope.
No actual editor host, Oniguruma tokenization, title files, live watch, installation,
packaging or release scan. The grammar highlights structure without validating semantics.
Full mini and first-episode coverage and real matcher behavior remain open.

Retain P49.03, P49.18, P25.25, owner GO, immutable approved P26.01, P42.25 GO,
F0 enrollment, H3 recovery, CAST-01, level 0 and 2D. No formal acceptance.
