# P28.06 · Incoming controls

Partial JVM proposal. Sixteen synthetic tests cover a performed answer, choice roles, inert controls, expiration and fallback, restored projections, withdrawn or foreign grants, loss of selection and reentry after an uncertain submission. Four cover the reply sheet boundary.

For each pointer sequence on Answer or Decline, create one `IncomingSlide` and pass the host's positive finite travel threshold in pixels. Call `finish` with net horizontal and vertical travel and active time at release. Negative vertical travel answers and positive travel declines. Vertical travel must reach the threshold and exceed horizontal travel in magnitude. A second finish on the same sequence has no effect. A cancelled sequence is discarded. The 8 px fixture exercises the boundary and does not set a product threshold. Message remains a button. The host must use `enabled` to keep inert controls still. The JVM model covers release only.

Pass the exact resolved ring time as `Offer.Choice.durationMs` for timed choices. P28.05 accepts two through six whole three-second cycles. The default remains 18 seconds. Invalid durations are rejected before issuing a grant. The same timer retains the active budget across detach.

Call `openReply` on the active window. Only the returned object can confirm the single offered option. Canceling restores the controls and leaves the ring running. Opening, closing or reopening never grants extra time. Confirmation samples the same clock and timeout wins an exact tie. A detached window loses its sheet even if the final clock sample regresses, in which case the last valid time is retained. A replacement window must open its own sheet.

`press(Message)` remains available for a trusted, already confirmed reply such as the P28.21 interruption probe. Once a sheet opens, direct message submission stays disabled for that grant across cancellation and reattachment. Missing roles and stale or copied confirmations have no choice authority.

One serial writer authorizes each unique occurrence outside the two restored selectors. The holder supplies active monotonic milliseconds and detaches before a pause. Selection loss withdraws the grant on the next sample. The writer must explicitly withdraw if the selected host disappears without a final sample. Detach preserves the unspent budget. A new host requires the original grant and matching opening. A terminal decision retires the grant before calling the receiver, including if the receiver throws. There is no automatic retry.

The issuer and its issuance history live in memory. A missing or uncertain independent record must hold the call. No restored screen may call authorize. Losing or rolling back the issuer itself and authorizing again could duplicate a release. Durable recovery and actual engine submission remain open.

The pure input boundary omits the plugin, UI, audio and Android lifecycle. P28.09 and P28.10 still own compiled role validation, multiple scripted labels, rendered sheet and actual thread effects. SHOT for contact, unknown and small phone remains unrun. P28.04, P28.05, P13.04 and P12.06 remain prerequisites. Retain P25.25, Book 1 GO and P26.01 holds.

Run from this directory with Bash, JDK 21 and LIB pointing at the existing Kotlin 2.5.0 and JUnit 4.13.2 jar directory. The script builds engine and calls separately and runs the three focused test classes.

```bash
bash verify.sh
```
