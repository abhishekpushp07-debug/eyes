# Generated pack layout · isolated Kotlin proposal

Use JDK 21 and existing Kotlin 2.5.0, coroutines 1.11.0, JUnit 4.13.2 and Hamcrest 1.3 jars. Keep the sibling P43.21 projection source and run `JARS=/absolute/jars bash check.sh` here.

Pass one complete, stable compiler output directory with one child per P43.03 unit and its trusted cut. Supply an existing writable build directory outside that tree. The generator returns the base assets directory and a sorted map from proposed Gradle project paths to asset pack project directories. Include only the returned projects and supply those keys to the app. Debug defaults to base assets only. The explicit realDebugPacks input exercises the release layout. Each run owns a fresh subtree. Never discover projects by scanning old build folders. Failed roots are unreferenced build scratch.

Tests use synthetic compiler-shaped directories and the P43.21 ZIP projection with synthetic module manifests. This does not validate an Android bundle or execute the generated scripts. Keep P43.03, P06.19 and P13.20 open. Actual settings-time cut discovery, project path collision checks against the real graph, deferred compiler task wiring, debug property and variant selection, plugin resolution, app registration, mini and third-unit builds and support documentation are pending. No external dependency was installed.
