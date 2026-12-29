# P45.11 · Refunds and revocations

From the L pockets directory, use Bash and JDK 21. Set D to D P39.02, J to J32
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
query must be a failure at the adapter. Only supply a reason valid for this query.
The policy itself is pure and neither grants nor verifies purchases.

Keep the previous policy and exact locally authorized InProgress instance across
refreshes. Retire both on finish, profile switch, save replacement, restore or pack
change. Only the same installed unit can finish. All other access checks still apply.
No save, history or evidence enters the policy. The test compares a separate synthetic
file before and after removal. Actual save bytes and service recovery are unverified.

Production P45.10 wiring, proof verification, retired catalogue migration, mixed
removal reasons and durable finish permission across process death remain open.
All gates remain open. No real account, money, device or store is involved.
