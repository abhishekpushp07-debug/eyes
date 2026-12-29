# P40.17 · Beginner policy

From this folder with Kotlin 2.x and JDK 17+, point STUDIO at the eyes checkout
5318a2bce38e7d2a08aaed51390d89613e977155 and run

```sh
set -eu
out=$(mktemp -d)
kernel="$STUDIO/kernel/src/main/kotlin/studio/kernel"
kotlinc "$kernel/Rng.kt" "$kernel/Hash.kt" ../P40.02/Interaction.kt *.kt -d "$out/test.jar"
kotlin -classpath "$out/test.jar" studio.sim.BeginnerCampaignTestKt
```

Create one policy per episode using the campaign RNG fork. Supply a stable
candidate order, the effective miss limit, director wait and P40.10 steps
available after that wait. Use zero misses where there is no limit or no
binding. Keep Level 0 options available. A null form denotes a decision.
Supply `isCurrent` using the original occurrence's identity, even across
resets to the same question. Serialize callbacks with replacement and verify the occurrence
in the writer. Read live options after the final accepted step. Reject a stale occurrence,
unconfirmed move or failed answer. A failed check fails the run. Count each
successful visit once in observer order, retaining ordinals for repeated
written hints. The test prints a deterministic synthetic top twenty.

P11.05 move wiring, authoritative writer receipts, P35.16 bound episodes,
engine stop checks and the real campaign-beginner.md remain open. This probe
uses only neutral IDs and does not establish title coverage or gate results.
