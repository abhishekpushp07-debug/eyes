# P47.11 · Sound on a small phone

Run `bash proposals/book2/K/P47.11/run.sh lib build-audio` from a checkout or
`bash K/P47.11/run.sh lib build-audio` from the extracted checkpoint. Use a fresh
output path, JDK 17+ and existing Kotlin 2.5.0 and JUnit 4.13.2 jars. The runner
compiles P47.05 with the proposed P47.02 tier enum and stand-ins for the two
P23.02 data declarations. No audio, title or device access.

Eight JVM tests use fake handles. On each tier the stress test drives 5,000
visits across 40 app IDs, then rotates through five more synthetic title IDs.
It measures a 6,000,000 byte peak, 1,500,000 after critical pressure and zero
after background. P23.02 keeps its per-title ceiling of 1,500,000 decoded bytes
and six simultaneous cues on Floor, Mid and Reference. Lite allows four.
The 6 MB limit applies to all loaded cues together. P47.05 can reclaim cold
samples sooner. These are declared costs and synthetic traffic only.

## Host contract

Register one AudioBudget on the serial memory owner with a monotonic clock.
Call open with a fresh VisibleAudio for the current foreground screen and pass
that same instance to play. Supply one validated definition per title and cue ID
within a screen. Identical repeats are fine. Use a new title namespace for a new
pack revision. Shared visible samples stay pinned. Call expire on the owner at
the ten-minute deadline after leaving an app, even without another screen change.
Call background before replacing the engine or changing effective tier.
The tier is fixed at construction. A tier change also needs a fresh memory owner.

Use conservative decoded costs. Charge before loading, including pending work.
The backend cleans up partial allocations and returns null on refusal or failure.
Handle closure and reporting must be synchronous, nonthrowing and non-reentrant.
Post completions asynchronously to the same owner. Keep P23.02 readiness,
pitch, gain and throttling in the backend. A rejected play drops immediately.
The voice stream requires P38.13 path arbitration. A held path keeps text
available. The stream handles must never load a whole bed or voice into memory.

Real SoundPool sample unloading, asynchronous decode failure accounting,
stream playback, marks and fades, the expiry timer, P47.15 generated stress
input, Android integration and device measurements remain open. Preserve
P25.25, Book 1 GO, approved immutable P26.01, P42.25 GO, CAST-01, LOG_ROW,
level 0 and the 2D fallback. No formal acceptance.
