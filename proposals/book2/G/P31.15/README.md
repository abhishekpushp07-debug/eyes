# P31.15 · Document word selection

Keep P26.07, P31.02, P31.05, P31.07 and P31.10 beside this directory. Run `bash check.sh LIB CORE`
with JDK 21, Kotlin 2.5.0 compiler and runtime jars, JUnit 4.13.2 and Hamcrest 1.3 in LIB and the
kotlinx-serialization-core-jvm 1.10.0 jar as CORE.

Bind one DocWords per visible page. Share its page with ReaderView. The host returns an Attempt only for
a visible, eligible line of a live question. Retire pickers before changing selection, navigating, replacing or closing. The
P26.07 layout supplies all original token spans in logical order as inclusive UTF-16 offsets, validated
against the shared tokenizer. Read the answer bar from preview, including original separators. Draw the
normalized horizontal outline only over a decoded picture. Keep pin offsets to distinguish repetitions.
Resolve a pin to a currently visible page before reopen.

The submit callback receives the captured attempt, exact LineTarget and selected text for the shared
Phrase(Line(file, n), words) adapter. Actual picker layout, tokenizer, model folding, dispatch, pin
persistence and host rendering remain open. Synthetic two-token fixture only. The original judgment JVM
check and dependencies P31.07, P31.10, P26.07 remain required. P25.25, owner GO and approved P26.01
book2-start still gate integration.
