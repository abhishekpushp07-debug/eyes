# P34.01 · Two records on one clock

Run `./check.sh LIB BASE` with JDK 21, Kotlin 2.5.0 compiler jars, JUnit 4.13.2 and Hamcrest 1.3.
BASE defaults to the sibling drafts, including P32.03 and P32.04.

Use one LaneAnswer for a visible question. Resolve answerOn to the zero-based source index or leave it null.
Pass the same immutable ClockModel to RangeBars. Each timed row carries its exact words, original target and
P31.12 story epoch minutes. Preserve the original row numbers even if some rows lack times. Merge untimed
rows into the host's statements list by source position only. Never fabricate an axis time for them.

Rebuild RangeBars on pan, zoom or target-size change. Pass positive pixel spacing for one touch target.
Draw glyphs at their exact horizontal coordinates. Reserve height for all tracks, scroll as needed and
translate touches into the same coordinates. Use the model's statement order in the list. Read any valid
Hit. Offer row or dot actions only where canPick or canTapDot permits them. Use first and second for
selection and never highlight a relationship. Pass the exact shown answer to submit after confirmation
and a live question check. Call clearStart on a page or generation change to drop only an unfinished
interval. Retire the old confirmation separately. Reconcile unknown writes before replacing the attempt.

JVM synthetic coordinates and actions only. Still open are P31.12 and P34.02 host binding, P26.02, P26.04,
Android drawing, input, RangeBarsShots, original checks and device performance. No adoption before
P25.25, owner GO and the approved P26.01 baseline.
