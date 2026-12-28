# Paper reading actions

Run `bash check.sh /path/to/compiler-libs` with JDK 21, Kotlin 2.5.0 embeddable and its runtime jars,
JUnit 4.13.2 and Hamcrest Core 1.3. With P31.02 and P31.09 alongside this directory, also run
`bash bridge/check.sh /path/to/compiler-libs /path/to/kotlinx-serialization-core-jvm-1.10.0.jar`.
The bridge exercises the model and details actions together, including identical spoken rows.
The host supplies reading order and live dispatch. The synthetic tests do not cover actual content,
Android semantics, TalkBack, device navigation or human review.
