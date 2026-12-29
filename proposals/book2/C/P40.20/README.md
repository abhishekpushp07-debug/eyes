# P40.20 · Returning players

From this folder with Kotlin 2.x and JDK 17+, run

```sh
set -eu
out=$(mktemp -d)
kotlinc ../P40.02/Interaction.kt ../P40.02/Skill.kt ../P40.04/SkillBook.kt *.kt -d "$out/test.jar"
kotlin -classpath "$out/test.jar" studio.ui.phone.ReturningPlayerTestKt
```

Keep one ReturningPlayer per profile across title handles and story resets.
Use `ReturningPlayer.afterInstall` only on the serialized writer after it
has verified and committed a local installation. Bind `current` to this
exact active slot, profile, title, edition and revision. Check a unique
installation token by identity. Retire it before a switch, even if the
same player or title immediately returns. Keep this check pure. Use a
stable episode snapshot and a read-only lookup for the installed edition.
If the snapshot or lookup switches players, the old call stops before
the next lookup or use of its returned set. The old book receives no
partial knowledge. Serialize the final book write with player selection.
An absent book adds only learnt bits to P40.04. Reopen with a present book
after success, without retaining episode metadata. A full forget must retire
the install record too. J46 still has no P44.08 provider. A P44.06
inspection, P44.09 review or P44.11 action cannot prove installation.
The caller owns this evidence and must retire old prompts on player change.

For the older in-memory constructor, use only committed local input.
Retain the original bookPresentAtImport status and the finished-episode
snapshot with the restore record through host recreation. Opening a prompt
creates a local sidecar, so file existence cannot supply this flag. Clear
the restore record on explicit forget. Use the restored title only. A present
book, including an empty one, takes precedence. Missing-book skills remain
a view over the P40.04 book. This avoids recording unobserved answers or
demonstrations. Keep this view until a full forget or profile replacement.

Call `player.open(book, interaction)` once per question. It selects the same
primary as P40.08 regardless of the right option. A host with the primary
already resolved can pass it directly. A decision still has a primary skill.
Only scored questions with an alternative get a structural hint.

Retire the previous selection with `player.storyReset()` before changing
title or profile, even on an immediate return. If a borrowed question
changes the selection while resolving its primary skill, `open` returns
an inactive prompt. Discard it without presenting controls. It never
spends first use or writes to either book. For a previously resolved
primary, verify the original selection immediately before calling `open`.

Retain one P40.05 policy per prompt in surfaces. The phone has no dependency
on surfaces. Evaluate on the serialized guide owner, off the render thread.

```kotlin
prompt.whileActive {
    policy.visible(context, prompt.available, prompt.returning) {
        prompt.claim(context.stuck)
    }
}
```

Keep the prompt when visiting settings. Take the token from
`prompt.openSettings()` before suspending the presenter. While covered,
the prompt has no active presentation. Call
`prompt.returnFromSettings(token, replay)` once, with the committed replay
request for that opening. A reset, a closed prompt or an old token refuses
the return. On success rebuild controls with the new `prompt.presentation`
identity and the latest guidance setting. Keep the original policy and
foreground time. Never count the interval in settings as idle time.

For immediate replay outside a settings visit use `prompt.showAgain()`.
Replay clears shown flags across this player's titles. An untouched returning prompt can now
show the mark from level two. Its allowance and any previous dismissal
stay fixed. Use `book.showAgain()` between prompts. Close both the prompt
and policy on exit. On a story reset call `player.storyReset()` once on the
shared owner. All open prompts retire, while imported knowledge, shown flags
and spent first-use allowances survive. Use `player.forget(book)` for a full
reset. Calling the book directly bypasses prompt retirement. Other owners
do not share this in-memory lifetime. Supply the current guidance each frame.

Use the same prompt for P40.22. Recheck after each callback, before the next
side effect. The guard drops a result if that callback closed, reset or
covered the prompt. Keep any positive writer receipt even when a callback
opened settings before returning.

The P40.12 hub owns the install receipt independently of both reset paths.
Atomic installation across save and book, restoring the actual P44 book,
P10.14 host wiring, tips integration, install storage, Android process death
and formal gates remain open.
