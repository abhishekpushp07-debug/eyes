## Clip viewer · proposed additions

| Gesture | Equivalent buttons | JVM check |
| --- | --- | --- |
| Drag the strip to a frame | Previous or next frame. Open a described instant for a direct jump. | ClipTwinsTest.tapAndDragSendTheSameTargets |
| Drag the start and end handles | Stop on each frame and press From here or To here. | ClipTwinsTest.tapAndDragSendTheSameTargets |
| Pinch or move the picture | Zoom in or out around the centre. Move with the four arrows. | ClipTwinsTest.zoomAndArrowReachThePinchAndPanTransform |

Use the focused controls or menu without changing modes. The hold alternative takes two presses.
The second press must confirm the same preview before the recommended timeout. Moving or changing
the answer disarms it. A paused frame remains until the player acts.
