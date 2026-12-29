#!/usr/bin/env bash
# Run at the checkout root with the D inputs and existing jars described in README.md.
set -eu
p=proposals/book2/H
peer=${D:?Set D to the pinned checkout}/proposals/book2/D
speech="$peer/P27.10/ui/phone/src/main/kotlin/studio/ui/phone/speech"
audio="$peer/P28.12/media/src/main/kotlin/studio/media/call/CallAudio.kt"
echo "66c23492e4b3e0a89f429a19d33801d64591259c223ff15f3e2680c760172349  $audio" | sha256sum -c
echo "75f801c9a9465b1602dd5796cef07f9621c4fe115779be0c3a33378226df544b  $speech/SpeechCaptions.kt" | sha256sum -c
echo "975bbb1b0c6f43613653e525b67c65d9eb275b12f531837fa53b4be0fd283ba2  $speech/LevelMeter.kt" | sha256sum -c
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
sed '/^@/d; /^import kotlinx.serialization/d; /^import studio.script.model.AssetIdSerializer/d' \
    "$p/P38.06/src/main/kotlin/studio/script/model/ir/SpokenMarks.kt" > "$work/SpokenMarks.kt"
cat > "$work/ContactId.kt" <<'KT'
package studio.kernel
@JvmInline value class ContactId(val value: String)
KT
cat > "$work/RecordingRow.kt" <<'KT'
package studio.engine.query
import studio.kernel.ContactId
class RecordingRow(val speaker: ContactId?, val text: String, val mine: Boolean, val isNotification: Boolean)
KT
lib=${LIB:-$PWD/lib}
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar:$lib/kotlinx-coroutines-core-jvm-1.11.0.jar"
java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -Werror -jvm-target 17 -no-stdlib -no-reflect -classpath "$cp" -d "$work/out" \
    "$work"/*.kt "$p/P37.02/checks/AssetId.kt" "$audio" "$speech/SpeechCaptions.kt" "$speech/LevelMeter.kt" \
    "$p/P38.13/src" "$p/P38.14/src" "$p/P38.14/checks/SubtitlePlaybackTest.kt" \
    "$p/P38.16/src" "$p/P38.22/src" "$p/P38.22/player/src" "$p/P38.22/subtitles/src"
java -cp "$work/out:$cp" org.junit.runner.JUnitCore studio.media.{SilentPlay,SpokenLinePlayer}Test \
    studio.ui.phone.{SubtitleLines,SubtitlePlayback,SpokenA11y,SpokenA11yHost,SpokenOutput,SpokenSurface}Test \
    studio.ui.phone.{PoliteReader,SpokenVoice,VoiceTransport,VoiceSink,SpokenLineOutput,SpokenSubtitles}Test
