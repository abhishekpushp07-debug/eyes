# P16.22 title portraits

The overlay adds an optional ChatPlugin.sessionAvatarStyle decorator around an existing RowStyle. Construct it once per host, plugin, palette and fallback style. Use the result as the list and header base style. Keep the existing kind styling, which supplies a neutral anonymous avatar and the SMS clip.

Only the displayed thread of the owning app can request an image. The avatar must be a valid asset ID declared by the single non-player direct contact. The title manifest must carry a valid canonical SHA-256 entry for that ID. Group, app, ambiguous and unknown contacts stay on the fallback style. The group model has no explicit group portrait declaration.

A mounted row or header measures its fixed target and requests the title's ImageSlot at twice the side length in dp, capped at 4096 pixels. The fallback stays mounted while the slot loads. The slot owns decode and cache lifetime. The adapter does not open files, launch prefetch or create a second bitmap cache. The test injects a delayed ImageSlot to observe matching 96 and 80 pixel requests while the controls remain 48 and 40 dp.

The combined overlay wires the decorator into both sessionHeader and sessionThreadList. Services without ImageSlot still use the existing style. Final route composition needs the shared app registration and kit style. The delayed slot test verifies the service boundary. Device decoding and cache ownership remain separate app checks.

## Separate media receipt

The app-side AppAvatarProbeTest by the media worker passed one test in 28.800 seconds. The real title-backed AppImages path accepted an operation-free direct AssetRef, decoded requests at 96, 80 and 96 pixels with two reads per cache owner, discarded stale hash results and denied requests after close. Those measurements belong to the media handoff and are excluded from this archive's test counts. The phone test verifies the corresponding request shape and dimensions at the UI boundary.
