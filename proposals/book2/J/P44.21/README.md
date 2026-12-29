# P44.21 · Outbound permission gate

Use one gate on the serialized adapter writer for one signed-in profile session,
client and title version. Its synchronous session reader returns the same reference
until any of these changes, then a fresh reference even for the same player.
Retire the old gate and its queued actions on a change. A gate created without a
signed-in player never becomes usable. Never sign in or infer consent here.

CloudSave needs the current explicit save choice for that profile and title.
Bind cloudAllowed to that choice and the P44.09 eligibility check for the pending
save. AchievementUnlock requires a chosen, current games profile on the title
page. Supply only P44.16 verified pending ids. The hub remains excluded until
architecture section 4.5 and the P44.01 list agree. The two permissions are
independent. These are synchronous checks, without callbacks or suspension.

Call send immediately around one matching adapter submission, with no extra
work or queue handoff inside the block. Recheck the exact player and session
after permission lookup. Nested sends and exhausted counters are refused.
Count admitted attempts per kind per gate, including calls that fail or throw.
Refusal returns null without invoking the block. Use non-null block results
to distinguish denial. Exceptions propagate and never trigger a retry here.

Run `JARS=/absolute/path/to/jars bash check.sh` beside P44.02 with JDK 21,
Kotlin 2.5.0, coroutines 1.11.0, JUnit 4.13.2 and Hamcrest 1.3. Five tests use
the identity fake and synthetic callbacks. The six-episode sequence models
episode ends and background events only. No platform, save or engine work runs.

Open checks include real consent and lifecycle wiring, P44.09, P44.16, exact
payload binding, complete season simulation, the Gradle checkOutbound task,
equality with both P44.01 rows and refusal of an unlisted row or an ungated
adapter call. This draft cannot by itself enforce which block a caller supplies.
