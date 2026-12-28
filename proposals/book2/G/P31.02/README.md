# Addressable document model

From this directory run `bash check.sh /path/to/compiler-libs /path/to/kotlinx-serialization-core-jvm-1.10.0.jar`.
Use JDK 21, Kotlin 2.5.0 embeddable and its runtime jars, JUnit 4.13.2 and Hamcrest Core 1.3.
The test uses JVM target 17. It checks line addresses, metadata and page validation.

Draft for script/model. The binder must supply immutable list snapshots. FileId is a local string alias until
the shared identity is settled. Field and row text uses tab separators while structured values remain available.
This run checks annotations against serialization core only. Generated serializers, the pack minor, codec
round trip, legacy byte parity and compilation against the complete module remain open.
