# Dates in revealed text

Run `bash check.sh LIB KERNEL INDEX SERIALIZATION` on JDK 21 with Kotlin 2.5.0 compiler jars,
JUnit 4.13.2 and Hamcrest 1.3 in LIB. Supply the kernel/src/main/kotlin/studio/kernel directory
and engine/src/main/kotlin/studio/engine/search/SearchIndex.kt from
5318a2bce38e7d2a08aaed51390d89613e977155. SERIALIZATION is the existing
kotlinx-serialization-core-jvm 1.10.0 jar. The test compiles the annotation only.

Create DateTokens once with validated month names, literal separators and day markers. Append
a field to DateIndex only when it enters the revealed projection. Rebuild from visible fields
on restore. The index keeps dates in separate postings using SearchIndex so ordinary text
cannot fabricate a date key. Input uses day first, ASCII digits and an optional four-digit year.
Query an available day and month. Explicit years precede yearless dates and then bare days.
Suppress a duplicate bare hit when its field already matched that day and month.
A bare day alone cannot enable an absent month.

The printed median covers 21 warm lookups on 5,000 synthetic entries. Original forms, generated
serializers, projection wiring, full history, memory budget and season timing remain open.

The public boundary is DateTokens.keys and DayKey. Construct DateTokens once from DateForms.
Recognize one already visible field at a time. Keep the matching location in the caller.
DateIndex and its posting types stay internal. The check also builds a separate Kotlin client
without friend access to verify that a consumer can recognize dates across the module boundary.

Compiler consumers use DateRecognizer(forms).scan on a single field from script:model.
It emits every valid occurrence in text order. DateTokens keeps the engine API and
deduplicates those occurrences within each field. Neither module needs the other's postings.
