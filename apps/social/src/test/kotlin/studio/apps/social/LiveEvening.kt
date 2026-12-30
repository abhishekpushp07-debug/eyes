package studio.apps.social

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import studio.apps.social.live.liveTime
import studio.apps.social.live.lookUp
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.social.Social
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.EngineApi
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.media.video.api.ClipRef
import studio.media.video.fake.FakePlayback
import studio.media.video.fake.FakeVideoEngine
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.StreamDef
import studio.script.model.StreamTable
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import studio.script.model.story.StoryLine
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertNotNull

/** Ten minutes of an evening are two minutes of the player's. Ann is live all the time, whoever looks. */
@Suppress("MagicNumber") // Minutes and frames of one evening.
internal object LiveStory {
    const val FPS = 24
    private val me = Contact(ContactId("self"), "Player", kind = ContactKind.ME)
    private val ann = Contact(ContactId("ann"), "Ann")
    val room = thread("room", ThreadKind.APP, "square")
    val chat = thread("chat", ThreadKind.CHAT, "chat")
    private val manifest = TitleManifest(TitleId("live"), "Live", 1, EngineApi.CURRENT, seasons = emptyList())
    val title =
        TitlePack(
            manifest,
            Cast(listOf(me, ann), listOf(room, chat)),
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            emptyMap(),
            release = false,
        )
    private val day = StoryDate(2030, 1, 1)
    val nine = StoryInstant(day, StoryClock(21 * 60))
    private val ended = SysEvent("app.notice", mapOf("app" to "Square", "text" to "It has ended"))
    private val ops =
        listOf(
            Op.Enter(OpContext.InThread(room.id)),
            Op.Sys(SysEvent("app.notice", mapOf("app" to "Square", "text" to "Ann is live")), nine),
            Op.Say(ann.id, Body.Text("Can you see me?"), nine + 5),
            Op.Sys(ended, nine + 10),
            Op.Enter(OpContext.InThread(chat.id)),
            Op.Say(ann.id, Body.Text("Were you there?"), nine + 30),
            Op.Lock("Night", true),
        )
    private val stretch =
        JsonObject(
            mapOf("realtime" to JsonObject(mapOf("until" to JsonPrimitive("21:10"), "cap" to JsonPrimitive(120)))),
        )

    private val answers = listOf("Yes", "Say nothing").map { OptionDef(it) }
    private val question = InteractionDef(Presentation.REPLY, null, Resolution.COMMIT, "Answer her", null, answers)
    val quiet = pack(ops)

    /** The same evening with a question in the room, for which there are twenty seconds. */
    val asks = pack(ops.toMutableList().apply { add(3, Op.Ask(0)) })

    private fun pack(ops: List<Op>): EpisodePack {
        val season = SeasonId("s1")
        val end = StoryLine(season, 1, ops.indexOfFirst { it is Op.Sys && it.event == ended })
        val stream = StreamTable(listOf(StreamDef(AppId("square"), StoryLine(season, 1, 1), end = end)))
        val clock = JsonObject(mapOf("deadline" to JsonPrimitive(20), "onTimeout" to JsonPrimitive(1)))
        val asked = ops.withIndex().filter { it.value is Op.Ask }
        return EpisodePack(
            PackHeader(manifest.id, season, 1, "One", day, ""),
            ops,
            asked.map { question },
            direction = mapOf("stage.1" to stretch) + asked.associate { "choice.${it.index}" to clock },
        ).run { withTables(tables, mapOf(StreamTable.TABLE.name to StreamTable.TABLE.encode(stream))) }
    }

    val clip = ClipRef(AssetId("film/ann"), hasSmall = true, hasLarge = false, 120 * FPS, FPS)
    val frames = checkNotNull(clip.clock)

    private fun thread(
        id: String,
        kind: ThreadKind,
        app: String,
    ) = ThreadDef(ThreadId(id), id, kind, "Ann", AppId(app), listOf(ann.id))
}

@Suppress("MagicNumber") // No time at all.
internal class LiveEvening(
    val time: VirtualDirector<TitleSession, SessionState>,
) {
    val session = time.director
    val screen get() = session.state.value.director
    private val video = FakeVideoEngine({ time.nowMs })

    /** The room as its page draws it. */
    val shown get() = Social.room(session.state.value, AppId("square")).state

    fun play(intent: Intent) {
        session.intent(intent)
        time.advance(0)
    }

    fun look(film: FakePlayback) = film.lookUp(session.state.value.liveTime, LiveStory.frames, time.nowMs)

    /** He opens the room. The film is a new one, as after any way back. */
    fun enter(): FakePlayback = video.open(LiveStory.clip).also(::look)

    fun FakePlayback.seconds() = frame() / LiveStory.FPS.toFloat()
}

@Suppress("MagicNumber") // She goes live within the first minute.
internal fun evening(
    pack: EpisodePack = LiveStory.quiet,
    play: LiveEvening.() -> Unit,
) {
    VirtualDirector(
        { scope, clock ->
            val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
            TitleSession(scope, LiveStory.title, pack, clock, dispatcher = dispatcher)
        },
        { it.state },
    ).use { time ->
        val evening = LiveEvening(time)
        evening.play(Intent.Unlock())
        evening.play(Intent.Focus(OpContext.InThread(LiveStory.room.id)))
        repeat(60_000) { if (evening.screen.span == null) time.advance(1) }
        assertNotNull(evening.screen.span, "She never went live")
        evening.play()
    }
}
