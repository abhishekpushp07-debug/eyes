package studio.engine

import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.json.Json
import studio.engine.director.DirectorSnapshot
import studio.engine.director.Notice
import studio.engine.director.NoticeKind
import studio.engine.save.CurrentEpisode
import studio.engine.save.SaveFile
import studio.engine.vm.Journal
import studio.engine.world.World
import studio.script.model.CanonicalJson
import studio.script.model.ir.Body
import studio.script.model.ir.Op
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class SaveFileTest {
    @Test
    fun midwayThroughMiniOnlyFactsSurviveInTheSave() {
        val file = miniSave()
        val serializer = SaveFile.serializer()
        val bytes = CanonicalJson.encode(serializer, file)
        val text = bytes.decodeToString()
        val decoded = Json.decodeFromString(serializer, text)
        assertEquals(file, decoded)
        assertContentEquals(bytes, CanonicalJson.encode(serializer, decoded))
        val current = checkNotNull(file.current)
        assertTrue(current.journal.inputs.isNotEmpty())
        assertTrue(current.opIndex in FIRST until current.totalOps)
        val messages =
            sample()
                .second.ops
                .filterIsInstance<Op.Say>()
                .mapNotNull { (it.body as? Body.Text)?.text }
        assertTrue(messages.isNotEmpty())
        for (line in messages) assertFalse(text.contains(line))
    }

    @Test
    fun aNotificationAndLockCannotEmbedStoryText() {
        val file = miniSave()
        val active = checkNotNull(file.current)
        val message =
            sample()
                .second.ops
                .filterIsInstance<Op.Say>()
                .mapNotNull { (it.body as? Body.Text)?.text }
                .first()
        val notice = Notice(studio.script.model.ir.OpContext.InScene, null, message, NoticeKind.MESSAGE)
        val screen = active.director.copy(notices = persistentListOf(notice), lockText = message)
        val saved = file.copy(current = active.copy(director = screen))
        assertFalse(CanonicalJson.encode(SaveFile.serializer(), saved).decodeToString().contains(message))
    }
}

internal fun miniSave(): SaveFile {
    val (title, pack) = sample()
    var step = CheckedVm.run(pack, World.start(title, pack))
    val steps = mutableListOf<CurrentEpisode>()
    var journal = Journal()
    while (steps.size < INPUT_LIMIT) {
        val input = firstRightInput(pack, step.block) ?: break
        val before = step.world
        step = validStep(pack, before, input)
        journal = journal.append(input, before, step)
        steps.add(
            CurrentEpisode(
                before.episode,
                pack.header.contentHash,
                pack.header.structureHash,
                journal = journal,
                director = DirectorSnapshot(revealed = step.world.seq),
                opIndex = step.world.cursor.pc,
                totalOps = pack.ops.size,
            ),
        )
    }
    return SaveFile(title.manifest.id, title.manifest.version, current = steps[steps.size / HALF])
}

private const val FIRST = 1
private const val HALF = 2
