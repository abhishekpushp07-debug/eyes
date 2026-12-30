package studio.engine

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import studio.engine.director.Pace
import studio.engine.query.searchOptions
import studio.engine.session.Intent
import studio.kernel.AssetId
import studio.kernel.PinId
import studio.script.model.ir.AssetRef
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.GrantMode
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PinDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SetOf
import studio.script.model.ir.Target
import kotlin.test.Test
import kotlin.test.assertEquals

/** What he has in his hand opens the picture that came with it, and nothing beside it. */
internal class ClueInHandSearchTest : ToolOptionsRig() {
    private val later = PinId("later")

    @Test
    fun theListNamesAPlaceOnThePictureOfAClueOnlyOnceHeHasTheClue() {
        val near = option("Near", Target.Hotspot(AssetId("near"), "door"))
        val far = option("Far", Target.Hotspot(AssetId("far"), "door"))
        assertEquals(listOf("Near"), listed(near, far))
    }

    @Test
    fun twoThingsAreOnTheListOnceHeHasBoth() {
        val both = option("Both", SetOf(held.map(Target::Pin).toSet()))
        val one = option("One", SetOf(setOf(Target.Pin(ticket), Target.Pin(later))))
        assertEquals(listOf("Both"), listed(both, one))
    }

    /** The picture "near" came with the ticket he holds, "far" comes with a clue that the story gives after the question. */
    private fun listed(vararg options: OptionDef): List<String> {
        val before = listOf(Op.Enter(chat)) + held.map { Op.Grant(it, GrantMode.AUTO) }
        val ops = before + listOf(Op.Ask(FIRST), Op.Grant(later, GrantMode.AUTO), Op.Lock("End", true))
        val art =
            mapOf("near" to ticket, "far" to later).map { (name, pin) ->
                AssetRef(name, "image", placeholder = true, op = ops.indexOfFirst { (it as? Op.Grant)?.pin == pin })
            }
        val question =
            InteractionDef(Presentation.TOOL, "search", Resolution.COMMIT, "Where?", null, options.toList())
        val fields = buildJsonObject { put("missLimit", LIMIT) }
        val episode =
            EpisodePack(
                fixture.second.header.copy(assetRefs = art),
                ops,
                listOf(question),
                pins = (held + later).map { PinDef(it, it.value, "") },
                direction = papers + ("choice.${before.size}" to fields),
            )
        return (fixture.first.copy(files = files) to episode).sessionClock().use { time ->
            time.perform(Intent.SetPace(Pace.INSTANT))
            time.perform(Intent.Unlock())
            time.perform(Intent.Focus(chat))
            val session = time.director
            session.searchOptions(session.state.value, LIMIT, NO_TIME).map { it.label }
        }
    }

    private companion object {
        const val FIRST = 0
        const val LIMIT = 2
        const val NO_TIME = 0L
    }
}
