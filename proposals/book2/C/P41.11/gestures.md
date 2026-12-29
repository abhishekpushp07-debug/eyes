# Gesture alternatives

Keep alternatives available in the menu or show them on focus. The player
should never need to enable a separate mode. This inventory covers the
moving-finger gestures named by P41.11 and removal from the order row.

| Gesture | Tap alternative | Test and remaining evidence |
| --- | --- | --- |
| Drag the compare divider | Press left or right to move five percent of the frame | TapTwinTest divider, observed Wipe controls pending |
| Drag a day-page chip to a blank | Tap the chip, then the blank | TapTwinTest dayPage checks positional writes. Ledger UI and signing pending |
| Drag an item to the case board | Tap the item, then its slot | P34.05 host and target comparison pending |
| Drag between two lists | Tap a source row, then its destination | P32.06 host and target comparison pending |
| Drag a chip to reorder | Tap the chip, then its position | TapTwinTest positions and staleActions, real submission pending |
| Drag a chip out of the order row | Tap the chip, then remove | TapTwinTest staleActions, UI comparison pending |
| Move the loupe | Tap an arrow in the desired direction | Loupe movement and target comparison pending |
| Pan a magnified picture | Tap an arrow to move one step | TapTwinTest picture checks bounds and image coordinates. Viewer submission pending |
| Drag a range control | Press previous or next at either endpoint, then submit | TapTwinTest intervals compares ClockSurface submissions. UI comparison pending |
| Swipe a message | Select the same action in its menu | Message menu and swipe comparison pending |
| Pinch to zoom | Press plus or minus | TapTwinTest picture checks centre and edge coordinates. Viewer submission pending |

Each row still needs a mini-title click-only run and a comparison with the
corresponding gesture, including the submitted target where applicable.
