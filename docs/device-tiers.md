# Display and effects tiers

Sample the device once at startup. Apply the first matching rule. A debug override takes precedence.

| Tier | Rule |
| --- | --- |
| Floor | Low RAM flag, less than 4 GB RAM, heap below 192 MB, fewer than four cores, or Android API below 26 |
| Reference | At least 8 GB RAM, media performance class 33 or newer, eight cores or more and refresh at least 90 Hz |
| Mid | Every other device including those with no reported performance class |

Read the memory info once and retain only the classification. The phone's low, standard and high settings map to Floor, Mid and Reference. They adjust effects and cache limits only. All story actions stay accessible at every tier. Check startup cost against 2 ms on a physical device.
