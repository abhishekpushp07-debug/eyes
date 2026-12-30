package studio.engine.files

import studio.engine.HandOverStory.Companion.ASH
import studio.engine.HandOverStory.Companion.KIT
import studio.engine.files.FileTimeline
import studio.engine.files.filesAt
import studio.engine.onTwoPhones
import studio.engine.sitting.Room
import studio.engine.sitting.at
import studio.engine.sitting.desk
import studio.engine.sitting.enter
import studio.engine.sitting.nell
import studio.engine.sitting.says
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.Device
import studio.script.model.story.PhonesTable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** The two ways to know what he can open have to agree: step by step while he plays, and from the end alone. */
internal class FilesAtEndTest {
    private val pin = PinId("P01")
    private val ops =
        listOf(
            enter(desk),
            says(nell, "I will be there.", "09:00"),
            Op.Ask(ASK),
            Op.Grant(pin),
            says(nell, "On the steps.", "10:20"),
            Op.Ask(ASK_AGAIN),
            Op.Lock("End", true),
        )
    private val question =
        InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Which?", null, listOf(OptionDef("One")))
    private val room =
        Room(
            ops,
            listOf(question, question),
            pins =
                mapOf(pin.value to "message(desk, 09:00, \"I will\")"),
        )
    private val here = room.pack.header.let { FileOrigin(it.season, it.episode) }
    private val gates =
        mapOf(
            "always" to FileVisibility.Always,
            "said" to FileVisibility.AtAnchor(here, SAID),
            "later" to FileVisibility.AtAnchor(here, LATER),
            "elsewhere" to FileVisibility.AtAnchor(here.copy(episode = here.episode.inc()), SAID),
            "granted" to FileVisibility.Granted(pin, here.season),
            "missing" to FileVisibility.Granted(PinId("P02"), here.season),
        )

    @Test
    fun theFilesOfAFinishedEpisodeAreTheOnesHeHad() {
        val directory = assertNotNull(room.title.files)
        val files = gates.map { (id, gate) -> directory.files.first().copy(id = AssetId(id), visibleFrom = gate) }
        val title = room.title.copy(files = FileDirectory(directory.folders, files))
        var step = Vm.run(room.pack, World.start(title, room.pack))
        var timeline = FileTimeline(title).record(step)
        val his = mutableListOf<List<String>>()
        for (ask in listOf(ASK, ASK_AGAIN)) {
            his.add(
                timeline
                    .at(step.world.seq)
                    .visible.files
                    .map { it.id.value },
            )
            for (revealed in ASK..step.world.seq) {
                assertEquals(
                    timeline.at(revealed).visible,
                    title.filesAt(room.frame(revealed).view),
                )
            }
            val input = Input.Choose(ask, ASK)
            room.play(input)
            step = assertNotNull(Vm.apply(room.pack, step.world, input).getOrNull())
            timeline = timeline.record(step)
        }
        for (revealed in ASK..step.world.seq) {
            assertEquals(
                timeline.at(revealed).visible,
                title.filesAt(room.frame(revealed).view),
            )
        }
        assertEquals(listOf(listOf("always", "said"), listOf("always", "said", "later", "granted")), his)
    }

    /** A paper in a folder of a phone that he never had is not among those he had. */
    @Test
    fun aFolderOfAPhoneHeNeverHeldGivesNothing() {
        val paper = assertNotNull(room.title.files).files.first().copy(visibleFrom = FileVisibility.Always)
        val folder = paper.details.folder
        val chats =
            room.title.cast.threads
                .map { it.id }
        val devices =
            listOf(
                Device(ASH, ContactId("ash"), chats),
                Device(KIT, ContactId("kit"), emptyList(), folders = listOf(folder)),
            )
        val title =
            room.title.copy(
                files = FileDirectory(listOf(FileFolder(folder, folder)), listOf(paper)),
                tables = mapOf(PhonesTable.TABLE.name to PhonesTable.TABLE.encode(PhonesTable(devices))),
            )
        for ((held, his) in listOf(false to emptyList(), true to listOf(paper))) {
            assertEquals(his, title.filesAt(room.frame(0).onTwoPhones(emptyList(), held).view)?.files)
        }
        assertEquals(listOf(paper), title.filesAt(room.frame(0).view)?.files)
    }

    private companion object {
        const val ASK = 0
        const val ASK_AGAIN = 1
        const val SAID = 1
        const val LATER = 4
    }
}
