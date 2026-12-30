# From brief to review sheet

The builder does not make story pictures. The artist supplies the originals. The writer supplies the
brief, alternative text and spoken region labels. Keep these, the credits and the sheet in staging.

Read the row left to right. Use the episode and asset ID to find the slot, the ratio to set the canvas
and the brief to decide what must be visible. Check the partner ID, regions and depth flag before
making anything. Ask for missing words. A file name must never reveal the answer.

## Worked example · two square tiles

Episode 1 needs a grey tile, then the same tile with a white centre. Use **tilea** and **tileb**.
Keep both at 128 by 128 for this exercise. Lock camera position, focus, exposure and light, or
duplicate the drawing and edit only the centre layer. Keep the same crop and orientation. Paint the
square from pixel 48 up to but excluding 80 on each axis. A moved shadow counts as another change.

Open P36.08/tools/regions/index.html locally. A region is the selectable part of the picture.
On the earlier image draw a rectangle from (0.25, 0.25) to (0.75, 0.75) in normalized coordinates.
Give it ID centre and label Centre. Export the art block as block.toml. Copy the Contact sheet
regions array to the earlier row. Check both frames at final size. A region needs a pixel centre.
For this draft pair check, at least nine connected changed pixel centres must fit inside each region.
That is a detector threshold, not a usable finger target. Enlarge tiny details and separate overlaps.

Use a single clear foreground against a textured background for depth. Leave room around the subject.
Hair, glass and hard edges that tear on tilt need inspection. If the brief requests depth, use the
upright intake image and an aligned grayscale prediction, white near. Run
`python3 -B depth.py tilea.webp --near-white prediction.png --out inspection` from P36.06/tools/art
with local copies. Inspect both directions in preview.html. Keep the flat image if the map fails.
The exercise uses no model or depth file.

## Run the example offline

Use a fresh temporary directory with tilea.png, tileb.png, block.toml and the following e1.json.
Set H to the absolute proposals/book2/H directory and PIN to the independently reviewed SHA-256 of
P36.23/tools/art/tools.lock. Use the existing locked Python environment. Stop on any error.

```json
[
  {"id":"tilea","brief":"Grey tile","alt":"An even grey square","pair":"tileb",
   "regions":[{"id":"centre","shape":"rect","coords":[0.25,0.25,0.5,0.5],"altLabel":"Centre"}]},
  {"id":"tileb","brief":"White centre","alt":"A white square centred on grey"}
]
```

```sh
set -eu
python3 -B "$H/P36.23/tools/art/lock.py" --verify
stage=build/art/tiles
for id in tilea tileb
do
  python3 -B "$H/P36.02/tools/art/intake.py" "$stage" "$id.png" --as "$id" \
    --episode 1 --source illustrated --by Workshop --licence internal
done
cp e1.json "$stage/"
img="$stage/assets/img/e1"
export PYTHONPATH="$H/P36.11/tools/art"
python3 -B "$PYTHONPATH/pair_check.py" "$img/tilea.webp" "$img/tileb.webp" block.toml --map change.png
python3 -B "$H/P36.12/tools/art/sheet.py" tiles 1 --expected-lock "${PIN:?missing reviewed lock}"
```

Intake names each file after its ID and mirrors it under provenance/img/e1 as ID.asset.toml.
Keep the original and sidecar together for review. For generated work supply the actual source
generated, --tool and --model. Check change.png for stray marks and build/tiles-e1.html for both
credits and the pair verdict. Do not use an old page after a failed run. The eventual release
check is `studioc art status --episode 1 --release`. That integration remains pending.

Run `python3 -B proposals/book2/H/P36.21/test_guide.py` from the checkout root to reproduce the
example with temporary synthetic tiles and the pinned offline environment.

## Read the sheet at original size

Check the original dimensions and bytes beside each preview. A thumbnail can hide a 2049 px
edge even when the file fits in 450,000 bytes. Return any row marked “over budget” or “OWED”
before approval. A successful command only means the page was written.

For the ideal square before compression, the sheet's notation is
`1024 px at (48, 48)–(80, 80)`. On the first 128 × 128 tile that means columns 48 through 79
and rows 48 through 79. The last two numbers are excluded. The count measures connected
changed pixels, so a hollow shape can have fewer pixels than its box. Compression can change
the measured outline. Read the actual result and check outside the marked region too.

To check this example without opening a picture, run
`python3 -B proposals/book2/H/P36.21/test_guide.py GuideTest.test_review_coordinates`
from the checkout root with the sibling pair and sheet tools present.
