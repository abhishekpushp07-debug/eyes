# P45.11 · Refunds and revocations

From the L pockets directory, use Bash and JDK 21. Set D to D45 P39.02, J to J54
proposals/book2/J and JARS to the existing Kotlin 2.5.0, coroutines 1.11.0, JUnit
4.13.2 and Hamcrest jars. Use absolute paths. Services and app compile separately.
The regression uses P45.12’s session retirement hook in the test harness only.

```bash
bash P45.11/check.sh
```

The script runs EntitlementsTest, RevokePolicyTest, PurchaseCoordinatorTest and
ReconciliationTest. The latter supplies an optional plan to P45.10 using the exact
verified rows from one complete query. A failed query or an invalid proof leaves the
old file unchanged. A successful batch replaces purchases once, retaining configured
grants. Install the resulting finish policy on the single writer immediately after
commit. On an acknowledgement failure retry from disk without publishing new access.
Refresh delivery from the committed ownership via P45.07. A partial or ambiguous
query must be a failure at the adapter.
The policy itself is pure and neither grants nor verifies purchases.

Use one reason only when it applies to every loss. For mixed refunds and revocations,
pass a map keyed by the missing purchases in the current verified query. A missing or
extra reason returns null. Reject that query before writing or acknowledging anything.
An installed P45.10 planner returns null to reject the entire query, including
verified additions. The previous policy stays in force. A refusal proves no loss.
Production still needs a source of authoritative reasons.

The two standalone suites and 31 JUnit methods (21 coordinator, ten reconciliation)
include a readable account with an acknowledged pass and a new pending payment.
Settle the exact fake attempt. A spurious refund for the retained pass rejects the
addition before acknowledgement lookup. The account and marker bytes stay intact.
Retry on the same host with an empty removal map. The decision commits after the
grant reaches disk and before acknowledgement. Omitting the hook on a fresh fixture
allows the same addition without a policy callback. Each fixture acknowledges the
new token once and publishes once.

Three partial retries start by rejecting missing and extra reasons against a
readable account. Neither rejection changes its bytes or commits a decision. Two
old purchases leave for different reasons and three new ones arrive. When the second
acknowledgement fails, the disk and finish decision are committed, only the first
pending flag is cleared and nothing is published. An offline retry preserves the file.
The next complete query retains all three products or removes the first or second.
Each retry acknowledges only outstanding tokens still owned. The original playthrough
can finish. A replacement playthrough and the next episode require their passes.
The fake forgets a token's acknowledgement when its purchase is revoked. The test
checks the call history separately from the set of currently acknowledged tokens.

Keep the previous policy and exact locally authorized InProgress instance across
refreshes. On the single writer call `play.retire()` before discarding them on finish,
profile switch, save replacement, save restore or pack change. A delayed callback
may still hold both. The policy compares its captured identity with the one supplied
by the current playthrough. Retirement permanently clears that identity, even if
the same unit opens again. Only the same installed unit can finish. All other access
checks still apply, and a new verified purchase can still grant ordinary access.

Two cases suspend the first acknowledgement after replacing a refunded pass on disk.
The old coordinator retires and its late failure cannot clear pending or publish.
Reopening that account offline preserves the removal. Two complete retries acknowledge
the new purchase once and leave the committed file byte-identical. Replacing only the
coordinator lets the same playthrough finish. Ending play during the pause also closes
the captured policy, both immediately and after retry. Neither case grants a replacement
playthrough access to the refunded episode.

A reissued pass keeps its product ID and changes both its receipt and token.
Retire the first host while its acknowledgement is suspended. The old token
either succeeds before replacement with its reply delayed, or reaches the
store after replacement and returns NotOwned. The new host commits the new
receipt with no removal reason and pauses before acknowledgement. Release
the old response. It returns Rejected to the retired host. Reopen the file
with each receipt verifier separately. Only the replacement verifies.
The marker remains and nothing publishes until the new token succeeds.
The synthetic verifier does not establish production token provenance.

Repeat both old responses with the replacement acknowledgement cancelled
after the new receipt commits and before the fake accepts the new token.
Retire that coordinator and reopen offline. The failed query leaves the
new receipt bytes, pending marker and two prior decisions intact. The next
complete query retries only the replacement token. Release the old response
while that retry is suspended. Only the retry clears the marker and publishes,
once, with the same receipt bytes. This models cancellation on one writer.
Process death and durable account binding remain open.

After the same interruption, install a newer account header in the fixture.
Reject the replacement at verification before planning. Reopen and accept
the proof. The plan succeeds, but the format guard refuses the write.
Neither rejection nor either late old reply changes the file or marker,
commits a decision, checks acknowledgement status or publishes. Only the
fixture restores the saved bytes before the offline and successful retries.

The account-switch test crosses a delayed acceptance or refusal of the second
acknowledgement with the first or second purchase missing on retry. Switching from
A to B retires the live play. The captured permission must stop working immediately.
B has its own purchase, save and unresolved payment for the same product. Return
to A with a newer header before releasing the old reply. Neither the incompatible
read nor the stale reply may commit a policy, clear a marker or publish. Only
the fixture restores A’s original nonempty bytes. After an offline read, the next
complete query removes the missing purchase. Only surviving, unacknowledged tokens
are retried. If the second purchase disappeared, its unresolved marker remains.
A missing purchase alone cannot identify which pending attempt to clear.

The second account-switch test removes the first or second purchase before A’s
first incompatible read. The explicit revocation cannot match a readable purchase.
The planner returns null and the coordinator returns Rejected. With no claimed
loss the planner accepts an empty map and the disk guard rejects the newer format.
Both paths preserve the incompatible bytes. After the fixture restores A’s bytes
and an offline read leaves them intact, a compatible query commits the exact loss
and publishes once. Only then does the old acceptance or refusal return. It must
leave that single publication, policy, file and marker set unchanged. A missing
second purchase still has its marker. No format migration or automatic recovery
from an abandoned marker is implied.

The policy retains no save, history or evidence. Access reads completed episode keys.
The test compares a separate synthetic file before and after removal. Actual save bytes
and service recovery are unverified.

Production P45.10 wiring, proof verification, retired catalogue migration and durable
finish permission across process death remain open.
All gates remain open. No real account, money, device or store is involved.
