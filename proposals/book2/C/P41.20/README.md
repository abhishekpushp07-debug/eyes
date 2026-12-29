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
