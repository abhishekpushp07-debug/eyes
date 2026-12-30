# P41.04 · Settings in sections

Keep SettingRow.kt in the hub with P41.05 kit types. SettingsHome.kt and its
tests here are a host proposal requiring both platform and hub. The hub
module alone cannot import platform. This isolated check adds no dependency.

From this directory with Kotlin 2.x, a JDK with fonts and COROUTINES pointing to
the existing kotlinx-coroutines-core-jvm JAR, run

```sh
kotlinc *.kt ../P41.02/SettingsV2.kt ../P41.02/SettingsMigration.kt \
  ../P41.03/SystemComfort.kt ../P41.05/*.kt -classpath "$COROUTINES" -include-runtime -d /tmp/home.jar
for test in SettingsHomeTestKt SettingsHomeShotsTestKt; do
  java -Djava.awt.headless=true -cp "/tmp/home.jar:$COROUTINES" studio.ui.hub.$test
done
```

Pass one settings writer, the active title if any, a display scope and the opener.
Collect view and bind each reader node to its exact SettingsView and SettingRow.
Use the label and effect for its name, expose the value as state and read the
source when present. The spoken property is the full phrase for narration. It separates sentences
without adding a second full stop to an effect that already ends in one.
Keep focus only while the same actions remain. After checking the current
root and actual focus on the display owner, return home.activate(screen, row)
or home.back(screen) directly to the reader. A false result requires a fresh
input. Never look up a replacement by position, label or value.
Pass readingRows to build the four P41.19 rows from the same writer and session
sample. Show each preview beside its row. Keep the preview's spoken label separate.
Pass applySession to update the running presentation. The size control cycles in 25% steps.
A title caption edit stays local. Phone requirements leave the saved choice intact.
Back retires the page and exits once at the root. Cancel the scope before replacing a
title so an old control cannot write or exit. The shared P41.05 function handles scale.
The JVM tests also reuse P41.05 test font measurements.

The host supplies linked rows for time, guidance, delivery, language and about.
Those modules own their edits and persistence. Bind a writer that may refuse an
edit with `activate = SettingAction { writer.commit(visit, choice) }`. The reader
gets that Boolean even when the screen is current and the visit has retired.
An accepted no-op may leave the revision unchanged. A plain Unit callback
only confirms dispatch, so never wrap a fallible writer in a plain trailing
lambda. While any row callback is running, the same SettingsHome rejects
nested reader presses and ignores nested taps, even on newly rendered rows.
Back and cancellation remain available. A thrown error propagates without
a retry. If the store revision changed during a linked callback that threw,
the home refuses further input on its callback and any replacement for the
same control observed during the edit, including a binding that appeared
and disappeared before the throw. Supply a stable `editKey` token per
control, such as separate enum entries, when rebuilding a section. Tokens
are compared by identity. Without a key, any new unkeyed callback in the
same section could be the replacement and is held too. The hold survives
Back, re-entry and a temporarily empty section. Weak references let the
home reject a retained action without keeping its writer alive. Unchanged
sibling callbacks remain available. A revision alone cannot establish
which choice the owner saved.

Give every player, title or opening change a new token. Before starting
a delayed read, capture `home.beginReadback(screen, opening, active)` on
the display owner. Pass the exact section view and opening, with the
current token or null. A null result declines the request. Keep the
returned handle with that one read. Resolve the original writer's outcome
separately, even if the page has closed. Back on the display owner, call
`home.publishReadback(read, active) { linked.value = fresh }` with the
then-current token or null. Install only verified rows with fresh callbacks.
Reading the store, changing players and editing preferences belong outside
the block. A later read, Back or a linked edit that succeeds or throws
retires the earlier handle, even if the edit left the screen and settings
revision unchanged. A failed begin or an explicit writer refusal leaves
the current read alone. Delivery consumes its handle even
if publication throws or changes nothing. A false result means stale or busy.
When a queued result is cancelled between disk and display, call
`home.cancelReadback(read)` on the display owner. Only the current
handle can be retired this way. A late cancellation leaves the newer read
alone. Retiring a read has no effect on a committed edit.

P41.03 ComfortPort publishes a fresh validated snapshot on each distinct
change. The read captures that snapshot by identity. If the phone changes
and then changes back before a display turn, the old read is refused even
when the visible values never changed. The page still accepts a fresh read.
Other SystemComfort adapters can expose values without stable identities.
Use explicit cancellation there when a change invalidates the result.
An upstream transition that never reached the port cannot be detected here.

Start a new read for the current section if needed. Never apply an older
result to a new handle or resubmit the original edit. The writer must
reject stale actions itself, including actions the home never observed
because StateFlow conflated them. It owns external stores, asynchronous
writes and edits shared across homes. The guard cannot police direct
assignments to the host's linked flow.

Publish immutable maps and lists on
the display owner. Use a StateFlow that retains its published map instance until
the next change. Keep the same row instance for an unchanged binding. Replace
the row and its callback when the owner or captured value changes, even if the
spoken description stays the same. Retained actions check that the source row
is still present in that section. A removed binding must use a fresh row when
republished. Local reading controls keep applying edits to the latest values
while the same page is open. A raw tap has no dispatch result. Reader actions
add a stricter publication check, including changes awaiting a queued render.

The synthetic Time test replaces the callback with and without a wording change
from both openers. It retries the old action before and after Back, checks the
current action after an unrelated section update and reopens the saved clock choice.
The queued test accepts a same-value edit, retires a writer before each
replacement across Back and re-entry, then checks the calls, revision, visible
and spoken values, saved file and return. It also reverses a published phone
change before display and checks that only a fresh disk read can bind.
Each refusal and successful edit
also triggers a nested reader press and tap to check single dispatch.
The missing reply test checks both the original binding and a replacement
with identical speech. It tries reader and tap input across Back, reopens
the saved choice and makes one fresh edit using the reconciled value.
The delayed Time test uses a separate clock writer. After Back, its next
edit leaves the settings screen unchanged. The earlier read cannot publish
over it or cancel a more recent read, and the saved value is read from disk.
The nine in-memory JVM layouts cover Home, Reading and Time on a 320 dp
scroll surface. They reopen the saved multiplier from disk, draw at the
session scale and check each line’s ink. The phone at 2× and the player at
2× must give identical pixels for unchanged controls. The text size control
itself shows and announces the selected multiplier, which differs between
these cases. These layouts use an unconfined scope.
Actual hub and shade routes, density updates within a frame, platform services, Android
screenshots and assistive technology remain unverified.
