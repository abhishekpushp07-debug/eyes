# Compare bound image changes

Run in this directory with the existing Python 3.12 and Pillow environment.

    python3 -B -m unittest discover -s tests -v
    python3 pair_check.py earlier.png later.png block.toml --map build/change.png

Supply one validated P36.08 art block with normalized rect, polygon or circle
regions. Use opaque sRGB rasters at the same scale and dimensions. The PNG
path must be new. White indicates changed pixels. JSON uses the earlier
frame's pixel coordinates, with right and bottom bounds excluded. Exit 0
means all regions changed and no significant extra component was found in
the common area. Exit 1 describes a mismatch. Exit 2 signals an input or
output error.

The integer offset samples the later image at (x + dx, y + dy). A shift of
up to four pixels must improve both directional scores. Inspect the overlap
before trusting an edge. Cropped regions are rejected. Rotated, resized,
weakly textured or subpixel-aligned pairs need manual registration. Check
the strongest channel and local detail together. The synthetic thresholds
in pair_check.py still need calibration on an approved mini pair.

For each ID, inspect `details` alongside the existing `regions` verdict.
`pixels` counts covered pixel centres. If fewer than `minArea` fit, enlarge
the region or check the export resolution. A region covering no centre
remains an input error. Otherwise `largest` locates the biggest connected
edit inside the region. A null box means no visible change. Separate
patches do not add up, but touching corners connect. The reported bounds
use the same earlier-frame coordinates as the outside box.

Compare single-frame intake outputs. A multi-frame input can hide changes
after frame one. Raw high-depth grayscale can collapse two different
regions to identical white during conversion. The suite checks both refusals.
