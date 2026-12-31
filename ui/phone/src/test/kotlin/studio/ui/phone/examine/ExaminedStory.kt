package studio.ui.phone.examine

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.kernel.AssetId
import studio.kernel.PhoneId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.Op
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.story.Device
import studio.script.model.story.Exam
import studio.script.model.story.ExamTable
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.script.model.story.StoryEvents
import studio.ui.phone.NoticePlayback.Companion.chat
import studio.ui.phone.NoticePlayback.Companion.group
import studio.ui.phone.NoticePlayback.Companion.player
import studio.ui.phone.NoticePlayback.Companion.sender
import studio.ui.phone.NoticeProgram

/** The invented evening of [ExaminedHostTest]: a phone with a conversation and three pictures, handed over for five minutes. */
@Suppress("MagicNumber") // Story minutes are written where they are read.
internal class ExaminedStory {
    val spare = PhoneId("spare")
    val pictures = listOf("one", "two", "three").map { Target.File(AssetId(it)) }
    private val day = StoryDate(2024, 2, 10)

    val program =
        NoticeProgram(
            listOf(
                Op.Enter(group),
                Op.Say(sender, Body.Text("Yours for an hour"), at(530)),
                Op.Sys(SysEvent(StoryEvents.HANDOVER, mapOf("phone" to "spare", "holder" to player.value)), at(540)),
                Op.Enter(chat),
                Op.Say(sender, Body.Text("The shelf is empty"), at(541)),
                Op.Ask(0),
            ),
            follow = false,
        )
    val title =
        program.title.copy(
            files =
                FileDirectory(
                    listOf(FileFolder("papers", "Papers")),
                    pictures.map { file ->
                        val details = FileDetails("papers", "Page ${file.id.value}", day)
                        FileDef(file.id, details, FileContent.Image(file.id), FileVisibility.Always)
                    },
                ),
            tables =
                PhonesTable(
                    listOf(
                        Device(PhoneId("own"), player, listOf(group.id)),
                        Device(spare, sender, listOf(chat.id), names = mapOf(sender to "Me")),
                    ),
                ).let { mapOf(PhonesTable.TABLE.name to PhonesTable.TABLE.encode(it)) },
        )
    private val exam = Exam(spare, 5, note = "Item 4", custodian = sender)
    val episode =
        program.episode
            .run {
                val end = mapOf("choice.5" to JsonObject(mapOf("onTimeout" to JsonPrimitive(0))))
                EpisodePack(header, ops, interactions, direction = end)
            }.withTables(
                mapOf(PhoneTurns.TABLE.name to PhoneTurns.TABLE.encode(PhoneTurns(PhoneId("own"), player))),
                mapOf(ExamTable.TABLE.name to ExamTable.TABLE.encode(ExamTable(listOf(exam)))),
            )

    private fun at(minute: Int) = StoryInstant(day, StoryClock(minute))
}
