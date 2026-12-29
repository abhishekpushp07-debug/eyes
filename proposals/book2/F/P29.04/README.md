# Masked contact identity

From the checkout root use JDK 21 and run
`LIB=/absolute/path/to/jars SERIAL=/path/to/kotlinx-serialization-core-jvm-1.10.0.jar bash proposals/book2/F/P29.04/check.sh`.
LIB contains Kotlin 2.5.0 embeddable compiler and runtime, kotlin-test and kotlin-test-junit, JUnit 4.13.2 and Hamcrest Core 1.3.

The directory uses the cast ID as the common key. Call NumberDirectory.fromCast with validated cast contacts and their identity records. Use the full written mask for a private thread. Speaker lookup accepts cast names, authored aliases and full masks. A number cannot shadow a different speaker, even one without a number. A collision invalidates the whole directory. Formatting affects display only.

The isolated JVM test extracts Contact, TypingProfile and ContactKind from Cast.kt. Compiler plugin serialization, identity file loading, title phone profile and chapter evidence remain open.
