# Generated pack layout · isolated Kotlin proposal

Use JDK 21 and existing Kotlin 2.5.0, coroutines 1.11.0, JUnit 4.13.2 and Hamcrest 1.3 jars. Keep sibling P43.03 and P43.21. Use the H P36.16 source pinned in P43.03. Run here.

```bash
export MEDIA_BUDGET=/absolute/path/to/proposals/book2/H/P36.16/src/main/kotlin/studio/script/compiler/report/MediaBudget.kt
JARS=/absolute/path/to/jars bash check.sh
```

Before compilation, supply prepareDeliveryPacks with the complete parsed unit plan, an existing writable build directory and all occupied Gradle project paths. Project generation rejects direct collisions and occupied parents implied by a child project. Debug defaults to base assets only. The explicit realDebugPacks input exercises the release layout. Register only the returned projects and supply those keys to the app. Never discover projects by scanning old build folders.

After compilation, call populate once with the stable, complete output directory outside the generated subtree and the actual cuts. It checks unit names, install mode and ordered episode membership against the plan before copying assets. Package only after successful completion. Each invocation owns fresh output. Leave failed scratch trees to build cleanup.

The JVM tests join P43.03 declarations to actual P43.03 disk output using synthetic inputs. Only tests import compiler code. The separate P43.21 ZIP projection uses synthetic module manifests. Keep P43.03, P06.19 and P13.20 open. Actual settings parsing and graph inspection, deferred task wiring, property and variant selection, plugin resolution, app registration, mini and third-unit builds and support documentation are pending. No Android bundle or generated script ran.
