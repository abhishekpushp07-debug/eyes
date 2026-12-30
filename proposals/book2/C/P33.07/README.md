# P33.07 · Binding a broadcast

Use Bash, Kotlin/JVM 2.5, a JDK, Python 3 and patch. Run from this folder.
Set TECH to an unmodified technical source tree at 5318a2bce38e7d2a08aaed51390d89613e977155.
The input manifest names the only files needed.

```sh
set -e
host=$(mktemp -d)
python3 prepare_stream_host.py "$TECH" "$host"
kotlinc "$host"/*.kt ../P33.06/{Streams,StreamCue}.kt \
  *.kt -include-runtime -d /tmp/stream-binding.jar
java -jar /tmp/stream-binding.jar
```

Run the preparation checks offline with Python 3 and GNU patch on a
POSIX filesystem. The scratch parent must be writable. These checks also
run without Kotlin or Gradle.

```sh
python3 check_stream_host.py "$TECH"
```

The minimal failure is a copy of DefaultGrammar.patch cut just before
the second hunk. Patch exits successfully, but the resulting grammar
still accepts only external notices. The test makes that copy in a
temporary directory. It also changes the app kind, breaks hunk context,
omits an input, changes an input digest and retries an occupied directory.

The helper verifies the 17 source hashes and builds in a private sibling
directory. After every rewrite it compares the digest of the sorted
sha256sum listing against the known 17-file output. Only an exact match
can replace the empty destination in one rename. To check an existing
host, run `(cd "$host" && LC_ALL=C sha256sum *.kt | sha256sum)` and
compare with HOST_SHA256 in the helper.

It uses the kernel files and Narration unchanged, removes serialization and app
validation dependencies from the model, and exercises default grammar rules with
the app list directly. It excludes custom title rules and card series. The
DefaultGrammar.patch proposal runs only in that temporary copy. Literal question
marks in labels are escaped separately so group-like characters cannot create
a missing capture during EventRule field extraction.

## Viewer count after punctuation

Run from this folder with the same TECH and the isolated Java 21 / Kotlin
2.5.0 library listed in [quotes/README.md](quotes/README.md) as LIB.

```sh
bash quotes/check.sh "$TECH" "$LIB"
```

The synthetic default grammar classifies `Frame.+ · Ready, 48 viewers`.
Its Op.Sys at item 1 must yield Open and Count, with 48 at beat 0.
To reproduce the missing Count, restore only StreamBinding.kt from
C commit `8bf2ec19d68c35059b22fa30034c73b5017bd81d` in a disposable
copy. The same command exits 1 with only Open. With the fix the main
and all four quote tests pass. For the earlier quote-only comparison,
use that commit's StreamBindingTest.kt on both sides.

A comma or period after a letter or combining mark can introduce a
space-separated count. Malformed groups, signs and fractions still
supply no count. Overflow and two counts on one item fail binding.
After a complete count the next field can follow even a literal term
ending in punctuation. Both `48 v.+ 49 v.+` and `48 v.+, 49 v.+` fail
for the term `v.+`. A numeric term alone cannot start that continuation.

## Binding scope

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
