# P35.13 · Retire the decision sheet with its source

Create a DecisionVisit per tap, on the title writer. Return that exact visit from current only while
the page, finished result, checkpoint, pack, vocabulary and player are still selected. Resolve the
owner from the authenticated result on that page. Bind select to its P35.11 decisions and retireSource
to the same transition's retire. Keep engine internals behind those calls.

Render only the latest rows() result. Empty is a valid finished projection. Null removes the sheet.
Do not retain a prior frame or accessibility nodes. Nested reads get null without cancelling the outer read.
Call retire() and clear the host frame before dismissal or any replacement, including rollback. A lost
identity or failed read permanently clears the cache and releases the source once.

## Reproduce

Use Bash from this P35.13 proposal with JDK 21. BASE is the absolute technical tree at
5318a2bce38e7d2a08aaed51390d89613e977155 with A proposals from b24252d9a90a93f8392a4b1e59ec37f0d2cc04ed.
Point LIB at existing Kotlin 2.5.0 compiler and runtime jars, JUnit 4.13.2 and Hamcrest Core 1.3.
Set RUN to an absolute scratch directory. The pinned P35.11 recipe supplies the same isolated collection
aliases, reduced world, IR and journal. The bridge test reuses its synthetic finish and replay setup up to
the first test. Hub sources compile separately without friend access or private engine types.

```bash
set -euo pipefail
mkdir -p "$RUN"
o=$(mktemp -d "$RUN/visit.XXXXXXXX")
t="$BASE/proposals/book2/A/P35.11"
s="$PWD"
sha256sum VISIT.md visit/src/*/kotlin/studio/ui/hub/*.kt
cd "$t"
source <(awk '/^k="\$BASE/{copy=1} /^sha256sum/{exit} copy' TRANSITION.md)
jvm+=("-Djava.io.tmpdir=$o")
compile=("${jvm[@]}" -cp "$LIB/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -jvm-target 17 -Werror)
awk '/^    @Test/{exit} {sub(/internal class DecisionTransitionTest/, "class VisitProbe"); print}' \
    transition/src/test/kotlin/studio/engine/DecisionTransitionTest.kt > "$o/Probe.kt"
cat >> "$o/Probe.kt" <<'KT'
    private val source = view()
    fun select(number: Int) = source.decisions(key.copy(episode = number))
    fun retire() = source.retire()
    fun selected() = selected === done
    fun withdraw() { selected = null }
    fun restore() { selected = done }
    fun count() = reads
}
KT
sha256sum TRANSITION.md "${sources[@]}" "$o/Probe.kt"
"${compile[@]}" -classpath "$cp" "${sources[@]}" "$o/Probe.kt" -d "$o/engine.jar"
echo engine_compile_exit=0
cd "$s"
cat > "$o/BridgeTest.kt" <<'KT'
package studio.ui.hub

import org.junit.Assert.*
import org.junit.Test
import studio.engine.VisitProbe

class BridgeTest {
    @Test fun realTransitionRowsWithdrawWithTheirCheckpoint() {
        val source = VisitProbe()
        val snapshot = TitleHistory.Snapshot(2, null, 4)
        val page = checkNotNull(TitleHistory.from(2, snapshot, { TitleHistory.Episode("e$it", null) }) {
            TitleHistory.Finished(snapshot, it, null)
        })
        val owner = page.rows[1] as TitleHistory.Done
        lateinit var visit: DecisionVisit
        visit = DecisionVisit(page, owner, { if (source.selected()) visit else null }, {
            DecisionsSheet.Selection(owner, source.select(it))
        }, source::retire)
        val rows = checkNotNull(visit.rows())
        assertEquals(listOf("a", "b"), rows.map { it.secondaryPrompt })
        assertEquals(listOf(" a ", "τ"), rows.map { it.primaryChoice })
        rows.forEach { assertNull(it.shareSlot) }
        assertSame(rows, visit.rows())
        source.withdraw()
        assertNull(visit.rows())
        source.restore()
        assertNull(visit.rows())
        assertTrue(source.select(2).isEmpty())
        assertEquals(1, source.count())
    }
}
KT
hub=("$p"/P35.06/src/*/kotlin/studio/ui/hub/TitleHistory*.kt
     "$p"/P35.13/src/*/kotlin/studio/ui/hub/DecisionsSheet*.kt "$o/BridgeTest.kt")
sha256sum "${hub[@]}"
"${compile[@]}" -classpath "$o/engine.jar:$cp" "${hub[@]}" visit/src -d "$o/hub.jar"
echo hub_compile_exit=0
test=("${jvm[@]}" -cp "$o/hub.jar:$o/engine.jar:$cp" org.junit.runner.JUnitCore)
"${test[@]}" studio.ui.hub.DecisionVisitTest studio.ui.hub.BridgeTest
echo focused_exit=0
"${test[@]}" studio.ui.hub.TitleHistoryTest studio.ui.hub.DecisionsSheetTest studio.engine.DecisionTransitionTest
echo regression_exit=0
```

Synthetic JVM only. P35.12 remains blocked because pinned BindingFile.keys excludes choice.record and
validValue lacks its boolean rule. Trusted replay, host identity and dismissal wiring, Android rendering,
measurement, official JVM and six-row timeout SHOT remain open. Preserve P25.25, Book 1 GO, approved
immutable P26.01, P26.25, independent P35 and P42 reviews, chapter and owner gates, LOG_ROW, CAST-01
and the 2D fallback. No ledger or integration.
