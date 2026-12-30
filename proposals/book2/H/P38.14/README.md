# P38.14 · Subtitle lines

Use in `:ui:phone` with the P27.10 caption layout. Declare one canonical spoken
language tag per voiced asset. Bind only the authorized speaking row, its stable
text key, the resolved P38.06 branch and index passed to P38.13, and the measured
file length in milliseconds. The row supplies the exact spoken text. Look up the
player's table by tag and key. Missing or blank translations retain the spoken
caption. If binding fails, keep the existing caption and flag the asset declaration
or span for review.

On the player thread, return `player.fraction` from `playing` only while that
occurrence owns playback. Return null when shown without sound, cut or completed.
Pass `line.display(pressed)` to CaptionLayout. Offer the localized Original control
only when `line.hasOriginal`. A press displays the full source line. Releasing
returns to the current fraction without another play request. Keep the translated
caption for the existing reader and avoid announcing draw updates. Rebind when the
selected language or speaking row changes.

## Reproduce the isolated JVM checks

Run at the repository root with P37.02, P38.06 and P38.13 present. Set LIB to
existing Kotlin 2.5.0 compiler and runtime jars with coroutines 1.11.0, JUnit 4.13.2
and Hamcrest 1.3. Use JDK 21. Set D to the checkout of `book2/work-d` at
`a87311c9ef0dab0df08d1f7e934dbd40b3b19101` (D47). The P38.13 playback tests
use D47's `listenSelected` after a performed answer. The script verifies SHA-256
for CallAudio and both unchanged P27.10 sources before compiling.

```bash
peer="$D/proposals/book2/D"
speech="$peer/P27.10/ui/phone/src/main/kotlin/studio/ui/phone/speech"
export SPEECH="$speech/SpeechCaptions.kt" METER="$speech/LevelMeter.kt"
export CALL_AUDIO="$peer/P28.12/media/src/main/kotlin/studio/media/call/CallAudio.kt"
bash proposals/book2/H/P38.14/checks/check.sh
```

The test compares P27.10 body ends and meter heights at 403 elapsed samples in
each motion mode. A second table uses synthetic tokens. The joint test under
`checks` needs P38.13's internal player constructor and fake clip bus. This
isolated compilation uses fixture IDs, a minimal RecordingRow and a temporary
copy of SpokenMarks without serialization annotations. Real pack declarations,
table loading, Android controls, reader wiring and device output remain open.
