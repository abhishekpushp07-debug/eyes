# P50.17 · Local feedback file handoff

Use the existing beta-only entry, one serialized form owner and a trusted private temporary directory outside sync and backup. After displaying the exact preview and receiving a separate user action, call `form.offerFeedback(shown, current, directory, choose)`. It calls the existing one-use confirmation itself. Do not confirm separately. There is no input for arbitrary text, a prebuilt payload or a file to attach.

The host must invalidate the tick on a profile, save or log change and retire a departed visit. Pass the trusted current revision for an attachment. Without a tick the preview contains only the ten responses. Do not transfer revision identity or consent on replacement. Serialize edits, preview and confirmation. Run file I/O away from the UI thread.

A stale or foreign preview returns Rejected. A valid confirmation is consumed before file creation, even if staging fails. Unavailable means no chooser call. The chooser borrows one closed UTF-8 feedback.txt in a fresh private directory. It must finish reading before returning and must leave the directory untouched. True gives Accepted and false gives Cancelled. Acceptance records only the local chooser response. Exceptions from the chooser propagate. Never auto-retry an ambiguous outcome.

Cleanup attempts to remove only the owned file and its empty staging directory. Check cleanupPending on ordinary return. After an exception, process death or cleanup failure inspect the private staging area for remnants when no reader is active. Keep its parent and ancestors trusted and stable. The synchronous fake does not model Android asynchronous file access. Actual sharing needs a reviewed read-only grant, recipient lifetime, expiry and cleanup policy before integration.

## Reproduce

From this proposal with JDK 21, set LIB to the absolute directory containing the existing Kotlin 2.5.0 compiler and runtime, JUnit 4.13.2 and Hamcrest Core 1.3 jars. Use a local filesystem supporting symbolic links.

```sh
CP="$LIB/kotlin-stdlib-2.5.0.jar:$LIB/junit-4.13.2.jar:$LIB/hamcrest-core-1.3.jar"
mkdir -p build
java -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect \
  -jvm-target 17 -Werror -classpath "$CP" src share/src -d build/feedback.jar
java -cp "build/feedback.jar:$CP" org.junit.runner.JUnitCore \
  studio.ui.hub.FeedbackHandoffTest studio.ui.hub.BetaFeedbackTest
```

## Evidence still required

Synthetic JVM only. There is no uploader here. The P44.21 Outbound.kt and CheckOutboundTask.kt contract paths were absent at b5af3568. A direct class-reference scan cannot measure sends. Run the real outbound gate with the integrated entry, attachment and chooser paths and require zero sends. Keep P50.16 and P46.02, approved wording, variant exclusion, real lifecycle, numeric provenance, owner sheet and device work open. Preserve Book 1, P26.01, chapter and owner holds, CAST-01, LOG_ROW and 2D fallback. No release or acceptance claim.
