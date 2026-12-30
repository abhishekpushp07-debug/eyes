#!/usr/bin/env bash
# Formats the changed Kotlin files of a checkout as ktlintCheck wants them, without Gradle: ktl.sh <checkout> [files...]
cd "$1" || exit 1; shift; M=~/.gradle/caches/modules-2/files-2.1
CP=$( (find $M/com.pinterest.ktlint $M/ch.qos.logback $M/org.slf4j $M/io.github.oshai $M/io.github.microutils $M/org.ec4j.core $M/com.github.ajalt* $M/io.github.detekt.sarif4k $M/dev.drewhamilton.poko $M/com.github.ajalt.mordant $M/com.github.ajalt.clikt -name '*.jar'; find $M/org.jetbrains.kotlin/kotlin-compiler-embeddable/2.2* $M/org.jetbrains.kotlin/kotlin-stdlib/2.4.21 $M/org.jetbrains.kotlin/kotlin-script-runtime $M/org.jetbrains.kotlin/kotlin-reflect $M/org.jetbrains.kotlinx -name '*.jar') 2>/dev/null | grep -v sources | paste -sd:)
[ $# -gt 0 ] || set -- $( (git diff --name-only HEAD; git ls-files -o --exclude-standard) | grep -E '\.kts?$' | sort -u)
[ $# -gt 0 ] && java -Xmx700m --add-opens java.base/java.lang=ALL-UNNAMED -cp "$CP" com.pinterest.ktlint.Main -F --log-level=error "$@"
