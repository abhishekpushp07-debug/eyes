package studio.app.walk.hands

import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import studio.app.walk.Asked
import studio.app.walk.Can
import studio.app.walk.Glass
import studio.app.walk.Hand
import studio.app.walk.Lost
import studio.app.walk.Seen
import studio.app.walk.await
import studio.app.walk.find
import studio.engine.query.InteractionView.ArgumentView
import studio.engine.query.argumentView
import studio.script.model.LexKeys
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Target

/** Chooses the claim by its words, puts one thing after the other into the places, and confirms the board. */
internal object CrossHand : Hand {
    override val answers = setOf("cross")

    override fun play(
        glass: Glass,
        asked: Asked,
    ) {
        glass.openTool(asked)
        val view = asked.frame.argumentView(asked.question) ?: throw Lost("There is nothing to argue with")
        val answer = asked.targets.first()
        val things =
            if (answer is Target.Against) {
                val claim = view.words(answer.claim)
                glass.press(glass.await("the claim \"$claim\"") { shown.firstOrNull { it.numbered(claim) } })
                answer.target
            } else {
                answer
            }
        val row = (things as? Target.Sequence)?.items ?: listOf(things)
        row.forEachIndexed {
            place,
            thing,
            ->
            glass.put(asked, place, view.evidence.firstOrNull { it.first == thing }?.second)
        }
        glass.clear(asked, row.size)
        glass.confirm(asked)
    }

    /** The board still holds what was wrong the last time. Whoever touches a full place puts another thing there. */
    private fun Glass.put(
        asked: Asked,
        place: Int,
        name: String?,
    ) {
        name ?: throw Lost("The road takes something that the player has not found")
        press(await("place ${place.inc()} of the board") { places().getOrNull(place) })
        openList(asked)
        press(find("\"$name\" among the things he holds") { it.says(name) && Can.PRESS in it.can })
        await("the board again") { places().firstOrNull { it.numbered(name) } }
    }

    /** Takes away what is too much, from the end. */
    private fun Glass.clear(
        asked: Asked,
        wanted: Int,
    ) {
        val empty = asked.words.text(LexKeys.EVIDENCE_ATTACH)
        val remove = asked.words.text(LexKeys.EVIDENCE_REMOVE)
        while (true) act(places().drop(wanted).lastOrNull { !it.numbered(empty) } ?: return, remove)
    }

    /** Places are buttons with a number, claims are numbered too and one of them is chosen. */
    private fun Glass.places(): List<Seen> =
        shown.filter { it.role == BUTTON && Can.PRESS in it.can && it.words.any(NUMBERED::matches) }

    private fun Seen.numbered(text: String) = Can.PRESS in can && words.any { it.endsWith(". $text") }

    /** The board shows what stands between the marks of the place where the claim was made. */
    private fun ArgumentView.words(claim: ClaimId): String {
        val all = fields["claim"]?.jsonArray.orEmpty().map { it.jsonObject }
        val own = all.firstOrNull { it["id"]?.jsonPrimitive?.content == claim.value }
        val from = own?.get("from")?.jsonPrimitive?.content ?: throw Lost("The board has no claim ${claim.value}")
        return from.substringAfter('"').substringBeforeLast('"')
    }

    private const val BUTTON = "Button"
    private val NUMBERED = Regex("""\d+\. .+""")
}
