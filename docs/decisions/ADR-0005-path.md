# ADR-0005 · AndroidX Graphics Path in the release merge

Implemented on 23 December 2026. The owner approved the two ARM files on 24 December 2026 for P01.24.

## Context

The Compose BOM selects UI Graphics Android 1.13.1. Its runtime dependency
`androidx.graphics:graphics-path:1.1.0` contains a JNI path iterator for older
Android systems. Studio still supports API 26. Android Gradle Plugin 9.5.3
merges all four copies before it applies the packaging ABI filters.

## Decision

Keep the ARM copies and register the supplying coordinate in
`config/native-allow.txt`. Exclude the two emulator copies of this filename
from the release merge. The checker requires exactly one `libandroidx.graphics.path.so` for each of
`arm64-v8a` and `armeabi-v7a`. It rejects missing, duplicate or extra binaries
and scans every remaining shared object.
Debug emulator support is unchanged. The initial rejection covered both
undeclared libraries and unsupported ABIs.

## Verification and reversal

Run `./gradlew :app:dependencyInsight --configuration releaseRuntimeClasspath --dependency graphics-path`
and `./gradlew :app:checkNativeLibsRelease :build-logic:convention:test`.
Both ARM files matched the source AAR byte for byte. Each has three LOAD
segments aligned to 16,384 bytes. The arm64-v8a file measures 9,952 bytes
and the armeabi-v7a file measures 7,224 bytes.

When Compose stops supplying this JNI, remove the two packaging patterns and
the allowlist entry together with the reviewed inventory requirement. Rerun the release check and old-device drawing tests.
