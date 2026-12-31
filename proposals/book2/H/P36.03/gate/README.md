# Check prepared release images before writing

A missing credit file does not change the pack bytes. After Emitter.prepare,
call releaseImageProblems on that same result with its original source,
frozen rows, reviewed tools.lock SHA-256, bound grants and lowering evidence.
Stop on any diagnostic or I/O failure. Keep inputs immutable through the write.
Do not replace the compiler's own spoiler checks. This isolated draft registers
no caller. Use only for locked release batches. The V1 codecs validate the
envelope and content hash before the second bounded read checks original keys.
The five-byte prefix and 4 MiB limit are V1 specific. Revisit on format change.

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
