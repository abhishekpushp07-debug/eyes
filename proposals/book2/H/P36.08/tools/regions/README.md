# Region desk

Open index.html locally. Choose a raster image and optionally paste a binding
into the text box and press Apply block. Use a parent header followed by
regions, one assignment per line, double quoted strings and decimal arrays.
The parent header stays verbatim. This editor handles the subset below.
Apply edits before adding a region. Tab through all controls, activate with
Enter and use Select export then the system copy shortcut.

## Picture

Enter an ID and spoken label. Click opposite corners or enter x,y,width,height.
For polygons type successive x,y pairs. Add region appends this table.

```toml
[[art.regions]]
id = "box"
shape = "rect"
coords = [0,0,0.5,0.5]
altLabel = "Upper left"
```

## Pair

Choose Pair and open both images. Draw on either. Click centre and edge or
enter centre x,y and radius. Both views use the same normalized overlay.
Paste this table under the art entry used for taps.

```toml
[[art.regions]]
id = "dot"
shape = "circle"
coords = [0.25,0.25,0.1]
altLabel = "Round mark"
```

## Scan

Choose Scan. Add a rectangle and its words for each line. Export sorts by
top then left. Paste below the scan document header. The line field spelling
is provisional until the scan compiler is available.

```toml
[[doc.line]]
words = "Upper"
region = [0,0.1,1,0.1]
```


Run `python3 smoke.py` here with existing Playwright and Chromium.

Overlap is measured in the compiler's normalized image plane by integrating
nonzero-winding spans between edge crossings. A circle in a wide image looks
wider on screen. Its radius is normalized on each axis. Art warns above half
of the smaller area, allowing compiler rounding. Scan warnings retain 20%.

## Send regions to a review sheet

In Picture or Pair, apply the binding, open Contact sheet and press Select
regions to select the current saved array. Copy it into the picture's
`regions` property in the P36.12 manifest. For a pair use the earlier row.
For example, the Picture block above gives this value after compacting spaces.

```json
[{"id":"box","shape":"rect","coords":[0,0,0.5,0.5],"altLabel":"Upper left"}]
```

To bring back edits, paste just the array and press Apply regions before
changing modes or drawing. This replaces all regions and retains the current
parent header. An empty array clears the regions. Scan lines stay separate.
Run `python3 -B exchange.py` here with the same browser setup, the adjacent
P36.11 and P36.12 drafts and their existing Pillow environment.

A region still has to cover a pixel centre at sheet resolution. A tiny
shape can pass normalized geometry checks and fail the P36.11 mask check.
Enlarge it and check it on both pictures before approval.
