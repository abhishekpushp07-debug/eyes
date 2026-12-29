# P44.05 · Choosing a save

From this directory run `JARS=/absolute/jars KERNEL=/checkout/kernel/src/main/kotlin/studio/kernel bash check.sh`.
Use JDK 21, the existing Kotlin 2.5.0 compiler kit, JUnit 4.13.2 and Hamcrest Core 1.3.
The runner compiles P44.04's public cloud types with the four kernel sources pinned at
`5318a2bce38e7d2a08aaed51390d89613e977155`. Only this isolated check uses
`fixture/Order.kt`, the exact four enum cases specified by P44.03. Exclude the fixture
from the product. No save model, migration or comparison is simulated.

## Caller responsibilities

Use one profile, title and immutable local revision for the observation and comparison.
Keep the original P44.04 `CloudOffer` for any subsequent action. Pass `Success(offer.meta)`
or the lookup failure to `SavePolicy.decide`. Only a successful lookup with null metadata
means the slot is empty. A missing local save goes to P44.11. A system backup is local
progress and follows the ordinary path.

Compare local to remote, in that order, using P44.03 on verified saves. Until verification
and comparison succeed pass null for order. A remote summary alone can never authorize
replacement. Consent off, lookup failure or inconsistent inputs produce no action.
An active session defers both replacement and the question until the title page.
Upload is an intent only. P44.09 prohibits dispatch inside a session and governs timing,
connection and throttling. Recheck permission, identity, both revisions and session state
before acting. Discard any stale answer and obtain a fresh decision. Show the quiet notice
only after a verified continuation was successfully installed. Leave divergent saves alone
pending a choice.

The four policy tests cover the decisions, clock independence, identical summaries,
permission, open sessions, failed lookups and incomplete comparisons. Real P44.03
lineage, P44.06 verification, installation, coordination and UI remain open.
