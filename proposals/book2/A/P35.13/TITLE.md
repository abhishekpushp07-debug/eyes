# P35.13 · Replace a title page and its decision sheet together

Use one TitleSheets on the title writer. Call replace with a newly built P35.06 page whenever the
profile, result, revision, pack or vocabulary changes, including rollback. Pass null on departure.
Clear rendered content and accessibility nodes at each change. Render only if replace returns a
binding. Capture that binding and row together when rendering each tap target. Never resolve a
binding at click time. Reusing a page still issues a new binding, so a delayed tap cannot match.

Each tap transfers a fresh selector to open. Bind selected to the authenticated source, select to
that source's P35.11 projection with its actual finished owner, and retireSource to its retirement.
Only render non-null rows from the returned visit. An empty list is valid. Dismiss that visit with
retire. Opening a different row releases the old source immediately, even if its sheet never redraws.
A rejected tap releases its own source. A nested replacement takes precedence.

## Reproduce

From this proposal with Bash, JDK 21 and absolute BASE, LIB and RUN as in VISIT.md. Use technical
5318a2bce38e7d2a08aaed51390d89613e977155 and proposals/book2/A at 652dcd56403188e17d0e11ca3b126796e30c3fb0.
Reuse the A32 VISIT recipe through the isolated engine compilation, including its reduced fixtures.
The bridge runs against P35.11 DecisionTransition without granting hub access to engine internals.

```bash
set -euo pipefail
sha256sum TITLE.md title/src/*/kotlin/studio/ui/hub/*.kt
v="$BASE/proposals/book2/A/P35.13"
sha256sum "$v/VISIT.md"
source <(awk '/^```bash/{go=1;next} /^sha256sum VISIT/{next} /^cat > .*BridgeTest/{exit} go' "$v/VISIT.md")
cat > "$o/ReplacementTest.kt" <<'KT'
package studio.ui.hub

import org.junit.Assert.*
import org.junit.Test
import studio.engine.VisitProbe

class ReplacementTest {
    private fun page(): TitleHistory {
        val snapshot = TitleHistory.Snapshot(2, null, 4)
        return checkNotNull(TitleHistory.from(2, snapshot, { TitleHistory.Episode("e$it", null) }) {
            TitleHistory.Finished(snapshot, it, "end$it")
        })
    }

    @Test fun twoEqualPagesUseIndependentTransitionsAndWithdrawCachedAnswers() {
        val host = TitleSheets()
        fun show(page: TitleHistory, source: VisitProbe): DecisionVisit {
            val binding = checkNotNull(host.replace(page))
            val done = page.rows[1] as TitleHistory.Done
            return checkNotNull(host.open(binding, done, source::selected, {
                DecisionsSheet.Selection(done, source.select(it))
            }, source::retire))
        }
        val a = VisitProbe()
        val b = VisitProbe()
        val old = show(page(), a)
        assertEquals(listOf("a", "b"), old.rows()!!.map { it.secondaryPrompt })
        val replacement = show(page(), b)
        assertTrue(a.select(2).isEmpty())
        assertNull(old.rows())
        old.retire()
        val rows = replacement.rows()!!
        assertEquals(listOf(" a ", "τ"), rows.map { it.primaryChoice })
        rows.forEach { assertNull(it.shareSlot) }
        b.withdraw()
        assertNull(replacement.rows())
        b.restore()
        assertTrue(b.select(2).isEmpty())
        assertEquals(1, a.count())
        assertEquals(1, b.count())
    }
}
KT
hub=("$p"/P35.06/src/*/kotlin/studio/ui/hub/TitleHistory*.kt "$v"/src/*/kotlin/studio/ui/hub/DecisionsSheet*.kt
     "$v"/visit/src/*/kotlin/studio/ui/hub/DecisionVisit*.kt "$o/ReplacementTest.kt")
sha256sum "${hub[@]}"
"${compile[@]}" -classpath "$o/engine.jar:$cp" "${hub[@]}" title/src -d "$o/hub.jar"
echo hub_compile_exit=0
test=("${jvm[@]}" -cp "$o/hub.jar:$o/engine.jar:$cp" org.junit.runner.JUnitCore)
"${test[@]}" studio.ui.hub.TitleSheetsTest studio.ui.hub.ReplacementTest
echo focused_exit=0
"${test[@]}" studio.ui.hub.TitleHistoryTest studio.ui.hub.DecisionsSheetTest studio.ui.hub.DecisionVisitTest \
    studio.engine.DecisionTransitionTest
echo regression_exit=0
```

Synthetic JVM proposal only. Official route, replay authentication, P35.12 listing and parser, Android
host wiring, measurements and SHOT remain open. Retain P25.25, Book 1 GO, approved immutable P26.01,
P26.25, independent P35 and P42 reviews, P42.25 and P50 owner gates, LOG_ROW, CAST-01 and 2D fallback.
