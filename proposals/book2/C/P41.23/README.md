# P41.23 · Accessibility semantics

This draft adds SemanticsAudit.kt in the same package as Book 1 A11yAudit.kt.
Keep the original audit for geometry, images and contrast. The new checks use
P41.16 MergedNode within the testkit module. P41.06 and P41.07 still apply.

## Capture contract

Pass the complete ordered list of registered scene IDs to auditSemantics,
the exceptions file and one capture function. Preserve the returned sceneIds
for comparison with the actual registry. Invoke assertPassed on every run.
The renderer must establish which screen was captured. This draft cannot
discover missing registrations or verify a renderer from a scene ID.

For each scene, supply a structural root and every descendant exactly once
in visual reading order. Use the actual merged nodes. Mark non-stops, such
as layout wrappers, with focusable set to false. Obtain interactive status,
the visible control label, expected state and intended headings from the UI
independently of the observed semantics. Pass the observed heading flag,
the actual identifier when available and traversal stops from real focus
advances on that same publication. Structural root wrappers are excluded
from the node count. Missing metadata, shared nodes, duplicate scene IDs
and empty captures are errors.

- Name checks controls and headings for a nonblank accessible name.
- InternalName rejects a supplied identifier, common resource IDs, file names,
  paths and UUIDs. Supply the actual ID for opaque identifiers. Recognition
  by shape alone cannot distinguish every identifier from ordinary prose.
- Duplicate compares names in the nearest container after Unicode NFC,
  whitespace normalization and case folding to lowercase.
- Label requires the visible control label within its accessible name.
- State checks the specified state separately and detects a repeated state
  word in the name outside the visible label. Omit expectedState for stateless
  navigation actions.
- Heading checks that intended headings are marked.
- Order compares all expected stops with actual traversal by node identity.
  Controls and headings may not be omitted from traversal.

Each UTF-8 exception specifies one scene ID, one exact rule name and a reason
on the same line, separated by tabs. Suppressions are scoped to the pair.
Violations remain visible. Unknown, blank, malformed and duplicate entries
fail. A suppression that no longer matches anything fails assertPassed.
There are no checked-in suppressions.

## Isolated check

Run from this directory with Kotlin 2.x, a JDK and the existing coroutines JAR.

```sh
kotlinc *.kt ../P41.16/ScreenReaderRobot.kt ../P41.05/ScaledType.kt \
  ../P41.04/SettingRow.kt ../P41.04/SettingsHome.kt ../P41.04/SettingsHomeTest.kt \
  ../P41.03/SystemComfort.kt ../P41.02/SettingsV2.kt ../P41.02/SettingsMigration.kt \
  -classpath "$COROUTINES" -include-runtime -d /tmp/semantics.jar
java -cp "/tmp/semantics.jar:$COROUTINES" studio.app.audit.A11yAuditAllTestKt
```

The app test samples P41.04 settings rows from both openers at 2× text.
Its headings, merged trees and traversal are synthetic. This exercises
the rules and exceptions only. The all-scene registry, mounted semantics,
actual focus order, formal JVM check, Android and device proof remain open.
