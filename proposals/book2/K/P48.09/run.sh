#!/usr/bin/env bash
set -euo pipefail
root=$(cd "$(dirname "$0")" && pwd)
lib=$(cd "${1:?Pass the Kotlin and JUnit jar directory}" && pwd)
base=$(cd "${3:?Pass the pinned Book 1 checkout root}" && pwd)
mkdir "${2:?Pass a fresh scratch directory}"
out=$(cd "$2" && pwd)
tags=$base/script/compiler/src/main/kotlin/studio/script/compiler/resolve/MediaTags.kt
body=$base/script/model/src/main/kotlin/studio/script/model/ir/Body.kt
preview=$base/engine/src/main/kotlin/studio/engine/query/MediaPreviews.kt
lexicon=$base/kernel/src/main/kotlin/studio/kernel/Lexicon.kt
sha256sum -c - <<CHECK
3d92229dceaeec41b39c2ca18996b9826e4ecf1dde0853cf56b067cedc4d5530  $tags
74109baeff974f9663a0647edad0ad091f7b026a35533ebcf90e4219e153df71  $body
1ea20e3a43ff452d8d07d680d833266b2584dc2ce21dcf2d7a505cb8b1d3d752  $preview
b3c831b44e5b082bd53116b00c84c31f631829298a758af87402a1741820ade5  $lexicon
CHECK
# Only the temporary copies dispatch the extra variants. Keep Book 1 tag and preview paths intact.
sed '/tag.startsWith("voice note, ")/i\            tag.startsWith("video, ") -> ClipTag.parse(tag)
s/scan, video loop/scan, video, video loop/' "$tags" > "$out/Tags.kt"
sed '/is PreviewMedia.Voice ->/i\            is ClipPreview -> body.phrase(words, time(body.durationMs))
s/if (caption.isNullOrBlank())/if (body is ClipPreview || caption.isNullOrBlank())/' "$preview" > "$out/Previews.kt"
sed '/@file:UseSerializers/d; /@Serializable/d; /@SerialName/d; /import kotlinx.serialization/d
/import studio.script.model.*Serializer/d' "$body" > "$out/Bodies.kt"
cat > "$out/Kernel.kt" <<'KT'
package studio.kernel
data class AssetId(val value: String)
class SourceRef
enum class Severity { WARNING }
enum class ProblemCode { SEMANTIC_MEDIA_TAG_UNKNOWN }
data class Problem(val code: ProblemCode, val severity: Severity, val message: String, val ref: SourceRef)
data class Checked<T>(val value: T, val warnings: List<Problem>)
KT
cat > "$out/Ast.kt" <<'KT'
package studio.script.compiler.ast
import studio.kernel.SourceRef
data class EpisodeAst(val items: List<Item>)
sealed interface Item {
    data class Message(val text: String, val ref: SourceRef = SourceRef()) : Item
}
KT
cat > "$out/Preview.kt" <<'KT'
package studio.engine.query
data class MediaPreview(val glyph: String, val text: String)
KT
cat > "$out/Logging.kt" <<'KT'
package studio.logging
class MissingKeyLog { fun report(key: String): Nothing = error(key) }
KT
{
    echo 'package studio.script.model'
    echo 'fun <T> Collection<T>.frozenList() = toList()'
    echo 'object LexKeys {'
    grep -oE 'LexKeys\.[A-Z_]+' "$preview" | sort -u | sed -E 's/LexKeys\.(.*)/    const val \1 = "\1"/'
    echo '}'
} > "$out/Model.kt"
jars=("$lib"/*.jar)
cp=$(IFS=:; echo "${jars[*]}")
jvm=(java -XX:-UsePerfData -Djava.io.tmpdir="$out" -XX:ActiveProcessorCount=2
    -Xmx270m -XX:+UseSerialGC -XX:TieredStopAtLevel=1)
"${jvm[@]}" -cp "$cp" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -Werror -no-stdlib -no-reflect \
    -jvm-target 17 -classpath "$cp" -d "$out/classes" "$out"/*.kt "$lexicon" \
    "$root/script/model/src/main/kotlin/studio/script/model/ir/Body.kt" \
    "$root/script/compiler/src/main/kotlin/studio/script/compiler/resolve/ClipTag.kt" \
    "$root/engine/src/main/kotlin/studio/engine/query/MediaPreviews.kt" \
    "$root/script/compiler/src/test/kotlin/studio/script/compiler/ClipTagTest.kt"
"${jvm[@]}" -cp "$out/classes:$cp" org.junit.runner.JUnitCore studio.script.compiler.ClipTagTest
