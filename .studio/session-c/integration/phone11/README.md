# Private phone and conversation verification

Keep this directory outside the public repository. It contains source overlays, test adapters and numeric receipts for Session C. It intentionally omits private inputs, title text, raw journals, screenshots, packs, caches and build logs. The original session helper and inputs must remain in their own directory.

## Run

Use a Linux Android build environment with the repository's pinned JDK, SDK and Gradle caches. In the cloud workspace, source /workspace/tooling/env. Run the following commands from this archive's root. A local C checkout and the original session helper are expected under /workspace/session-c. Set the session path and use --repo for another local checkout if necessary.

```sh
source /workspace/tooling/env
revision=510acab9aae60d06d500b7d2b264c24e994f6c31
python3 notice-host11/run /workspace/session-c --revision "$revision"
python3 list11/run /workspace/session-c --revision "$revision" --integrated-ui --viewports
```

Both scripts support --prepare-only and --allow-downloads. The default is offline. Gradle jobs run under a shared file lock. Each helper checks out an isolated local copy, restores the original inputs through session.py, compiles the packs and runs scoped tests. The temporary build is discarded. The baseline must have the full B history through 5fee90a99298d0113ed64c2c87d90310d7b3f87f available as local Git objects for the opening simulation. The scripts make no Git writes to the source checkout.

The opening and list rehearsals originally ran on 1fac47bfd1a796844ef2e75fde64028443de1083 with equivalent P10 phone sources from the integration template. Preparation was also checked directly against the public P10 revision above. The standalone header test ran directly on that public revision. Timings in this archive are measured test-suite times from XML reports. They are not device or performance benchmarks.

## Contents

- notice-host11 includes the mounted opening bot and its aggregate counts.
- list11 includes the episode replay, independent oracle, ordered numeric regression baseline and checkpoint counts.
- list-shots11 includes the six viewport profiles, their verifier and numeric counts. The checker renders in memory and releases the images.
- phone11-reviewed contains only the combined proposed source and synthetic tests, laid out relative to the repository root. The integrated runner installs them only inside its temporary checkout.
- The header, read-flow, portrait and masking notes describe source scope and limits. The combined source already contains the wired version of each.
- receipts.tsv records observed test counts and elapsed times. SHA256SUMS covers every other file except itself.

The real episode walk uses the existing first-right replay policy and a defined visit dwell. The opening proof uses semantic taps with the scoped input controls. The first group did not enter through an explicit creation pill. The viewport checks exercise actual row data and synthetic palette tokens. Production styling, visual approval, production registry installation, physical device verification and the clean integration gate are separate.
