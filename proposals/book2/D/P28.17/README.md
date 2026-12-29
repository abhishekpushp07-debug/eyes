# P28.17 · Missed calls

Partial JVM proposal adapted from the earlier notice draft. A phone badge counts unseen runs as in P28.13. Sort by descending day, story time and reveal order before grouping adjacent calls by contact and kind within a day. An unseen backdated occurrence reopens a run. The lock screen stacks all unseen misses by contact ID. Preserve supplied wording for each single event, including plural events. A stack of several events uses the host lexicon with their combined count.

One serial writer retains the selector, observations and a read-only view of the host’s seen IDs outside both copies. The host mirrors only successful full-log acknowledgements from P28.13. Its production callback remains open. A tap requests the log once per frame and never acknowledges history. Withdraw before changing selection, even across equal histories, or retiring the shell. The receiving navigator must independently authorize a visit and reconcile uncertain requests before reattachment. Only an independently delivered live occurrence supplies arrivalId. Restoring or unlocking a snapshot supplies none. Install only for a declared calls app.

Five synthetic phone tests exercise the P28.11 shell, navigation, lock stacks, acknowledgements and stale views. AgreementTest compares a backdated and split history against P28.13 with a manual visibility mirror. The script compiles a single JVM harness with P28.04, P28.11 and P28.13. The phone source imports only the engine and Kotlin. No actual title, conversation pills, Book 1 router, Android, durable recovery or module build verified. P28.11, P28.13, P15.11 and P15.06 remain prerequisites. Preserve P25.25, Book 1 owner GO and approved immutable P26.01 holds. The formal JVM check remains unverified.

Run here using Bash, JDK 21 and LIB pointing at the existing Kotlin 2.5.0 and JUnit 4.13.2 jars.

```bash
bash verify.sh
```
