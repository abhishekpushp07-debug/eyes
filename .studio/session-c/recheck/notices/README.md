# Private verification for notifications and chat lists

The baseline is session C revision `0897faba7bca9eeddd2cedf0ea7df3d28e42ef13`. The 50 rows in [verification.csv](verification.csv) compare P15 and P16 with the baseline ledger, the earlier private phone and list replay receipts, and the isolated candidate. A row with a passing behavioral check can still require installation, a screen reference or a device decision. The CSV does not edit or supersede the ledger.

## Reproduction

Use `./run --session /workspace/session-c --tools /workspace/tooling` with the prepared private session, its Git clone, its input restore tool, the installed Android SDK and the warm offline Gradle cache. The runner creates a temporary clone, verifies the pinned revision, restores the local session inputs, serializes Gradle on the shared build lock and exports only checked suite totals. `./run --prepare-only` validates the inventory, CSV, checkout and input restore without running Gradle. The private compiler task resolves the genuine mini fixture. No private title files or generated packs are bundled.

- `overlay/` contains the review candidate and synthetic regressions. The session ending consumes a localized presentation and event callbacks. The prior screen drops to CREATED during the final hold, which disables its active Back and dwell handlers. Sleep and arrival callbacks run once each while RESUMED. The host is responsible for routing back to the title and recording completion. The alert overload accepts a separate localized pill announcement. ChatLinks installs the host's list underneath its conversation. The list now waits for the first real emission before measuring. This preserves the saved key and offset when returning from a shade destination.
- `private/` contains scoped test bridges. The engine bridge reads the actual journal count and compiled mini. The phone bridge uses production navigation, notifications and shade. The chat walk renders the production list and a minimal viewport over actual revealed rows using production read tracking. It does not substitute a simulated director, engine or journal.
- `suites.tsv` contains the latest passing XML totals for each suite across several targeted runs. A newly corrected test replaces its earlier result. Repeated successes are counted once. `assertions.tsv` records explicit test expectations. Values marked ge are lower bounds and values marked eq are exact. Earlier opening and viewport counts referenced in the CSV are retained historical evidence from the private phone11 handoff. They do not inflate this run's suite totals.

## Check scope

The selected suite counts are 18 phone tests across seven suites and 20 chat tests across eleven suites. Earlier results on unchanged behavior were retained and the corrected tests were repeated. The complete portable command assembles all of these targets in one isolated checkout. The assembled runner was checked separately through its prepare-only mode. Both ktlint and project Detekt reported zero issues across all ten review files. No public Kotlin APIs, production Gradle dependencies or data models changed. The two bridge jars and the temporary Gradle test dependencies exist only inside the disposable checkout.

## Limits

The isolated host verifies the callbacks and rendered Compose semantics. Title-page installation, saved completion, a cold-process read restore, the Android accessibility focus source, actual TalkBack speech, physical vibration review and approved production screenshots all require their respective integrations or device checks. The current compiled mini includes six contexts. Both extended routing and the original three-kind subset are checked to avoid discarding valid routes.
