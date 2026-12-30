package studio.engine.phone

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.engine.SaveRig
import studio.engine.SessionClock
import studio.engine.director.DirectorMode
import studio.engine.director.Pace
import studio.engine.followNotices
import studio.engine.perform
import studio.engine.sample
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.sessionClock
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PhoneId
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.script.model.story.Device
import studio.script.model.story.Exam
import studio.script.model.story.ExamTable
import studio.script.model.story.LockDef
import studio.script.model.story.LockPad
import studio.script.model.story.LockTable
import studio.script.model.story.PhoneTurns
import studio.script.model.story.PhonesTable
import studio.script.model.story.PhotoTable
import studio.script.model.story.StoryEvents
import studio.script.model.story.StoryLine

/** Two phones. The spare one lies on the table from nine until it is asked for again, and a lock may stand before it. */
@Suppress("MagicNumber") // Minutes and codes are written where the story of the sample is told.
internal object ExamSample {
    val own = PhoneId("own")
    val spare = PhoneId("spare")
    val paper = Target.File(AssetId("list"))
    val hidden = Target.File(AssetId("hidden"))
    val sheet = Target.File(AssetId("sheet"))
    val picture = Target.File(AssetId("photo-one"))
    val chat = Target.Thread(ThreadId("nell"))
    val group = Target.Thread(ThreadId("desk"))
    val foreign = Target.Thread(ThreadId("unknown"))
    const val RIGHT = "2580"
    const val GUESS = "1111"
    const val OTHER_GUESS = "3333"
    private val base = sample()
    private val ash = ContactId("ash")
    private val nell = ContactId("nell")
    private val kit = ContactId("kit")

    fun at(minute: Int): StoryInstant = StoryInstant(base.second.header.date, StoryClock(minute))

    val title: TitlePack =
        base.first.copy(
            files = files(),
            tables =
                mapOf(
                    PhonesTable.TABLE.name to
                        PhonesTable.TABLE.encode(
                            PhonesTable(
                                listOf(
                                    Device(own, ash, listOf(foreign.id)),
                                    Device(spare, nell, listOf(chat.id, group.id), folders = listOf("papers", "zip")),
                                ),
                            ),
                        ),
                ),
        )

    private fun files(): FileDirectory {
        val folders = listOf(FileFolder("papers", "Papers"), FileFolder("zip", "Zip"))
        val origin = FileOrigin(base.second.header.season, 1)

        fun file(
            id: Target.File,
            folder: String,
            source: FileContent,
        ) = FileDef(id.id, FileDetails(folder, id.id.value, base.second.header.date), source, FileVisibility.Always)
        return FileDirectory(
            folders,
            listOf(
                file(paper, "papers", FileContent.Document("list", origin, 3)),
                file(sheet, "papers", FileContent.Image(sheet.id)),
                file(hidden, "zip", FileContent.Document("hidden", origin, 3)),
            ),
        )
    }

    /** The question at operation [ASK] waits in front of the lock when there is one. */
    @Suppress("LongParameterList") // Each test names the one thing that is different in its story.
    fun episode(
        exam: Exam = Exam(spare, minutes = 40),
        lock: LockDef? = null,
        photos: PhotoTable? = null,
        fields: Map<String, Int> = mapOf("onTimeout" to 2),
        art: List<AssetRef> = listOf(AssetRef(picture.id.value, "image", placeholder = true, op = 5)),
        again: Boolean = false,
        number: Int = 1,
        front: Int = 0,
        /** Whether he gives the phone back when the first question is answered. */
        back: Boolean = true,
    ): EpisodePack {
        val own = Op.Sys(SysEvent(StoryEvents.HANDOVER, mapOf("phone" to "own", "holder" to "ash")), at(600))
        val copy =
            if (again) {
                listOf(
                    Op.Enter(OpContext.InThread(group.id)),
                    Op.Say(kit, Body.Media("photo", caption = "Once more"), at(543)),
                )
            } else {
                emptyList()
            }
        val ops =
            listOf(
                Op.Enter(OpContext.InThread(foreign.id)),
                Op.Say(kit, Body.Text("Yours for an hour"), at(530)),
            ) + List(front) { Op.Say(kit, Body.Text("And one thing more"), at(531)) } +
                listOf(
                    Op.Sys(SysEvent(StoryEvents.HANDOVER, mapOf("phone" to "spare", "holder" to "ash")), at(540)),
                    Op.Enter(OpContext.InThread(chat.id)),
                    Op.Say(nell, Body.Text("The shelf is empty"), at(541)),
                    Op.Say(nell, Body.Media("photo"), at(542)),
                ) + copy +
                listOfNotNull(
                    Op.Ask(0),
                    own.takeIf { back },
                    Op.Enter(OpContext.InThread(foreign.id)),
                    Op.Say(kit, Body.Text("Thank you"), at(601)),
                    Op.Ask(1),
                    Op.Lock("End", true),
                )
        val tables = mapOf(PhoneTurns.TABLE.name to PhoneTurns.TABLE.encode(PhoneTurns(this.own, ash)))
        val shown =
            mapOf(
                ExamTable.TABLE.name to ExamTable.TABLE.encode(ExamTable(listOf(exam))),
                LockTable.TABLE.name to LockTable.TABLE.encode(LockTable(listOfNotNull(lock))),
            ) + listOfNotNull(photos).associate { PhotoTable.TABLE.name to PhotoTable.TABLE.encode(it) }
        val header =
            base.second.header.copy(assetRefs = art, episode = number)
        val direction = mapOf("choice.${ASK + front}" to JsonObject(fields.mapValues { JsonPrimitive(it.value) }))
        return EpisodePack(header, ops, questions(), direction = direction).withTables(tables, shown)
    }

    private fun questions(): List<InteractionDef> {
        val reasons =
            listOf(
                OptionDef("Down the middle", targets = listOf(Target.Text(RIGHT))),
                OptionDef(
                    "Four times one",
                    result = ChoiceResult.WRONG,
                    targets = listOf(GUESS, OTHER_GUESS).map(Target::Text),
                ),
                OptionDef("Give it back", result = ChoiceResult.WRONG),
            )
        val last = listOf(OptionDef("Yes"), OptionDef("No"))
        return listOf(
            InteractionDef(Presentation.TOOL, "unlock", Resolution.COMMIT, "What opens it?", null, reasons),
            InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "Done?", null, last),
        )
    }

    fun exam(minutes: Int?): Exam = Exam(spare, minutes = minutes)

    fun lock(
        before: LockDef.Door = LockDef.Door.Phone(spare),
        minutes: Int = 4,
    ): LockDef =
        LockDef(
            "glass",
            LockPad(LockPad.Kind.DIGITS, 4, emptyList()),
            minutes,
            before,
            StoryLine(SeasonId("s1"), 1, ASK),
        )

    fun open(
        episode: EpisodePack,
        title: TitlePack = this.title,
    ): SessionClock =
        (title to episode).sessionClock().also {
            it.perform(Intent.SetPace(Pace.INSTANT))
            it.perform(Intent.Unlock())
            it.goOn()
        }

    fun contents(
        frame: SessionState,
        phone: PhoneId = spare,
    ): PhoneContents = PhoneContents(title, frame, phone, title.files)

    /** A look by hand, as the session will store it. */
    fun look(
        frame: SessionState,
        target: Target,
    ): Look {
        val hand = checkNotNull(Phones.inHand(frame))
        val key = frame.episode
        return Look(key.season.value, key.episode, hand.phone, target, Phones.visit(frame.view, hand))
    }

    const val ASK = 6
}

/** Follows the story and takes up every phone that is laid before the player, until a question waits or the episode ends. */
internal fun SessionClock.goOn() {
    repeat(PHONES) {
        followNotices()
        if (!director.state.value.director.locked) return
        perform(Intent.Unlock())
    }
    followNotices()
}

/** The same with a save under it. */
internal fun SaveRig.goOn(session: TitleSession) {
    repeat(PHONES) {
        session.intent(Intent.Unlock())
        time.advance(A_WHILE)
        while (session.state.value.director.mode == DirectorMode.WAITING_FOCUS) {
            val screen = session.state.value.director
            val next = screen.notices.last()
            session.intent(if (screen.locked) Intent.Unlock(next) else Intent.Focus(next.context))
            time.advance(A_WHILE)
        }
    }
}

private const val PHONES = 3
private const val A_WHILE = 60_000L
