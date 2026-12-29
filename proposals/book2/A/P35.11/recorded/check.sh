#!/usr/bin/env bash
# BASE is 5318a2bce38e7d2a08aaed51390d89613e977155 plus A 5886de4d48c71a9c85e97d02e3d1a1e9ab6533b0.
# Use JDK 21 and LIB with Kotlin 2.5.0 embeddable, JUnit 4.13.2 and Hamcrest 1.3. RUN is empty scratch.
# Run bash check.sh base then bash check.sh. Rebuild base whenever the inputs change.
# TRANSITION.md reduces world, interaction and journal declarations and aliases persistent collections.
# This host adds pack and non-choice input stand-ins and omits the writer. The journal reader is unchanged.
# Call row.recordedEvidence(title, pack) inside the DecisionTransition callback on the session writer.
# Replay the decoded journal with the original seed and opening before returning director evidence.
# Edition authority, actual VM, F timer, P35.12 listing and Episode 4 acceptance remain open.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
BASE=$(realpath "${BASE:?Technical tree with A proposals}")
LIB=$(realpath "${LIB:?Cached compiler, stdlib, JUnit and Hamcrest}")
RUN=$(realpath "${RUN:?Separate writable scratch directory}")
date -u +start=%FT%TZ
trap 'rc=$?; echo exit=$rc; date -u +end=%FT%TZ' EXIT
cd "$RUN"
q="$BASE/proposals/book2/A/P35.11"
# Use the existing P35.11 reduced declarations and compile only the reader side of ReplayCodes.
source <(awk '/^```bash$/{on=1;next} /^sources=/{exit} on' "$q/TRANSITION.md")
cat >> "$o/IR.kt" <<'KT'
data class PackHeader(val title: studio.kernel.TitleId, val season: studio.kernel.SeasonId, val episode: Int)
class EpisodePack(val header: PackHeader, val interactions: List<InteractionDef>)
sealed interface Target { data class Message(val thread: studio.kernel.ThreadId, val fragment: String) : Target }
KT
cat > "$o/Title.kt" <<'KT'
package studio.script.model.pack
import studio.kernel.*
data class Manifest(val id: TitleId)
data class ThreadDef(val id: ThreadId)
data class Cast(val threads: List<ThreadDef> = emptyList())
class TitlePack(val manifest: Manifest, val cast: Cast = Cast())
KT
sed -i '/^sealed interface Input {/a\
    data class Present(val interaction: Int, val pin: Any) : Input\
    data class Submit(val interaction: Int, val target: studio.script.model.ir.Target) : Input\
    data class Fill(val page: Int, val values: List<Int>) : Input\
    data class SavePin(val thread: studio.kernel.ThreadId, val seq: Int) : Input\
    data class DropPin(val thread: studio.kernel.ThreadId, val seq: Int) : Input\
    data class Hint(val interaction: Int) : Input\
    data class Dismiss(val interaction: Int) : Input' "$o/VM.kt"
awk '/^import / && /(CurrentEpisode|Emit|\.Step|\.Vm|playerEvidence|\.Replay$|\.World$)/{next}
     /^    fun record\(/{skip=1} /^    fun journal\(/{skip=0} !skip' "$e/session/ReplayCodes.kt" > "$o/ReplayCodes.kt"
compiler=("${jvm[@]}" -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror)
if [ "${1:-}" = base ]; then
    sources=("$k"/kernel/{Ids,Outcome,Problem,SourceRef,StoryTime,Lexicon,Log}.kt "$k"/logging/{MissingKeyLog,Log}.kt
        "$BASE"/proposals/book2/A/P35.03/src/main "$f/src/main" "$f/handover/src/main" "$f/boundary/src/main"
        "$q/src" "$q/transition/src" "$o"/*.kt)
    sha256sum "$q/TRANSITION.md" "$e/session/ReplayCodes.kt" "$o"/*.kt
    "${compiler[@]}" -classpath "$cp" "${sources[@]}" -d "$RUN/base.jar"
    exit 0
fi
sha256sum "$here/check.sh" "$here/check/"*.kt "$here/src/main/kotlin/studio/engine/query/"*.kt
"${compiler[@]}" -classpath "$RUN/base.jar:$cp" -Xfriend-paths="$RUN/base.jar" \
    "$here/src" "$here/check" -d "$o/check.jar"
runner=("${jvm[@]}" -cp "$o/check.jar:$RUN/base.jar:$cp" org.junit.runner.JUnitCore)
"${runner[@]}" studio.engine.RecordedDecisionTest
"${runner[@]}" studio.engine.DecisionsTest studio.engine.DecisionTransitionTest
