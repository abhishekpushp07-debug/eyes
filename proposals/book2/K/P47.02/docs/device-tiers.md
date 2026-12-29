# Display and effects tiers

P47.02 isolated proposal. Call `deviceTier(manager, refreshHz)` once at startup and retain the typed base tier. Use decimal GB (1,000,000,000 bytes) as in the existing probe. The first match wins.

| Base tier | Rule |
| --- | --- |
| Forced selection | A debug override can choose any of the four entries. Clear it to use the device classification. |
| Lite | System low-RAM flag is set or RAM is at most 3 GB. |
| Floor | RAM is at most 4 GB, heap class is below 192 MB, CPU count is below four or Android API is below 26. |
| Reference | RAM is at least 8 GB, media performance class is at least 33, CPU count is at least eight and refresh rate is at least 90 Hz. |
| Mid | All remaining devices, including those with an unknown performance class. |

The proposal includes exactly 4 GB in Floor. One byte above 4 GB qualifies for Mid if the other Floor checks pass. Higher-memory devices can still fall into Lite or Floor.

## Effects and settings

Call `base.effectsTier(batterySaver)` with the current saver state. Reuse the original base, including a debug selection, for every event. This preserves the base for cache limits and restores the effects tier when saver turns off. These choices only govern rendering and cache cost.

| Base | Saver off | Saver on | Existing settings label |
| --- | --- | --- | --- |
| Lite | Lite | Lite | LOW |
| Floor | Floor | Lite | LOW |
| Mid | Mid | Floor | STANDARD |
| Reference | Reference | Mid | HIGH |

The three settings labels cannot distinguish Lite from Floor. Use the typed tier for effects. Uppercase field aliases preserve direct references to the previous constants. Enum names and ordinals change. Before integration, audit serialized values and update every switch to cover the four actual entries explicitly.

## Verification limits

The isolated JVM tests exercise synthetic descriptions, debug selection, saver transitions and labels. The runner checks the probe and four current K consumers. See README for scope. Android sampling, live power events, debug UI, wider repository switches and the physical device startup target of 2 ms remain unverified.
