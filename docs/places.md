# Places: rules for whoever builds a room

A place is a room the player turns, enters, flattens into a plan and measures. It is made in Blender, by a script or by hand.
The plan, the pictures and everything that can be touched are read out of the model, so nobody draws or types them a second time.

**The look: a calm forensic scan.** Clay with quiet tints, soft light, shadow in the corners. Only four things shout: yellow numbered
markers beside things that can be touched, lettered discs where one can stand, small blue crosses where the tape holds, and one lamp.
No people, no brands, no writing apart from the markers.

## Start

```
python tools/place/house.py template.blend          a small room with one of everything, to open in Blender 5
tools/place/rooms/storeroom.py                      the same made by a script: the example to copy
```
In a script every call takes centimetres on the plan: x to the right, y to the top of the drawing, z up from the level's own floor.
In Blender one unit is one metre, z is up, and the lower left corner of the plan is the world's origin.

## Six rules, checked before anything is baked

1. **Names carry the meaning.** `kind.name`, with small letters, digits and single dashes: `level.` `floor.` `ceiling.` `wall.` `door.`
   `window.` `gap.` `thing.` `spot.` `stand.` `tape.`, and one part called `north`. A spot, a stand and a tape point are answers, so they
   never share a name. Only a level or an answer may be an empty.
2. **Everything hangs under its level.** A door, window or gap hangs under its wall. A level is lifted off as a whole.
3. **Metres.** Scale is applied. A level's origin lies on its floor and it carries its `height` in centimetres.
4. **Walls face the room.** A wall is a single sheet without thickness, its faces look inward, and only the cut edge on top is seen from
   everywhere. So a wall between you and the room vanishes. An opening lies inside its wall and never over another. Whatever hangs on a
   wall looks the same way, or it would float in the air.
5. **The origin is the point.** A spot's origin is where it is touched, and its `reach` is in centimetres. A tape point's origin is where
   the tape holds. A stand's origin is the eye, 150 to 160 cm up, and its own y axis looks where the person looks.
6. **Tints come from `clay.py`.** A thing gets one or two quiet ones. A new tint is added there, not in a room.

The order in which spots and stands are made is their number and their letter. The thing a spot is about has the same name: `spot.crate`
and `thing.crate`.

## What makes a room good to play

- Seen from a stand, floor nearer than two metres lies below the picture. Put things on the floor two metres away or more.
- Each spot and each tape point must be seen from at least one stand, and what hides something must really hide it: a shelf needs a back.
- Leave a hand's width between two things that can be touched, as seen from the stand they are asked from.
- Two or three tints next to each other are enough. A silhouette is recognised before a colour is.

## Ship it

```
tools/place/place.sh storeroom titles/_fixtures/p68          builds, bakes, draws, packs, checks and only then copies
tools/place/look/look.mjs <title>/assets/place storeroom build/look      the shipped files in the renderer of the app
```
About five minutes on four cores. `PLACE_SIDE=1024` bakes a quick, coarser atlas while a room is still changing. Limits stand in
`tools/place/budget.json`, and the checker says what is over which one and what to do. The steps stay in `build/place/<place>/`.

Needed once: Python with `bpy` 5.3.1, `numpy` and `pillow` (name it in `PLACE_PYTHON`), `@gltf-transform/cli` 4.5.1 from npm, and `ktx`
from KTX-Software 4.4.0. To look also Playwright with Chromium, and `filament.js` with `filament.wasm` from `filament-v1.82.0-web.tgz`
in the folder `FILAMENT_WEB`. The web build and the app must be the same version of Filament.

What comes out, in `assets/place/`: `<place>.glb` with one unlit mesh `level.<id>` for each level, `<place>.json` as a `PlaceRef` without
labels, and for each stand a still and a round. The background is #DDE1E4 in every picture and should be the same in the app. The camera
looks level and only the frame is moved down (`HORIZON` in `house.py`): in every picture the horizon lies a third below the upper edge.
Whoever lays the 3D view over a still needs the same frame.
- `<place>-<stand>.webp`, 3:4, with the lens of a camera that sees 75 degrees from its lower to its upper edge.
- `<place>-<stand>-round.webp`, a cylinder of the whole turn with the stand's own direction in the middle. A column is a direction, 8
  pixels to a degree, and a row is a height: `(800 / 3 - row) / 458.4` is the tangent of its angle.

Grey paint gets one warm hue in the bake (`quieted` in `bake.py`). Phones keep 5 bits for each colour, and other greys come out in patches.
