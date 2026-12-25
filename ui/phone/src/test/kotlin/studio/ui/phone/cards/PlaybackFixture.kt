package studio.ui.phone.cards

import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.SessionStatus
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.CardId
import studio.kernel.ContactId
import studio.kernel.EpisodeId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.AttentionMode
import studio.script.model.CardSeriesDef
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.EpisodeRef
import studio.script.model.PacingProfile
import studio.script.model.SeasonDef
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.TitleManifest
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PackHeader
import studio.script.model.ir.PageDef
import studio.script.model.ir.PagePart
import studio.script.model.ir.SysEvent
import studio.script.model.pack.TitlePack
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor

internal typealias Playback = VirtualDirector<TitleSession, SessionState>

internal const val EPISODE = 1
internal const val START_MS = 0L
internal const val AWARD = 1
internal val chat = OpContext.InThread(ThreadId("chat"))
internal val series = CardId("sample")
private const val YEAR = 2020
private const val MONTH = 1
private const val DAY = 1
private const val VERSION = 1
private const val PAGE = 0
private val sender = ContactId("a")

/** Stop at the one-letter message, before FREE playback can reveal the reward. */
internal fun Playback.advanceToFirstNotice() {
    advance(PacingProfile().run { bubbleGapMs + minTypingMs })
}

internal fun Playback.unlockFirstNotice() {
    advanceToFirstNotice()
    val notices = director.state.value.director.notices
    director.intent(Intent.Unlock(notices.single()))
}

/** A synthetic incoming message and a reward followed by a stable player stop. */
internal fun withPlayback(
    pair: Boolean = false,
    run: (Playback) -> Unit,
) {
    val header = header()
    val card = SysEvent("card", mapOf("series" to series.value, "n" to AWARD.toString(), "text" to "A"))
    val ops =
        buildList {
            add(Op.Enter(chat))
            add(Op.Say(sender, Body.Text("a")))
            add(Op.Sys(card))
            if (pair) {
                val next = mapOf("series" to series.value, "n" to AWARD.inc().toString(), "text" to "B")
                add(Op.Sys(SysEvent("card", next)))
            }
            add(Op.Page(PAGE))
            add(Op.Lock("", true))
        }
    val page = PageDef(listOf(listOf(PagePart.Blank("a"))), listOf("a", "?"))
    val pack = EpisodePack(header, ops, pages = listOf(page))
    val title = sampleTitle(header)
    val clock =
        VirtualDirector(
            { scope, time ->
                val queue = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, pack, time, dispatcher = queue)
            },
            { it.state },
        )
    clock.use {
        try {
            run(it)
        } finally {
            it.director.intent(Intent.Close)
            it.advanceUntilIdle()
            check(it.director.state.value.status == SessionStatus.CLOSED)
        }
    }
}

private fun header() = PackHeader(TitleId("sample"), SeasonId("s1"), EPISODE, "", StoryDate(YEAR, MONTH, DAY), "")

internal fun sampleTitle(header: PackHeader = header()): TitlePack {
    val episode = EpisodeRef(EpisodeId("e1"), EPISODE, "sample.story")
    val season = SeasonDef(header.season, "sample", listOf(episode))
    val manifest =
        TitleManifest(
            header.title,
            "sample",
            VERSION,
            header.engineApi,
            seasons = listOf(season),
            attention = AttentionMode.FREE,
            cardSeries = listOf(CardSeriesDef(series, "Reward", "(?<n>[0-9]+) (?<text>.+)", AWARD.inc())),
        )
    val me = Contact(ContactId("me"), "Me", kind = ContactKind.ME)
    val thread = ThreadDef(chat.id, "A", ThreadKind.CHAT, "A", AppId("chat"), listOf(me.id, sender))
    val cast = Cast(listOf(me, Contact(sender, "A")), listOf(thread))
    return TitlePack(manifest, cast, emptyMap(), CatalogEntry.from(manifest), emptyMap(), emptyMap(), false)
}
