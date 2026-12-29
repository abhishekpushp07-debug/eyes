# P41.20 · Waiting for the reader

Run here with Kotlin 2.x.

```sh
kotlinc *.kt -include-runtime -d /tmp/patient.jar
java -cp /tmp/patient.jar studio.ui.phone.PatientTransientsTestKt \
  $(find ../P41.* -name '*.kt' ! -name '*Test.kt' | sort)
```

Construct `PatientTransients(phone::recommendedTimeoutMs)` at the host.
Use one lifetime for each presentation. Pass the original item to a shade
or conversation retention callback before rendering. Reuse the existing store's
entry by identity. Supply monotonic milliseconds on one UI owner.
Call `focus` on accessibility focus changes, `contact` when the aggregate
pointer state changes and `tick` for scheduled checks. For example, call
`focus(9000, true)`, `tick(10000)`, then `focus(11000, false)` on a ten-second
banner starting at zero. It survives until release. Use `update` only when
supplying both current levels together. Schedule the next check
after nextCheckMs, or wait for a release if it is null and still visible.
An overdue banner disappears on release. Closing a lifetime retires its timer.

When replacing the display host for the same item on the same monotonic
clock, call `active.rebind(PatientTransients(newPhone), nowMs)`. This
queries the new port with the original base interval. A longer recommendation
extends the original interval. A shorter one cannot take time away. The new
timer inherits focus and contact. Reconcile both together with `update`
when the new surface reports them. Never call a retention callback again.
A stale sample leaves the old timer intact. A retired or expired timer
cannot be transferred. Both cases return null, so check the old timer's
`visible` flag before discarding it. Schedule only the returned lifetime.
Close on a new item or a change of owner, including a new armed controller.
This transfer does not restore timers after process death.

P41.12 HoldTwin already owns its fuse timeout. Use the phone recommendation
there directly. For an already armed P32.11 final control without a timer,
supply only the owner's cancellation action to armedTimeout. Close that lifetime
on confirmation, cancellation, rebinding or departure. Never add another
two-press state machine or change story clocks.

The JVM run scans supplied P41 proposal sources for Toast references and toast
calls, with positive fixtures. The integrated application scan, actual shade and
conversation retention, Compose dispatch, owner bindings and device tests remain open.

The optional host/PatientBindings.kt factory preserves the earlier phone port
call when the host can see P41.03. Keep the phone module free of that dependency.
Test it with the existing coroutines JVM jar.

```sh
kotlinc PatientTransients.kt host/*.kt ../P41.03/SystemComfort.kt \
  ../P41.02/SettingsV2.kt ../P41.02/SettingsMigration.kt \
  -classpath "$COROUTINES" -include-runtime -d /tmp/patient-host.jar
java -cp "/tmp/patient-host.jar:$COROUTINES" studio.ui.phone.PatientBindingsTestKt
```

## Book 1 phone queue and burst

Use one `PatientBanners(phone::recommendedTimeoutMs, initialCenter)` per
playback, including the restored queue watermark. Feed the same selection,
window, monotonic time and touched sequence on each change or deadline.
Use the returned center and schedule its adapter's absolute `deadlineMs`.
The queue still selects the four-second or 1.2-second base. A phone extension
survives a shorter reading. Explicit dismissal and lock still take effect.
Keep the shade on `shadeGroups` of the original selection.

On a display change during the same playback, use
`old.rebind(now, newPhone::recommendedTimeoutMs)` on that same clock.
Keep the returned adapter as the only publisher. A stale time or a second
transfer returns null. Capture each adapter directly in its timers and
dismissals. Never forward old gestures to the new adapter. The transfer
retains the queue and original display time, samples the new timeout and
retires the old deadline. While focus or touch is unknown, pass a null
window. With a transferred banner, omitting the window also waits until
the first complete snapshot. Report both levels together. Pass an explicit
`BannerWindow()` with no touch to release both. Lock, background and
current dismissals still use the normal window and selection inputs.
An overdue banner yields on release. The shade keeps both entries.

Use a separate `PatientBurst(batch, phone::recommendedTimeoutMs)` per batch.
Pass elapsed time and current holds on its visible rows to `advance`. Use
its return for `visible` and `ticks` and schedule `nextAtMs` relative to batch
start. A hold before the last row suspends the remaining arrivals. The
final hold uses the recommended timeout and releases when overdue. Drop the
adapter on departure. Both adapters replace the original scheduling step.
Use a live timeout query and resample after settings changes.

From this directory in Bash, set PIN to a 5318a2bc source root and KERNEL
and COROUTINES to the existing JVM jars. The synthetic test compiles the
pinned center and shade grouping with the list-based burst path. Temporary
copies omit Compose annotations, the text parser and BurstPlayback. JVM
lists stand in for persistent lists. Android host wiring and rendering,
the full source scan and actual device behavior remain open.

```sh
set -eu
p="$PIN/ui/phone/src/main/kotlin/studio/ui/phone"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
sed '/^import androidx.compose.runtime.Immutable/d; /^@Immutable/d' \
  "$p/notify/NotificationCenter.kt" > "$out/NotificationCenter.kt"
sed -e '/^import /d; /^@Immutable/d; /constructor(text: String)/,/^    )$/d; /A batch shares/,$d' \
  -e 's/PersistentList</List</g; s/persistentListOf()/emptyList()/g; s/\.toPersistentList()//g' \
  "$p/notify/BannerBurst.kt" > "$out/BannerBurst.kt"
kotlinc "$out"/*.kt "$p/shell/Shade.kt" phone/*.kt ../P41.03/SystemComfort.kt \
  ../P41.02/Settings{V2,Migration}.kt -cp "$KERNEL:$COROUTINES" -include-runtime -d "$out/test.jar"
java -cp "$out/test.jar:$KERNEL:$COROUTINES" studio.ui.phone.notify.PatientBannersTestKt
```
