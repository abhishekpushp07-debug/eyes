# P34.04 · Voice transcript sentences

Run `bash check.sh LIB BASE COMPARE` with the Kotlin 2.5.0 compiler jars, JUnit 4.13.2 and Hamcrest
1.3 on JDK 21. BASE contains P26.07. COMPARE is the P34.03 draft directory. The runner compiles
all four source sets together for internal test access. Only the tests connect compiler and compare
to chat. The chat implementation uses the P26.07 WordPickerState.

At compile time, supply the title rule that proposes sentence ends as exclusive UTF-16 indices before
whitespace. Let the rule handle abbreviations and punctuation clusters. Quoted text, internal
apostrophes, contiguous dots and the ellipsis character are protected. Unclosed quotations keep the
remainder together. Inter-sentence whitespace stays with the preceding sentence. A missing start list
means untimed playback. Supplied milliseconds must start at zero or later and strictly increase.

Pass the bound strings and optional times unchanged to both chat and HeardAgainstRead. Use one
stable revealed message key per transcript revision. Save the message key and sentence index as a
player pin. Reopen only against the current visible note, scroll to the returned sentence and use
its optional start time for seeking. Supply complete, ordered, measured word ranges per sentence.
Map a confirmed selection to the original message and exact phrase text at the live attempt.

Synthetic tests exercise P26.07 selection and P34.03 playback samples. Actual P19.11 media,
title rules and transcript, lowering and pack handoff, persistent pin storage, layout, audio and
submission wiring remain open. Keep all three dependencies and P25.25, owner GO and approved P26.01
book2-start holds.
