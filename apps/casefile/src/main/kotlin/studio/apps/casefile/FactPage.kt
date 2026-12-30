package studio.apps.casefile

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import studio.engine.query.CaseFile
import studio.ui.kit.Studio
import studio.ui.kit.components.Text
import studio.ui.phone.envelope.Spoken

/** What he was asked, what he said, and the papers it stands on, as it was in the conversation. */
@Composable
internal fun FactPage(
    file: CaseFile,
    fact: CaseFile.Fact,
    hands: LeafHands,
) {
    Page(hands.back) {
        Text(file.whence(null, fact.answer.at), style = Studio.type.bodySmall, color = Studio.colors.onSurfaceMedium)
        Spoken(fact.answer.asked, his = false)
        Spoken(fact.answer.said, his = true, Modifier.semantics { heading() })
        file.exhibits.filter { it.number in fact.exhibits }.forEach { ExhibitLine(it) { hands.turn(it.leaf) } }
    }
}
