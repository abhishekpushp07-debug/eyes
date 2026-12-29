# P35.14 · Bind the route scan to one release inventory

Keep the route report and its audit on a developer machine. The original two-argument
`auditRouteClasses` remains a diagnostic scan. It now rejects repeated physical archives.
Its CLI alone cannot establish release coverage. The release entry is `auditReleaseRoutes`
in `inventory/src`. Keep the app's existing `releaseAudit` checks in place.

Have a trusted producer pin the build ID, exact `release` variant and R8 invocation independently
of the files being inspected. Supply one `RouteInput` per program root with a unique relative
origin, its snapshot JAR path, that identity and a lowercase SHA-256 recorded at production.
Include class directories and expanded nested archives as separate flat JARs. For example,
`app/classes` and `library.aar!/classes.jar` are two roots. Capture the paths observed at R8
separately under the same snapshot convention. Supply distinct mapping, APK and AAB receipts
from that invocation. Do not derive receipts from the consumer's file list.

The two JAR lists must agree exactly once per path, in any order. All files must match their
producer hashes before and after inspection. Each mapped class origin must be present in the
program inputs. Each packaged definition must have a mapping target. Unmapped generated classes,
unsupported nested archives and duplicate content stop the check pending investigation.
These checks cannot authenticate the producer, detect a jointly omitted root with no remaining
trace or prevent concurrent replacement followed by restoration. Use immutable inputs.
No Gradle producer, real R8 invocation, Android artifact or release acceptance is established here.

## Synthetic JVM reproduction

From `proposals/book2/A/P35.14` with JDK 21, retain the original `src` and `audit/src/test`
at `da5e836a6de4a1f942a1a4a6bec6941dd3f1afd7` and use the updated `audit/src/main`.
Set `LIB` to the existing absolute Kotlin 2.5.0 compiler and runtime, JUnit and Hamcrest directory.

```bash
set -euo pipefail
mkdir -p build
out="$(mktemp -d "$PWD/build/inventory.XXXXXXXX")"
cp="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 17 -Werror -classpath "$cp" src audit/src inventory/src -d "$out/test.jar"
for suite in studio.buildcheck.RouteInventoryTest studio.buildcheck.RouteClassAuditTest studio.engine.query.RouteReportTest
do
  java -Djava.io.tmpdir="$out" -cp "$out/test.jar:$cp" org.junit.runner.JUnitCore "$suite"
done
```

Tests use synthetic declaration indexes and manifests, temporary JARs and one hard link.
P35.02, P35.11, P10.17, trusted replay and export, CLI integration, release inspection,
chapter reviews and owner approvals remain open. Keep P25.25, Book 1 GO, approved immutable
P26.01, CAST-01, LOG_ROW and the 2D fallback.
