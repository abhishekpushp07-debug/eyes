# List choices

Run `bash check.sh LIB` with JDK 21, Kotlin 2.5.0 compiler and runtime, JUnit 4.13.2 and Hamcrest 1.3.
Dispatch decoded present=tool, kind=compare, form=lists choices to ListsBinding regardless of prompt wording.
Pass one entry per authored option. Keep null for list-only options and Nothing for an explicit empty answer.
Resolve each log or document to visible one-based row numbers and unique immutable target keys. Keep the
same keys on the linker. Pass Bound.ties as maxTies and enable an empty answer only if optionFor(emptySet())
returns an index. Resolve the active tie by target set. Preserve all indices including zero in the option list.

The host supplies parsed fields and source locations and maps a diagnostic's zero-based option to both lines.
Parser, shared target codec, production routing and original chapter verification remain open.

## Positioned list choices

Run `bash binding.sh LIB BASE CORE` with BASE at the technical reference from P32.05 and CORE pointing
to serialization-core 1.10.0. Keep P32.05 and its binding runner inputs as siblings. This applies the
reader patches to a scratch copy in order and exercises all those readers with P31.03's positioned fixtures.

Use BindingFile.readWithLists. Route form = "lists" to listChoice before ordinary tool selection.
For present = "tool" and kind = "compare", pass columns such as ["log(a)", "doc(b)"].
Each option may omit targets or supply one expression, for example ["set(row(a,1), row(b,2))"]
or ["nothing()"]. Resolve table contents against the same visibility snapshot. The choice line is
preserved. Actual TOML parsing, individual option locations, live visibility, lowering and routing
through the production compiler remain open. Keep all earlier dependencies and chapter checks.
