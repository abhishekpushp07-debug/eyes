# Session replay on P09.25

Use a restored copy of 1fac47bfd1a796844ef2e75fde64028443de1083, with the three synthetic gate inputs restored as described in HANDOFF.md. Run `./run-private /absolute/path/to/copy` with the project JDK and SDK configured. The runner copies the checkout to a temporary directory and adds only private test files. The implementation and controls already belong to that revision. Set `BUILD_LOCK` to a writable common lock path when running away from this workspace.

The evidence directory contains aggregate counts and hash comparisons. Keep it private. Policy inputs, scripted focus changes and semantic controls have separate counts. This run covers the 35-input first-right route.
