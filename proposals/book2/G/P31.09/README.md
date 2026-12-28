# File details

Keep P31.02 alongside this directory. Run `bash check.sh /path/to/compiler-libs /path/to/kotlinx-serialization-core-jvm-1.10.0.jar`
using the libraries listed in P31.02. The runner builds the model separately.

Use one DetailAttempt per question attempt across panels on the UI thread. Resolve the exact eligible target
on the current open panel without side effects. Return false from submission only for a definitive refusal.
An exception closes this attempt until the host reconciles the outcome. The viewer, engine mapping,
content-specific checks and screenshots remain open.
