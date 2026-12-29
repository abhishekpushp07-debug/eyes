# P31.15 · Document word selection

Run `bash check.sh LIB BASE CORE` from this directory with sibling drafts P26.05, P26.07 (including
host), P31.02, P31.05, P31.07 and P31.10. LIB contains Kotlin 2.5.0 compiler and runtime jars,
JUnit 4.13.2 and Hamcrest 1.3. BASE is the technical reference at
5318a2bce38e7d2a08aaed51390d89613e977155. CORE is kotlinx-serialization-core-jvm 1.10.0. Use JDK 21.

Bind one DocWords per visible page. Pass the directory AssetId separately from the transcript's
document ID. Share its ScanPage with ReaderView. Supply inclusive UTF-16 spans for every original
token in reading order. The P26.07 writer checks them against Fold. Bind the bar to picker.preview()
and pass that exact Mark to confirm or save. A copied pin or an equal selection from another edit
cannot authorize a press. Draw the normalized outline only on a decoded scan. Resolve saved pins
against the currently visible directory entry and page before reopen. Reopen only selects the line.
When reopening, measure the current transcript again, even without a question. Both endpoints
must coincide with complete measured words and every token must match the original through Fold.
Each measurement must also respect extended grapheme boundaries. Interpolate the scan outline
by grapheme count, so a combining accent never claims an extra column. The pin and answer keep
the exact original spelling and UTF-16 offsets where applicable.

Retain one WordConfirmation on the UI thread across page and host replacement. Return the same
Source from eligible and the writer's current callback only while the exact occurrence, original
line, selection and phrase permission remain live. Replace it on republication and use a new
Attempt on retry. Dismiss before changing selection, withdrawing the page or exiting, even between
callbacks. Confirmation hands the writer a typed Phrase. Hold the exact Child through terminal
and matching acknowledgement even after a dispatch failure. Never replay a press. After rejection
rebuild and select again. A commit retires the attempt.

The synthetic JVM check compiles a kernel/model subset, the phone picker and the files consumer
in three separate jars. Both Android module subsets use strict explicit API without friend access.
File tests share the files module. Android assembly, renderer, live eligibility, actor, durable
recovery, pin storage and the original judgment check remain open. Dependencies
P31.07, P31.10 and P26.07, P25.25, owner GO and approved P26.01 book2-start still gate integration.
