# P47.19 · Battery, measured honestly

From a proposal checkout use the existing Kotlin 2.5.0 and JUnit 4.13.2 jars and JDK 17+.

```bash
sh proposals/book2/K/P47.19/tools/device/battery.sh --dry-run
bash proposals/book2/K/P47.19/run.sh lib build-battery
```

In an extracted checkpoint, replace `proposals/book2/K` with `K`. Use a fresh output directory.
The runner checks syntax with sh and Bash, saves the dry plan to plan.txt and runs four JVM
tests. Two check the exact two-mode sequence and argument refusals with external commands
unavailable. Two test synthetic charge conversion, preserved raw inputs and invalid pairs.
The Kotlin fixture assumes the collector has checked the actual mode and route, app
attribution, common build, brightness scale and statistics interval.

The script only prints a plan. It has no device, playback or statistics-reset implementation.
No numeric target was present in the available budget table. Keep the report empty until a
real run. Full project lint, BUILD and Floor DEV remain open, along with P47.13, P47.18 and
P25.19 integration. Preserve P25.25, owner GO, approved immutable P26.01, P42.25 GO, CAST-01,
LOG_ROW, level 0 and 2D. Isolated proposal only.
