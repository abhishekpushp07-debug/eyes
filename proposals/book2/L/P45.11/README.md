# P45.11 · Refunds and revocations

From the L pockets directory, use Bash and JDK 21. Set D to D27 P39.02, J to J38
proposals/book2/J and JARS to the existing Kotlin 2.5.0, coroutines 1.11.0, JUnit
4.13.2 and Hamcrest jars. Use absolute paths. Services and app compile separately.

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
The fixture supplies complete synthetic reasons. Production still needs a source of
authoritative reasons and a way to reject an invalid plan at the coordinator boundary.

The two standalone suites and ten JUnit tests include three partial retries. Two
old purchases leave for different reasons and three new ones arrive. When the second
acknowledgement fails, the disk and finish decision are committed, only the first
pending flag is cleared and nothing is published. An offline retry preserves the file.
The next complete query retains all three products or removes the first or second.
Each retry acknowledges only outstanding tokens still owned. The original playthrough
can finish. A replacement playthrough and the next episode require their passes.

Keep the previous policy and exact locally authorized InProgress instance across
refreshes. Retire both on finish, profile switch, save replacement, restore or pack
change. Only the same installed unit can finish. All other access checks still apply.
No save, history or evidence enters the policy. The test compares a separate synthetic
file before and after removal. Actual save bytes and service recovery are unverified.

Production P45.10 wiring, proof verification, retired catalogue migration and durable
finish permission across process death remain open.
All gates remain open. No real account, money, device or store is involved.
