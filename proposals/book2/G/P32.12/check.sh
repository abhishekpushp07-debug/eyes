#!/usr/bin/env bash
set -euo pipefail
lib=$(realpath "${1:?compiler library directory}")
layout=$(realpath "${2:?existing PageLayout.kt}")
if [[ $# -gt 2 ]]; then
    base=$(realpath "${3:?technical reference root}")
    core=$(realpath "${4:?P35.10 root}")
    signed=$(realpath "${5:-$core/signed}")
fi
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
cp="$lib/kotlin-stdlib-2.5.0.jar:$lib/junit-4.13.2.jar:$lib/hamcrest-core-1.3.jar"
sources=("$layout" src)
tests=(studio.apps.ledger.LongPageTest)
if [[ $# -gt 2 ]]; then
    k="$base/kernel/src/main/kotlin/studio/kernel"
    e="$base/engine/src/main/kotlin/studio/engine"
    q="$e/query"
    l="$base/apps/ledger/src/main/kotlin/studio/apps/ledger"
    echo "ec4a5fe71e1dcebae1fac3bbcb30a4b3d577b3aad03053808f037464fb957def  $layout
dd22a3cd480cfd67589851be7ab8f936fe36e2026ef3e64d7456c386b70e3306  $core/src/main/kotlin/studio/apps/ledger/book/NotebookMemory.kt
b490e8a2b58b66e9b77c2d6ed11885b941c821d7f51a7cfae9df4c6c04c926e5  $signed/src/main/kotlin/studio/apps/ledger/book/SignedNotebook.kt
49575234daf4a4be57cc0d6740da18ea402b66ca72718d25dcc8764f1810f526  $signed/src/test/kotlin/studio/apps/ledger/SignedNotebookTest.kt" |
        sha256sum --check --quiet

    # Keep the original index, search, page and selector declarations. Isolate unrelated session dependencies.
    cat > "$out/Lists.kt" <<'KT'
package kotlinx.collections.immutable
typealias PersistentList<T> = List<T>
fun <T> Iterable<T>.toPersistentList(): List<T> = buildList { addAll(this@toPersistentList) }
KT
    {
        echo 'package studio.engine.world'
        echo 'import studio.kernel.*'
        sed -n '/^public data class EpisodeKey(/,/^)/p' "$e/world/World.kt"
    } > "$out/Key.kt"
    printf '%s\n' 'package studio.engine.session' 'class SessionState' > "$out/State.kt"
    {
        grep -E '^(package |import kotlinx.collections|import studio.engine.search)' "$q/NotebookIndex.kt"
        echo 'import studio.engine.world.EpisodeKey
import studio.kernel.StoryDate
import studio.engine.session.SessionState'
        sed -n '/^internal class PageLocation(/,/^)/p; /^public typealias Notebook/p' "$q/NotebookReader.kt"
        echo 'public class Selectors {'
        sed -n '/^    public class NotebookPage /,/^    }/p' "$q/Selectors.kt"
        echo 'public interface NotebookReader {'
        grep -A3 '^        public suspend fun search($' "$q/Selectors.kt"
        echo '} }'
        sed -n '/^internal fun NotebookPage.signedText()/,/^}/p;
            /^internal fun PersistentList<NotebookPage>.searchLines/,/^}/p; /^private const val FIRST /p' \
            "$q/NotebookIndex.kt"
    } > "$out/Reader.kt"
    sed '/^import androidx.compose.runtime.Immutable$/d; /^@Immutable$/d' "$l/book/Notebook.kt" > "$out/Notebook.kt"
    cp="$cp:$lib/kotlinx-coroutines-core-jvm-1.11.0.jar"
    sources+=("$k"/{Ids,StoryTime,Outcome,Problem,SourceRef,Fold}.kt "$out"/*.kt
        "$e"/search/{SearchIndex,Query,Rank}.kt "$core/src/main/kotlin" "$signed/src" host/src)
    tests+=(studio.apps.ledger.CommittedLongPageTest studio.apps.ledger.SignedNotebookTest)
fi
java=(java -Xmx384m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -XX:-UsePerfData
    -Djava.io.tmpdir="$out")
find "${sources[@]}" -name '*.kt' -print0 | sort -z | xargs -0 sha256sum > "$out/source.sha256"
"${java[@]}" -cp "$lib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror \
    -classpath "$cp" "${sources[@]}" -d "$out/tests.jar"
"${java[@]}" -cp "$out/tests.jar:$cp" org.junit.runner.JUnitCore "${tests[@]}"
sha256sum --check --quiet "$out/source.sha256"
