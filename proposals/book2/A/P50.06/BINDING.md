# P50.06 · Bind the release class scan

The previous class check accepts two clean mappings for the same source class.
Keep that check. The proposed app patch also takes all class directories and JARs
from the same release variant as the existing P25.10 bundle, APK directory and map.
After releaseAudit, require its exact zero-finding record and a single APK. Compare
the external map with the unique map embedded in the bundle. Recheck the three
artifact digests and report after scanning the roots. Missing maps stop the check.

The build owns root selection. An offline caller supplying an unrelated clean set of
roots cannot prove its origin. Require the same variant callback and immutable Gradle
inputs. Treat the audit output as trusted only after its producing task succeeds.
A report alone cannot prove freshness. Keep P49.22 and all inventory checks.

## Verify in scratch

Use A at 16a60e516cd6223ebc9ddc7f1ce44e381f74a901 with these additions.
Set TECH to a scratch copy of app/build.gradle.kts in its original directory under
technical 5318a2bce38e7d2a08aaed51390d89613e977155, LIB to the installed Kotlin
2.5.0 jars and JUnit 4.13.2 with Hamcrest Core 1.3. Use Bash and JDK 21.

```bash
set -euo pipefail
P=proposals/book2/A/P50.06
patch --dry-run --fuzz=0 -p1 -d "$TECH" < "$P/app/build.gradle.kts.patch"
OUT=$(mktemp -d)
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
jvm=(java -XX:-UsePerfData -Xmx384m -XX:ActiveProcessorCount=2 -XX:+UseSerialGC
    -XX:TieredStopAtLevel=1 "-Djava.io.tmpdir=$OUT")
kc=("${jvm[@]}" -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -Werror -jvm-target 17)
"${kc[@]}" -cp "$cp" -d "$OUT/test.jar" "$P/src"
for suite in ReleaseBindingTest ReleaseInventoryTest ReleaseClassesTest; do
    "${jvm[@]}" -cp "$OUT/test.jar:$cp" org.junit.runner.JUnitCore "studio.buildcheck.$suite"
done
```

Expected counts are 4, 9 and 4. Tests compile neutral Java probes and use ZIPs to
exercise file association only. No Android payload, signing or DEX evidence.
The patch is a dry run. It assumes the proposed main Kotlin files in the convention
plugin's source set. Validate AGP resolution, the actual embedded map and upstream
root completeness in an authorized scratch build before relying on checkReleaseClasses.
The beta variant, releaseScan, complete pack inventory and measured release-contents.md
remain open with P50.01, P25.10, P49.22, BUILD, DOC and owner gates.
