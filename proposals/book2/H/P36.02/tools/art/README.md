# Offline image intake

Use the existing Python 3.12 environment and the versions in requirements.txt.
From this directory run the synthetic suite with no persistent images.

    python3 -B -m unittest discover -s tests -v

For a single writer in a dedicated staging folder use

    python3 intake.py STAGE INPUT --as sample --source illustrated --by studio --licence internal --episode 2

Episode defaults to 1. Generated work also requires --tool and --model.
Date defaults to the original file's UTC modification day. Pass --date YYYY-MM-DD
for a fixed provenance day across copies. Use identical native codec builds for
byte comparisons. Untagged RGB and grayscale inputs are assumed sRGB.
The first ladder quality meeting 450000 bytes wins. Difficult alpha may fail.

Image layout follows assets/img/e2/sample.webp. The build-only lookup mirrors
that path as provenance/img/e2/sample.asset.toml outside the asset scan.
Each file is replaced atomically. If interrupted between replacements, block
packaging until the measured hash matches the sidecar. Rerun from the original.
Manifest wiring, pack exclusion proof and final layout approval remain open.

Capture stdout as one JSON object per successful image for the P36.16
MediaBudget.Asset inputs. nextStepBytes measures the immediate next rung
on the same prepared pixels, even when it would increase size. Null means
the final rung. Retain the facts in build storage only. Verify the output
hash before associating these measurements with the staged file.

Run in the proposal tree with sibling P36.23 present. Intake verifies its
image-only lock before reading input and stamps lock_sha256 into every sidecar.
The compiler needs the P36.03 lock-aware reader. Pass the independently pinned
digest for this batch. Depth and production approval remain separate.

P36.03 rejects exact provenance field names as asset IDs in the decoded pack.
Intake now refuses these before staging either file. For example, use
`--as model-2` instead of `--as model`. The synthetic suite checks all nine
reserved IDs and a valid near match. Existing assets are never renamed.

Both outputs are staged before either replacement. If the image replacement
fails, intake restores the previous credit bytes or removes the new sidecar
when there was none. The last test simulates a busy image on first write and
on a credit-only update, then retries. An interruption or rollback error still
requires checking the pair against the original, including maker and licence.
Identical image bytes alone cannot establish that a credit edit succeeded.

The synthetic suite includes a 16-bit grayscale PNG with black, middle gray
and white bands. Untagged opaque unsigned grayscale maps 0–65535 to 0–255
before resizing. Convert keyed 16-bit transparency to RGBA and profiled 16-bit grayscale to sRGB before intake.
