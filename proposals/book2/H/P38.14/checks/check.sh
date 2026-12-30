#!/usr/bin/env bash
# Run from the checkout root. Inputs are the pinned proposals and previously provisioned jars.
set -eu
p=proposals/book2/H
work=$(mktemp -d)
trap 'rm -rf -- "$work"' EXIT
: "${CALL_AUDIO:?Set CALL_AUDIO to the P28.12 source}"
speech=${SPEECH:?Set SPEECH to the P27.10 caption source}
meter=${METER:?Set METER to the P27.10 meter source}
echo "6bd5128fedc241e208e90ffb5ce48e230af0ff99d62f17d708a0fd79952d3b33  $CALL_AUDIO" | sha256sum -c
echo "75f801c9a9465b1602dd5796cef07f9621c4fe115779be0c3a33378226df544b  $speech" | sha256sum -c
echo "975bbb1b0c6f43613653e525b67c65d9eb275b12f531837fa53b4be0fd283ba2  $meter" | sha256sum -c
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
sources=("$work/SpokenMarks.kt" "$work/ContactId.kt" "$work/RecordingRow.kt" "$p/P37.02/checks/AssetId.kt"
    "$CALL_AUDIO" "$speech" "$meter" "$p/P38.13/src" "$p/P38.14/src" "$p/P38.14/checks/SubtitlePlaybackTest.kt")
lib=${LIB:-$PWD/lib}
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar:$lib/kotlinx-coroutines-core-jvm-1.11.0.jar"
java -XX:TieredStopAtLevel=1 -XX:ActiveProcessorCount=2 -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -Werror -jvm-target 17 -no-stdlib -no-reflect -classpath "$cp" -d "$work/out" "${sources[@]}"
java -cp "$work/out:$cp" org.junit.runner.JUnitCore studio.ui.phone.SubtitleLinesTest \
    studio.ui.phone.SubtitlePlaybackTest studio.media.SpokenLinePlayerTest
