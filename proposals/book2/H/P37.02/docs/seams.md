# Viewer contract, edition 2 (proposed)

A saved view needs to recover the selected moment and illumination with the camera.
ADR-0021 in P37.01 sets the limits. Retain the original interface and model.
Use ModelRefV2 to wrap the old model and Viewer3dV2 to opt into these controls.
The original Scene3d.open(ModelRef) path stays unchanged.

Angles are degrees. Distance uses object radii. State is initially the first ordered
ID or null for a stateless model. The fake starts at azimuth 0 and elevation 45.
Held lighting accepts 0 through 360 and 5 through 80 respectively. Reject invalid
restores as a unit. Snapshots are detached ARGB arrays in row order. Null means
keep the still. The fake offers a deterministic test pattern up to 1,048,576 pixels
for an attached visible frame. No renderer or device measurement is implied.
