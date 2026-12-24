# Chapter check

The planner installs `story-check.yml` as `.github/workflows/story-check.yml` on the writing branch. Set `ENGINE_REF` to the reviewed compiler commit. To test the workflow, use the isolated `storytest/practice` branch with the six practice episodes.

The job restores the CLI by exact compiler commit or builds and caches just its installation before fetching the chapters. It skips chapter folders without a script. It reads only the pushed revision. A completed check commits `chapters/MACHINE.md` if the report changed. A clean run means the check succeeded. Look at the report for any problems found. The job prints only validated counts from the checker. It publishes no artifacts. A concurrent edit makes a stale push fail safely.

To check practice files locally, run the following from the engine checkout with JDK 17. Each input has the form `e01/e01.txt`. Keep the manuscript outside this checkout.

```sh
./gradlew :script:cli:installDist
script/cli/build/install/studioc/bin/studioc story check --loose "$CHAPTERS" --report "$REPORT"
```

Only the machine may read the real chapters. Use test runs on `storytest/practice` for debugging. Never open a writer branch, its runs or its logs.
