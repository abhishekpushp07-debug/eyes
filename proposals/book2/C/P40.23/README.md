# P40.23 · Guidance in settings

Isolated JVM draft for the hub. The two rows use P40.12 GuideChoice
and the companion P41.04 SettingRow with SettingAction and editKey.
The hub production source imports neither the phone nor surfaces.
Those types appear only in the synthetic host test. The older overlay
has a different API and does not belong in this compilation.

## Binding the rows

Retain one GuidanceSettings on the serialized owner across navigation,
redraws and player changes. Both getters must be pure. The presentation
getter returns the exact settings opening or null while hidden. A player,
title or prompt change and every new opening need a fresh token even
when the visible values compare equal. For an open prompt retain the
result of Prompt.openSettings. The question is suspended during settings.

Pass player = { selectedPlayer } for a shared owner. Use a stable identity
per player across titles and switches away and back. Return null while
there is no selection. Never reuse a retired player's identity. The
three-argument constructor uses Unit for a single-player writer only.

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
on the same live pair if no replacement has arrived. A thrown write
withdraws both actions for that player, including a pair published
synchronously before the exception. A replacement player's pair stays
usable after the failing write unwinds, even with identical edit keys. After a lost choice reply, read the selected writer's
persisted choice before publishing again. The hub's ordinary store
revision cannot detect another writer's save.

## Replay readback

Keep the failed replay's original opening with its writer. Both edits
can consume the prompt return, so a thrown replay blocks both for that
player through any number of fresh openings. Other players can still
edit their settings. Never resubmit an uncertain replay.

With the original player selected on a fresh settings opening, verify
the original writer's settled outcome against its persisted flags,
choice and retained prompt. For a verified commit or verified absence
of a commit, return the writer's ReplayResult containing the opening
of the request it actually settled and its saved choice. Never substitute
the opening currently being queried. Return null while uncertain. Reading
the current choice alone cannot establish whether replay cleared flags.
Never start a second prompt, claim again or clear flags during readback.
Retire the old prompt normally on a profile change.

For a separate display, take a P41.04 read handle before starting the
read. On the serialized owner, deliver the verified result with that
handle. The linked map must preserve the other sections.

```kotlin
settings.reconcileReplay(original, current, publish = { fresh ->
    home.publishReadback(read, activeOpening()) {
        linked.value = linked.value + (Section.Guidance to fresh)
    }
}) { verifiedResult }
```

Publication must return true only when the display accepted these rows.
A missing saved choice, refusal, exception or replacement during delivery
leaves the original player's actions blocked. The replacement player's
actions stay independent. Both actions remain inert during publication.
Only the accepted pair can receive a fresh tap. Capture a new handle
and read again after a lost delivery, even when the labels still match.
Keep the three-argument reconcileReplay call for immediate owners with
no separate display handoff. Those owners issue their own fresh rows
from the saved choice after a successful read.

A late result for another request, an absent or wrong player, stale
opening, failed read, nested call or synchronous replacement of the rows
during readback cannot release the block. Retry the read with the current
publication. No edit is retried automatically. The old pair stays dead.
A further edit requires explicit input. The in-memory guard
does not replace durable writer recovery across process death.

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
flags and misses, and an independent player's book. A second case loses
the acknowledgement after the prompt has actually cleared flags. It
changes players, rejects stale and interrupted readback, then reopens
both file-backed test choices and books. A third case rejects an earlier
writer result during another uncertain reset with the same player and
identical visible controls. A fourth loses a publication after a verified
read, then refuses a delivery and replaces the player during another.
It checks the saved choice and book for both outcomes and requires a
fresh tap after a confirmed non-commit. SkillBook currently
exposes a completion flag per skill. Numeric completion totals, the
P40.01 wording and rules, P40.12 install persistence, P13.12 navigation,
live preference storage, localization and actual frame delivery remain
open. Keep P25.25, owner GO, approved immutable P26.01 book2-start and
P35.25 GO. No formal JVM, Android or device result is claimed.
