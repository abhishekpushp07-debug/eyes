# P47.18 · An idle phone draws nothing

From an extracted K checkpoint, run the following with JDK 17+, the existing Kotlin 2.5.0
and JUnit 4.13.2 jars, a fresh output path and D25 at 3782025e683d726332f8b1706c13dba84cb71737.
D_ROOT points to proposals/book2/D in that checkout.

```bash
bash K/P47.18/run.sh lib build-idle "$D_ROOT"
```

The isolated runner combines the five P47.13 tests, nine D P39.11 tests, three
IdleFramesTest controls and one D bridge. Only the external bridge needs hub and
service code. The runner compiles these drafts together for the control.

The nine screen names exercise the same transition-to-reading change under both
P47.13 vote modes. In the fake display an active animation vote injects one draw
during a five-second hold. All 18 active controls must fail before the settled
states can pass. A real rate vote does not schedule frames. Separate controls
inject one recomposition or one draw at the final millisecond and advance a clock
one millisecond short. Each must fail.

The bridge uses P39.02 access and P39.10 visits. It challenges the actual P39.11 row
every virtual millisecond. A changed display identity charges both fake counters.
One initial display, one formatting call, no changes for 59,999 ms, then one ready
display at 60,000 ms. Keep the host event-driven. The probe cadence is test-only.

For the phone suite, attach IdleMeter to independent composition and draw callbacks
on the serial test owner. Enter and settle each real screen, then call hold with
5,000 ms and advance through all work due at the end. Repeat on the title page
inside a minute boundary. Check an active animation first to verify the observers.
The real nine surfaces, Compose counts, P12.22 stability gate, P47.13 platform
wiring and device measurements remain open. Keep level 0, 2D, CAST-01, LOG_ROW,
P25.25, Book 1 owner GO, immutable approved P26.01 and P42.25 GO. No acceptance claim.
