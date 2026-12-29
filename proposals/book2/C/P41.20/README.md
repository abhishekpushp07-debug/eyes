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
