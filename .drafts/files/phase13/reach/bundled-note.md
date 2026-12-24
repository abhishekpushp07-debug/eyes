# P13 fresh-install catalog discovery

The fresh-install check compares the independently compiled title directories with both `AssetPackSource.titles()` and the public catalog projection. In the original app test APK, both title packs were present but the archive had no directory entries and no flat title list. Under Robolectric the platform returned zero titles.

The proposed staging change writes the sorted identifiers of selected directories that contain both `index.json` and `title.pack`. It uses the existing platform list reader. The change affects staging only. Empty selections produce no file.

| Check | Result |
| --- | --- |
| Original app discovery | 0 of 2 |
| App discovery after staging change | 2 of 2 |
| Packaged list | 13 bytes, sorted and identical to staging |
| Empty release staging | 0 files, 0 bytes |
| Focused Android JVM checks | 2 passed, 0 skipped |

The two source overlays are `phase13/reach/bundled-catalog` and `phase13/reach/bundled-test`. The test results and asset checks are in `phase13/evidence/bundled`. This evidence covers Robolectric and release staging. It does not cover a physical device, a signed release or an explicitly selected release title.
