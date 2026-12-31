package studio.apps.chat

import kotlinx.coroutines.CoroutineDispatcher
import studio.engine.director.Gate
import studio.engine.director.Pace
import studio.engine.session.Intent
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.kernel.StoryClock
import studio.kernel.StoryInstant
import studio.script.model.Cast
import studio.script.model.LexKeys
import studio.script.model.Lexicons
import studio.script.model.ThreadDef
import studio.script.model.ThreadKind
import studio.script.model.ir.AssetRef
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.SayMeta
import studio.script.model.ir.SysEvent
import studio.script.model.pack.PackCodec
import studio.script.model.pack.PackExpectation
import studio.script.model.pack.PackReader
import studio.testkit.VirtualDirector
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.assertEquals

internal typealias MediaSession = VirtualDirector<TitleSession, SessionState>

@Suppress("MagicNumber") // Pack operation addresses and zero-delay virtual clock.
internal class MediaSessionFixture(
    mixedAlbum: Boolean = false,
    private val voice: Boolean = false,
    outgoing: Boolean = false,
    unknown: Boolean = false,
    systemMedia: SysEvent? = null,
) {
    private val base = ArtworkEpisode()
    private val lexicon = mapOf(LexKeys.CHAT_PHOTO to "Foto", LexKeys.NOTICE_PHOTO to "Image")
    private val hash = "c".repeat(64)
    val title =
        base.titlePack.copy(
            cast = if (unknown) unknownCast() else base.titlePack.cast,
            lexicon = lexicon,
            assets =
                when {
                    voice -> mapOf("clip" to hash)
                    outgoing -> mapOf("outgoing" to hash)
                    else -> base.titlePack.assets
                },
        )
    val words = Lexicons.layered(lexicon).value
    val cast = title.cast
    val thread = base.thread
    val context = OpContext.InThread(thread)
    private val player = base.start.player
    private val sender = cast.contacts.first { it.id != player }.id
    private val first =
        if (voice) {
            Body.Media("voice", seconds = 60, transcript = "Spoken words")
        } else {
            Body.Media("photo", count = if (mixedAlbum) 2 else 1, caption = "Blue sky")
        }
    private val later =
        if (voice) {
            Body.Media("voice", seconds = 30, transcript = "Recorded later")
        } else {
            Body.Media("photo", caption = "New photo")
        }
    private val ops =
        listOf(
            Op.Enter(context),
            Op.Jump(3),
            Op.Say(sender, Body.Media("photo", caption = "Skipped")),
            Op.Say(sender, first),
            if (outgoing) {
                Op.Say(
                    player,
                    Body.Media("photo", caption = "Shared frame"),
                    StoryInstant(base.pack.header.date, StoryClock(750)),
                    SayMeta(forwarded = true),
                )
            } else {
                Op.Say(player, Body.Text("Continue"))
            },
            if (systemMedia != null) {
                Op.Sys(systemMedia)
            } else {
                Op.Say(sender, later)
            },
            Op.Say(player, Body.Text("Next")),
            Op.Lock("Done", true),
        )
    private val refs =
        buildList {
            add(AssetRef("skipped", "image", true, "4:3", op = 2))
            if (voice) {
                add(AssetRef("clip", "voice", false, hash = hash, op = 3))
                add(AssetRef("unavailable", "voice", true, op = 5))
                return@buildList
            }
            if (mixedAlbum) add(AssetRef("real", "image", false, hash = "a".repeat(64), op = 3))
            add(AssetRef("wide", "image", true, "4:3", op = 3))
            if (outgoing) add(AssetRef("outgoing", "image", false, hash = hash, op = 4))
            if (systemMedia != null) return@buildList
            if (mixedAlbum) {
                add(AssetRef("second", "image", false, hash = "b".repeat(64), op = 5))
            } else {
                add(AssetRef("tall", "image", true, "3:4", op = 5))
            }
        }
    private val header = base.pack.header
    private val encoded = PackCodec.V1.encode(EpisodePack(header, ops).withAssets(false, refs))
    private val expected = PackExpectation(header.title, header.season, header.episode, cast)
    val pack = checkNotNull(PackReader.read(encoded, expected).getOrNull())

    private fun unknownCast(): Cast {
        val original = base.titlePack.cast
        val chat = original.threads.single()
        val masked = ThreadDef(chat.id, chat.written, ThreadKind.UNKNOWN_NUMBER, "•• 42", chat.host, chat.members)
        return Cast(original.contacts, listOf(masked))
    }

    fun playing(
        source: EpisodePack = pack,
        gate: Gate? = null,
    ): MediaSession =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, source, clock, dispatcher = dispatcher, gate = gate)
            },
            { it.state },
        )

    fun unlock(
        time: MediaSession,
        preview: String = if (voice) "Voice note · 1:00" else "Image",
    ) {
        time.director.intent(Intent.SetPace(Pace.INSTANT))
        time.advance(0L)
        val notice =
            time.director.state.value.director.notices
                .single()
        assertEquals(preview, notice.preview)
        time.director.intent(Intent.Unlock(notice))
        time.advanceUntilIdle()
    }
}
