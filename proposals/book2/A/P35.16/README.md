# P35.16 · Season results

This isolated JVM proposal validates observations supplied by a simulator. Its tests use synthetic records and controlled time. No real season ran. Both SIM and DOC are unverified.

## Simulator inputs

Give `SeasonCampaign.measure` the six ordered pack identities and their complete branch-to-condition maps from the compiler, three expected road IDs, the initial carry ID and the independent Book 1 seed schedule. Use `Rng(seed).fork(run.toString()).state` for each of 24,000 run indices. Derive all expected inputs independently of observed hits.

Run the existing campaign inside the timed callback with its standard policy mix. In its serial observer, emit each season once in scheduled order, including early stops. Propagate failures. Capture the first notice, actual pack identities, enabled features, branch hits, end reasons, rule violations and the sole Episode 5 road from traces. Use canonical IDs for the complete incoming and outgoing carries. The reducer checks continuity and consistency. It cannot verify the source of these observations or detect omissions in the compiler inventory.

The report gives road counts and fractions, per-episode distinct carry counts, top 20 by frequency with ID tie-breaks, every missed block with its condition and elapsed nanoseconds. The default monotonic clock includes the callback and aggregation. Profile any real result at or above 120 seconds before considering a limit change.

## Reproduce

With JDK 21 and `LIB` pointing to the Kotlin 2.5.0 embeddable compiler and runtime JARs, JUnit 4.13.2 and Hamcrest Core 1.3, run from this directory.

```sh
CP="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
mkdir -p build
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 17 -Werror -classpath "$CP" src/main/kotlin src/test/kotlin -d build/test.jar
java -cp "build/test.jar:$CP" org.junit.runner.JUnitCore studio.sim.SeasonCampaignBoundTest
```

## Open checks

Preserve P35.03, P34.21, P11.05 and P25.04 integration, P25.25, approved P26.01 and Book 1 GO. Connect the real observer, verify the six bound packs with all policies on CI and write `docs/book2/campaign-season.md` only from verified results. These synthetic controls give no campaign shares, coverage or CI timing evidence.
