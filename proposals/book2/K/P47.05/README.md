# P47.05 · Memory with a ceiling

Isolated Kotlin/JVM draft for `:platform`. The public `Pool`, `MemoryBudget` and `BudgetAction`
contracts and eight earlier tests are retained. Six more tests exercise growth and peak accounting.

| Tier | Soft MiB | Hard MiB |
| --- | ---: | ---: |
| Lite | 48 | 60 |
| Floor | 96 | 120 |
| Mid | 192 | 240 |
| Reference | 320 | 400 |

These provisional limits cover registered pools only. Shares in eviction order are search index
1/32, loaded cues 2/32, measured text 4/32, decoded packs 5/32, drawn pages 6/32, engine resources
6/32 and decoded pictures 8/32 of soft. Moderate pressure retains 75% of each share, low 50% and
critical 0%, subject to pins. Each owner aggregates caches of one kind and protects visible items.

Use one serialized owner. Call `tryGrow` before allocation and charge the actual bytes or a pinned
reservation inside its callback. Replace that reservation with usage on completion or release it
on cancellation. Each increase needs fresh admission. A refusal can still evict offscreen items.
Run `check()` after a change or pressure event. Over soft, trim shares and reclaim spare bytes in
the same order. A sampled hard crossing requests backdrop removal and stills at the next safe
point, even if pressure already trimmed the caches. Keep `peakBytes` for the crash recorder.

Existing pins above hard cannot be evicted safely. `overHardByBytes` exposes the shortfall until
release. This assumes accurate synchronous pool accounting. Totals saturate at `Long.MAX_VALUE`.
Real cache registration, safe-point actions, crash recording and device measurements remain open.

## Reproduce

Run from a checkout with `proposals/book2/K/` or a staging directory with `K/`. Use Bash, JDK 17
or newer, and existing Kotlin 2.5.0 compiler, stdlib, JUnit 4.13.2 and supporting jars under
`lib/`. The temporary enum models the four P47.02 entries. The module uses its actual device type.

```bash
set -eu
src=proposals/book2/K/P47.05/platform/src
if [[ ! -d "$src" ]]; then
  src=K/P47.05/platform/src
fi
mkdir -p build/k1
tmp=$(mktemp -d "$PWD/build/k1/memory.XXXXXXXX")
libs=$(printf '%s:' "$PWD"/lib/*.jar)
libs=${libs%:}
printf '%s\n' 'package studio.platform.device' \
  'public enum class DeviceTier { Lite, Floor, Mid, Reference }' > "$tmp/DeviceTier.kt"
java -Xmx256m -cp "$libs" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
  -jvm-target 17 -classpath "$libs" -d "$tmp/classes" "$tmp/DeviceTier.kt" \
  "$src"/main/kotlin/studio/platform/memory/*.kt "$src/test/kotlin/studio/platform/MemoryBudgetTest.kt"
java -Xmx96m -cp "$tmp/classes:$libs" org.junit.runner.JUnitCore studio.platform.MemoryBudgetTest
```

P47.02, P24.19 and P10.22 remain dependencies. P25.25, Book 1 GO, approved immutable P26.01
and P42.25 GO remain on hold. No integration or acceptance claim.
