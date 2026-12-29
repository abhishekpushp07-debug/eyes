# P44.10 · Asking once

Standalone Kotlin presentation logic. One serialized owner receives host events.
After the first episode finishes, the host can present a question for a signed-in,
unanswered title. Bind both buttons to the same sheet. Replacing the sheet or leaving
the screen makes older buttons inert. A false return from `answer` means the action
was stale, including when pressing the decline button. Never replay an old button
against a new profile, title or permission revision.

From this directory, use the existing JDK 21 and the Kotlin and JUnit jars identified
in P44.04. Use the same four kernel sources at 5318a2bc and adjacent P44.02 and P44.04.

```bash
JARS=/absolute/path/to/jars KERNEL=/checkout/kernel/src/main/kotlin/studio/kernel bash check.sh
```

The main source has no dependency on services. The standalone test exercises a
host callback using the real P44.04 fake. An app owner would call
`present(episodeOneFinished) { client.firstAnswer(title) }` on selection, completion
or identity changes. Retain the resulting sheet across redraws. Call `leave()` on
departure. Bind completion to the selected local title and obtain the action
synchronously. The service client checks the current profile and previous answer
again on use. Returning without answering preserves the unanswered state.

Seven cases cover eligibility, twelve declined transfer opportunities across six
episodes, explicit acceptance with a subsequent simulated background event,
selection and navigation changes, stale profiles and cold client replacement.
The tests drive each upload opportunity manually. The P44.09 scheduler, durable
settings, real episode completion, P41.04 host, lexicon, equal-weight controls,
rendering and SHOT remain open. P44.02 and P44.05 remain proposals.

The query is synchronous and local. Each presentation owns a fresh visit before
acquiring the action. Leaving or presenting again during that query invalidates the
outer result, even when the new client selected the same title. A null result from
the interrupted call must not dismiss the newer presentation. The service imports
in the standalone tests do not add a hub dependency.
For the real module graph, run the cross-module scenarios in the app tests and use
local callback tests in the hub.
