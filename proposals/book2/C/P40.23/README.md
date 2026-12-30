# P40.23 · Guidance in settings

Isolated JVM draft for the hub. The two rows use P40.12 GuideChoice
and the companion P41.04 SettingRow with SettingAction and editKey.
The hub production source imports neither the phone nor surfaces.
Those types appear only in the synthetic host test. The older overlay
has a different API and does not belong in this compilation.

## Binding the rows

Keep one GuidanceSettings on the serialized display owner. Pass a pure
presentation read that returns the exact settings opening or null while
hidden. A player, title or prompt change and every new opening must use a
fresh token even when the visible values compare equal. For an open
prompt retain the result of Prompt.openSettings. The prompt's ordinary
presentation is suspended while settings are visible.

Read the selected writer's accepted choice. Seed it once from the
accepted ComfortEdits.guidance, including any initial title preference.
Always publish both rows. Put settings.rows(choice) under Section.Guidance
in the linked map of SettingsHome. Publish a fresh pair after each
acknowledged action or new presentation. One control cycles through Full,
Light and Off. Its explanation follows the current position. The other
requests a replay. Keep the SettingAction and separate stable editKey
values when mounting the rows. Use the exact settings view and focused
row for a tap or reader action.

The choose and replay callbacks receive the captured opening. On the
single writer, verify the selected player, title, prompt and token again
immediately before writing. A changed owner refuses the old request.
Save the accepted choice and invalidate the current overlay before the
next evaluation. The composing host maps GuideChoice to the matching
CoachContext guidance. During an open question, complete the exact
settings opening once with returnFromSettings(token, replay). Replay
also refreshes the retained prompt's cached demonstration state. Between
questions the selected writer can call SkillBook.showAgain directly.
Keep the original first-use allowance, claims and dismissal. Never use
story reset or forget to request tips.

Return true only on a confirmed edit. An explicit false permits retry
on the same live pair if no replacement has arrived. On a thrown write
both actions are withdrawn, including a pair published synchronously
before the exception. Reconcile the external writer first, then rebuild
from its committed choice and replay result. Never automatically retry.
The hub's ordinary store revision cannot detect another writer's save.

## Reproduction

Use Bash, Kotlin/JVM 2.x and JDK 17+ in this folder.

```sh
set -eu
out=$(mktemp -d)
kotlinc ../P41.05/ScaledType.kt ../P41.04/SettingRow.kt ../P40.12/ComfortSheet.kt \
  GuidanceSettings.kt -d "$out/hub.jar"
kotlinc -cp "$out/hub.jar" -Xfriend-paths="$out/hub.jar" \
  ../P40.{02/Interaction,02/Skill,04/SkillBook,05/CoachPolicy,20/ReturningPlayer}.kt \
  GuidanceSettingsTest.kt -d "$out/test.jar"
kotlin -cp "$out/hub.jar:$out/test.jar" studio.ui.hub.GuidanceSettingsTestKt
```

The test evaluates the same policy and open prompt on the next synthetic
frame. It checks firstTime across every skill, preserved doneUnaided
flags and misses, and an independent player's book. SkillBook currently
exposes a completion flag per skill. Numeric completion totals, the
P40.01 wording and rules, P40.12 install persistence, P13.12 navigation,
live preference storage, localization and actual frame delivery remain
open. Keep P25.25, owner GO, approved immutable P26.01 book2-start and
P35.25 GO. No formal JVM, Android or device result is claimed.
