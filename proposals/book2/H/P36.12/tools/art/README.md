# Offline contact sheet

Run from a single-writer project root with the existing Python and Pillow environment.

    p=proposals/book2/H
    export PYTHONPATH="$PWD/$p/P36.11/tools/art"
    python3 -B -m unittest discover -s "$p/P36.12/tools/art/tests" -v
    python3 -B "$p/P36.12/tools/art/sheet.py" mini 1

The tests generate their own temporary input. For the last command stage intake
under build/art/mini, with assets/img/e1 and provenance/img/e1 from P36.02.
Place e1.json at that stage root. Supply a nonempty JSON list in first-use order,
one row per picture with unique id, brief and alt strings. Optional regions use
validated P36.08 rows with altLabel. Set pair on the earlier row to the later
id for a P36.11 comparison against the earlier regions. Set depth to true for
a grayscale half-size sibling named ID.depth.png. The two offset previews
approximate tilt for review. No model or network is used.

Only build/mini-e1.html is replaced. Print it locally and keep all inputs and
outputs out of packs and source control. Missing images show a generic owed
placeholder. The ordered export, approved placeholders, depth producer and
owner review of real material remain separate.

For current P36.02 intake, append `--expected-lock "$PIN"` to the sheet command.
Set PIN independently to the lowercase SHA-256 of the reviewed P36.23 tools.lock.
Use no flag only for a legacy unpinned batch. A locked sheet requires matching
pins, actual output hashes and nonblank credits for each present image. Missing
images remain owed. A failed check leaves the previous page in place. Check the
command exit status before opening it. The compiler still validates full records.
The tests also use P36.02 and the existing P36.23 pinned Pillow environment.

For a compared pair, match the numbered outlines to the list below the
verdict. Each line gives the largest connected edit in that region.
The outside line flags unmarked edits at or above the same threshold.
Bounds are original first-image pixels with the right and bottom excluded.
An owed pair has no measurements. Thresholds await owner calibration.

Check the dimensions beside the byte count before approving the sheet.
A 2049 × 32 solid WebP fits the byte cap but exceeds the longest side.
The sheet now shows over budget even when the thumbnail looks small.
The test command above covers both orientations and a larger file under the pixel limit.

Picture IDs follow the intake rule even for missing files. Use lowercase ASCII
letters or digits separated by single hyphens or underscores. Leave provenance
field names reserved. This does not change title IDs. Run the suite above.
In test_invalid_picture_is_not_an_owed_placeholder the missing tile-2_b is
owed. Replacing its ID with tile.depth would make a depth companion eligible
as a picture. That input now exits 2 and preserves the previous sheet.
