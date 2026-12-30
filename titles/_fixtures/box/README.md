# Turn and touch fixture

Run `python3 tools/assets/make_fixture_model.py` at the repository root.
All three files are original Studio geometry and geometric colour swatches,
licensed for redistribution with Studio. They contain no third-party material.

The box is 20 cm on each side, with 24 vertices and 12 outward-facing triangles.
At pitch zero, yaws 0°, 90°, 180° and 270° show red, green, blue and yellow.
Only the red and blue faces have selectable centres, named `front` and `back`.
The top is violet and the bottom cyan. The two WebP stills represent 0° and
180° from 3.6 radii away with a vertical field of view of 45°.

These test assets stay separate from the mini story's default pack. The compiler
test copies the GLB into `assets/model` and both WebPs into `assets/img/e1`
inside a temporary title and validates the binding for pin P01.
