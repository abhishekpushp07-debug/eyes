# P26.07 · Word selection state

Run `bash check.sh LIB` with JDK 21, Kotlin 2.5.0 compiler and runtime jars, JUnit 4.13.2 and Hamcrest 1.3 in LIB.

Synthetic JVM state only. Keep one token list in reading order across layout wraps. Bind pointer indices
to that layout and use the inclusive range to slice the original source for submission. selected() joins
display tokens with a single space. A new drag starts with beginDrag.

List identity is tested over 30 changes. The original zero-recomposition measurement, WordPicker UI,
shared target and attempt integration and PhoneSmall 1.3 screenshot remain open. Dependencies P26.05,
P12.16, P17.18, P21.06 and P25.25, owner GO, approved P26.01 book2-start remain required.

## Confirm a marked run

Run `bash check.sh LIB BASE CORE` here to include the optional host. BASE is the technical reference
at 5318a2bce38e7d2a08aaed51390d89613e977155 and CORE is kotlinx-serialization-core-jvm 1.10.0.
The JVM check includes the sibling P26.05 Phrase and the reference Target, LogRowTarget and Fold.
Tests compile as a separate Kotlin consumer without friend access. This checks the public
WordConfirmation API, including Selection.live() before the first edit. Only the writer
creates selections and their previews. The check compiles the model subset first, then compiles
the phone API in strict explicit mode. The P31.15 check also compiles the document consumer.

Use one WordConfirmation on the UI thread through all openings and outstanding submissions.
Create a fresh Attempt for every retry and one Source per displayed occurrence. Keep it across
redraws. The current callback must return that same instance only while its attempt, publication,
unique item, exact text, visibility and phrase permission all still hold. Return null for ambiguous
rows, pending removal or lost permission. Never supply answer keys. Call dismiss on withdrawal,
replacement or exit, even between callbacks. Drop all text, selection and layout references then.

Open with the inclusive UTF-16 word spans from the measured layout in reading order. Bind inputs
to the returned Selection.state. Bind the answer bar and its deliberate press to a single preview.
Read preview.text at delivery and hide the bar on null. Resizing or reselecting requires rebinding.
Each valid selection edit produces a fresh range even at the same offsets. Submission uses the
original slice, including internal punctuation and line breaks. A stale press does nothing.
For a page or accessibility action use `preview.press { ... }` with a pure local comparison of the
captured mount and selection to their current values. It runs after the final authority callback.
Drop withdrawn actions even when the underlying Source remains eligible.

Dispatch hands the writer a fresh Child, the captured Attempt and the typed Phrase. A successful
press reports handoff only. A callback failure leaves the child outstanding. Keep the writer
through teardown. Do not reopen, queue or replay. Record the verified child outcome with terminal,
then call acknowledge with that child and the same result. An early acknowledgement is discarded.
A committed result permanently retires that Attempt, including all its items during stale redraws.
The next accepted question or retry needs its own Attempt. After rejection a fresh opening,
selection and press are required even when the original attempt remains eligible.

Live item eligibility, the actual writer, durable recovery, gestures, rendering and device proof
remain open. These checks exercise the in-memory lifetime using synthetic inputs.
