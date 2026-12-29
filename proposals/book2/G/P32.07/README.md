# List choices

Run `bash check.sh LIB` with JDK 21, Kotlin 2.5.0 compiler and runtime, JUnit 4.13.2 and Hamcrest 1.3.
Dispatch decoded present=tool, kind=compare, form=lists choices to ListsBinding regardless of prompt wording.
Pass one entry per authored option. Keep null for list-only options and Nothing for an explicit empty answer.
Resolve each log or document to visible one-based row numbers and unique immutable target keys. Keep the
same keys on the linker. Pass Bound.ties as maxTies and enable an empty answer only if optionFor(emptySet())
returns an index. Resolve the active tie by target set. Preserve all indices including zero in the option list.

The host supplies parsed fields and source locations and maps a diagnostic's zero-based option to both lines.
Parser, shared target codec, production routing and original chapter verification remain open.
