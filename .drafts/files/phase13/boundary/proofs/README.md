# Isolated Android release proofs

The harness works entirely inside `proofs/runs/trial-*`. Every run starts with a fresh snapshot unless an existing trial path is supplied. The files are private test evidence. They are unsuitable for distribution or publication.

## Run

From this directory, prepare a trial for the current host sources, then choose the checks needed.

```bash
trial=$(./release-checks prepare host)
# For the integrated save variant instead, use this command
# trial=$(./release-checks prepare durable-host)
./release-checks validate "$trial"
./release-checks positive "$trial"
./release-checks negative "$trial"
./release-checks marker "$trial"
./release-checks solo "$trial"
```

For all four checks in sequence, use `./release-checks all "$trial"`. Preparation and validation never invoke Gradle. Build modes stop on unexpected errors and preserve the per-step logs in the private trial directory. Recreate the trial after any host changes. The optional source argument accepts `host` or `durable-host` and their exact absolute paths. Supplying no source selects `host`. The command `python3 -B audit-host.py "$trial"` independently inspects build definitions and source inputs, without compiling them.

## What changes

The snapshot includes the host’s tracked and new source files, the mini fixture source and the template manifest used for release identity checks. It omits test snapshots, prior build outputs, project caches, version control metadata, documentation, authoring folders, other titles, local SDK settings and signing files. The manifest records the host revision and hashes the working files because the reviewed changes may still be uncommitted.

The original and solo copies retain the product identity. The positive and negative copies use the trial application id `app.northquay.daybook` and label **Northquay**. Three original adaptive vector layers depict a two-colour open book, a page ribbon and a warm four-point star. The monochrome layer preserves the silhouette. The temporary identity replaces all three old layers together with their marker string. Every production check, packaging rule, release task and shrinker rule remains identical to the host. The two release copies start byte-identical.

The harness loads the Android and JDK environment from `/workspace/env.sh`, uses `/workspace/runB/analyzer-env` for SDK resolution, and sources `/workspace/runB/sign-test` only in signing or certificate-check subprocesses. It never stores a private key or password in the trial project. It disables Gradle’s configuration cache for the experiment and runs offline. APK signature verification uses the SDK verifier and compares the signer certificate fingerprint with the public certificate exported in memory from the external trial keystore.

## Evidence and pass conditions

- **Positive** runs `:app:checkReleaseContentsRelease sizeReport`. It requires a successful package scan, verifies the release APK signature and application id, checks that no title assets were shipped, and rejects debug or gallery packages in the defined DEX inventory. The AAB must contain no title assets. The report must have numeric arm64 and v7a rows, category tables and largest-file tables. `size.md` preserves the measured report. Byte counts remain informational in Phase 13.
- **Negative** compiles the real mini title in the original copy using `:compileReleaseTitles -Pstudio.titles=mini`. It checks release metadata on all three packs and copies the compiler bytes into the negative copy’s release-only assets. The negative invocation of `:app:checkReleaseContentsRelease` supplies no title property. The run counts as evidence only if the intended task rejects an unrequested fixture, every pack in the negative APK matches the strict compiler output byte-for-byte, and the APK has the trial signature. A compile failure, bad key or development pack cannot satisfy this check.
- **Marker** requests `:app:checkIdentity :app:bundleRelease` with the original placeholder. The expected failure must identify the identity task and the instruction to replace the placeholder icon.
- **Solo** builds `:app:assembleDebug -Pstudio.solo=mini`. The APK must include the mini title, contain no other title, and have no defined class in the hub package.

Each APK inventory comes from `apkanalyzer dex packages --defined-only`. The proof checks class definition rows and fails if that inventory is empty. Method names and references do not count as defined classes. Release obfuscation is checked separately by the unchanged product scanner against its R8 mapping. Package listings, logs, fixture packs and APKs stay in the isolated trial. Only aggregate results should be reported outside the trial.
