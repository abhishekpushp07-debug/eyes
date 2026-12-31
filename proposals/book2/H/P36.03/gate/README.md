# Stage a checked image release

Use writeCheckedRelease on the unmodified result of Emitter.prepare in release
mode. Supply the same frozen source, measured rows, reviewed tools.lock SHA-256,
bound grants and lowering evidence. Keep inputs immutable until return.
The parent must be private, exclusively owned and already present. Use a new
attempt name each time. Only consume an Outcome.Ok path. Do not discover outputs
by scanning the parent. Never bundle the attempt directory.

The draft snapshots pack bytes and runs releaseImageProblems before the compiler's
writeTitle. A successful same-filesystem atomic rename exposes both the private
report and packs, with only the returned title under packs eligible for bundling.
Prior attempts are never replaced. Failure to write, move or clean up is fatal.
Discard any staging residue after an I/O failure. The lower-level checker alone
does not publish an output. This isolated proposal does not register a production
caller or replace the compiler's independent spoiler checks.

PackEnvelope is internal to the model module. The compiler preflight checks
the exact V1 prefix and header, a single member, 4 MiB bounds, CRC and size.
It checks original names before the public codecs independently decompress
the same frozen bytes for typed integrity. Keep these checks aligned if V1
changes. This does not change a wire format or register a production caller.

## Reproduce

Use a temporary copy of the existing synthetic two-episode mini fixture.
It needs two referenced images. From the H proposal directory set MINI to
the untouched synthetic fixture directory. Use the pinned intake environment.

```bash
set -eu
tmp=$(mktemp -d)
cp -R "$MINI" "$tmp/fixture"
python3 -c 'from PIL import Image; import sys; Image.new("RGB",(23,17),(38,72,56)).save(sys.argv[1])' "$tmp/input.png"
for id in sample return-gate return-slip; do
  python3 -B P36.02/tools/art/intake.py "$tmp/fixture" "$tmp/input.png" \
    --episode 2 --as "$id" --source illustrated --by fixture --licence test --date 2026-12-31
done
# CP includes the existing compiler, model, kernel and test classpath.
# COMPILER is the compiler main output, also present on CP.
kotlinc -jvm-target 17 -Werror -classpath "$CP" -Xfriend-paths="$COMPILER" \
  P36.03/src/main P36.03/manifest/main P36.03/scan/main P36.03/gate/main P36.03/gate/test -d "$tmp/tests.jar"
java -Dimage.fixture="$tmp/fixture" -Dimage.lock="$PWD/P36.23/tools/art/tools.lock" \
  -cp "$tmp/tests.jar:$CP" org.junit.runner.JUnitCore studio.script.compiler.PreparedReleaseTest
```

The three equal images deliberately produce duplicate and unused warnings.
The test copies the stage and removes one sidecar, changes its output digest,
then supplies an empty record. All three runs still produce identical packs.
Require the exact release error and file for each, plus a valid control.
Missing episode, missing ledger row and development output must fail too.
Also reject a valid same-ID title pack whose manifest has lost one episode.

The title control repeats a name in two sibling maps. In the same map,
an earlier maker and an equivalent escaped name decode to the same typed
title and pass the existing hash. The original tree must reject that pair
before the typed callback. Check malformed and concatenated members at
the same boundary and a changed value at the typed hash boundary.
The test also reuses the successful output directory for a stale manifest
and places a directory at the CSV path to verify failure without deleting it.

The unchecked emitter still writes the missing-credit fixture. The checked
writer must reject all three credit failures with no attempt directory.
An escaped duplicate manifest with a malformed first value already fails typed
decode. Also reject an escaped duplicate lexicon enclosing a private field.
Two sibling maps may share a key. Verify the exact staged pack bytes, separate
ledger and index, then refuse a repeated destination without changing it.
