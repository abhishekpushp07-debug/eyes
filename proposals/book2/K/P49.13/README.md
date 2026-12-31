# P49.13 · A first draft of bindings

From the checkpoint run `bash K/P49.13/run.sh lib build-suggest` with a fresh output path.
For the checkout use proposals/book2/K instead of K. Supply JDK 17+, Bash, existing Kotlin 2.5.0
and JUnit 4.13.2 jars. The compiler code builds with strict public API and stdlib only.
The runner combines the independent compiler and CLI tests in a second compilation.

Supply one stable, authorized and unbound episode after enrollment, before any source reads
by the draft consumer. The host resolves the registered title and positive episode into a
trusted, existing parent directory and a single generation of validated inputs. Keep that
directory and generation stable through validation and creation. BindSuggest.run takes the
two arguments after the verb. Resolve returns null on missing or stale inputs. Only approve
the exact rendered text if the same episode passes compile with it. Return 2 on usage, 1
on rejection or IO failure, and 0 after successful creation and cleanup.

- Provide source-ordered parsed sites with positive lines. A prompt quote must already be
  identified as a challenge. A tag must match one approved spelling exactly, even with a
  case-insensitive host map. For options supply the complete phone rows visible then,
  excluding hidden and future reveals. Count literal,
  case-sensitive matches including overlaps. No match, ambiguity or absent quote leaves a
  question. A target line is evidence for review, never an automatic anchor.
- The writer emits TOML comments only. A line, kind, confidence, suggestion or question
  accompany every site. Keep the draft local. No guessed instruction takes effect. Input
  controls, line breaks and non-ASCII whitespace use four-digit escapes such as `\u0009`
  and `\u00a0`. A literal backslash doubles so those quotes remain distinct. Ordinary spaces
  stay unchanged. The real binder owns active blocks,
  art schemas, stubs and anchors. Confirm P06.08 level-zero preservation before enabling them.
- In the trusted directory, write and close a unique temporary sibling before creating
  a hard link at the fixed episode filename. An existing entry wins, even during validation.
  Unsupported providers fail closed. Keep the staging entry private and stable through
  cleanup. Only that temporary name is removed, never the target. After a cleanup failure
  or interruption inspect both names locally. A complete draft may already exist and a
  temporary file can remain. No crash durability or recovery guarantee.

Thirteen isolated JVM tests include exact tags and quoted evidence, a late encoding failure,
retry and an unsupported link provider.
P49.02 enrollment and cache, the actual parser and binder, P40.02 closed skills, binding
coverage, mini compilation, CLI registration, Gradle and release checks remain open.
Keep CAST-01, LOG_ROW, 2D stills, level 0, P25.25, owner GO, immutable approved P26.01, P26.25,
independent P35/P42 reviews, P42.25 GO and P50 owner GO. No title, ledger or acceptance evidence.
