# P33.07 · Binding a broadcast

Use Bash, Kotlin/JVM 2.5, a JDK, Python 3 and patch. Run from this folder.
Set TECH to an unmodified technical source tree at 5318a2bce38e7d2a08aaed51390d89613e977155.
The input manifest names the only files needed.

```sh
host=$(mktemp -d)
python3 prepare_stream_host.py "$TECH" "$host"
kotlinc "$host"/*.kt ../P33.06/{Streams,StreamCue}.kt \
  *.kt -include-runtime -d /tmp/stream-binding.jar
java -jar /tmp/stream-binding.jar
```

The helper verifies 17 source hashes before writing to a fresh scratch directory.
It uses the kernel files and Narration unchanged, removes serialization and app
validation dependencies from the model, and exercises default grammar rules with
the app list directly. It excludes custom title rules and card series. The
DefaultGrammar.patch proposal runs only in that temporary copy. Literal question
marks in labels are escaped separately so group-like characters cannot create
a missing capture during EventRule field extraction.

Use the overload taking AppDef and Op lists with already resolved op indices.
The carrier must have one id match and an unambiguous display label. Its kind
comes from AppDef. The opening event supplies the literal label and text.
Op.Narrate provides original beats. Op.Say and Op.Scene cannot host a caption.
The lower-level item projection remains internal to the bind path and JVM probes.
Return failed bindings to the host for diagnostics with source references.

The profile of supported text is conservative. Match literal terms with exact
case. Count unsigned decimal digits with optional three-digit comma groups,
then horizontal space and the viewers word. Accept straight-quoted Unicode
symbols following the chat word in one beat, optionally separated by a colon
or spaces. Multiple matches of one kind per item and count overflow fail binding.
Other number formats and some emoji sequences remain unsupported.

The path report is a projection of supplied paths, times and scene membership.
It sends no UI events. An isolated integration probe uses synthetic metadata and a single-use
in-memory slot. Host TOML intake, unique anchor resolution, title words, authored
checks, full manifests, source diagnostics, pack wiring, actual session routing,
durable handoff and production bindings documentation remain open.
