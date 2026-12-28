# P33.03 · Path checks for a resolved real-time anchor

Run here with Kotlin 2.x and a JDK.

```sh
kotlinc ../P33.02/RealtimeSpan.kt ../P33.02/PacingProfile.kt *.kt -include-runtime -d /tmp/bind.jar
java -jar /tmp/bind.jar
```

Pass complete, immutable routes and a route-specific timeout proof. Each blocking question with no explicit
deadline inherits the span end. Reports include silent time up to the cap even when the next timed item is
outside the span. The caller supplies normalized minutes, milliseconds and anchor IDs. Parsing, path enumeration,
real timeout proof and authored path verification remain separate compiler work.

A question exactly at the end may have a valid timeout path, but the director cannot open a new
question after completion. The draft rejects those bindings with BIND_SPAN_TERMINAL_QUESTION pending an explicit policy.
