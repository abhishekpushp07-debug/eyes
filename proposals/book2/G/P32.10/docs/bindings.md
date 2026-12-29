# Stage visibility

On a resolved `[[stage]]`, use `whileViewing = 'pin(a)'`, `'file(b)'` or `'thread(c)'`.
Optional whole seconds are `settle` (1–5, default 2) and `fallback` (8–45, default 20).
The item cannot open an episode, occur inside an outcome or overlap a deadline or real-time span.
Every path must already grant access. Coverage emits the target and fallback for each accepted stage.

Timing fields require a target. Use unquoted integers. Two viewing stages resolving to the same
item are rejected even if their anchor spellings differ. A separate ordinary stage can keep its
existing presentation fields. No cues are returned if any viewing stage fails validation.
