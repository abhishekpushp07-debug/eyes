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
   never share a name.
2. **Everything hangs under its level.** A door, window or gap hangs under its wall. A level is lifted off as a whole.
3. **Metres.** Scale is applied. A level's origin lies on its floor and it carries its `height` in centimetres.
4. **Walls face the room.** A wall is a single sheet without thickness, its faces look inward, and only the cut edge on top is seen from
   everywhere. So a wall between you and the room vanishes. Whatever hangs on a wall looks the same way, or it would float in the air.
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
