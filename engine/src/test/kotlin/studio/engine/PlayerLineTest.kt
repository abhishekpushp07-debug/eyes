package studio.engine

import kotlinx.serialization.json.Json
import studio.engine.vm.Emit
import studio.engine.vm.Input
import studio.engine.world.Item
import studio.engine.world.World
import studio.script.model.TitleManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.Resolution
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal class PlayerLineTest {
    private val fixture = sample(referenceId)
    private val title = fixture.first

    private fun select(
        index: Int,
        visible: Boolean = true,
    ): List<Item> {
        val def = fixture.second.interactions[index]
        val ask = InteractionDef(def.present, def.tool, Resolution.COMMIT, def.prompt, def.anchor, def.options)
        val ops = listOf(Op.Ask(FIRST), Op.Lock("End", true))
        val pack = EpisodePack(fixture.second.header, ops, listOf(ask))
        val json = Json.encodeToString(TitleManifest.serializer(), title.manifest)
        val manifest =
            if (visible) {
                title.manifest
            } else {
                Json.decodeFromString<TitleManifest>(
                    json.dropLast(END) + ""","showActions":false}""",
                )
            }
        val start = World.start(title.copy(manifest = manifest), pack)
        val opened = CheckedVm.run(pack, start)
        return validStep(pack, opened.world, Input.Choose(FIRST, FIRST)).emits.filterIsInstance<Emit.ItemAdded>().map {
            it.item
        }
    }

    @Test
    fun actionAndSpokenOptionUseDifferentItems() {
        val action = select(ACTION).filterIsInstance<Item.PlayerAction>().single()
        assertEquals(
            fixture.second.interactions[ACTION]
                .options
                .first()
                .label,
            action.label,
        )
        val spoken = select(SPOKEN)
        assertTrue(spoken.none { it is Item.PlayerAction })
        val player = World.start(title, fixture.second).player
        assertEquals(END, spoken.filterIsInstance<Item.Bubble>().count { it.from == player })
        assertTrue(select(ACTION, visible = false).none { it is Item.PlayerAction })
    }

    private companion object {
        const val FIRST = 0
        const val END = 1
        const val ACTION = 6
        const val SPOKEN = 9
    }
}
