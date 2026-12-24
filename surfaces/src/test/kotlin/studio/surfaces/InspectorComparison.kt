package studio.surfaces

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import studio.apps.chat.ChatPlugins
import studio.engine.director.Pace
import studio.engine.query.argumentView
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.kernel.AppId
import studio.kernel.AssetId
import studio.kernel.CardId
import studio.kernel.ContactId
import studio.kernel.EngineApi
import studio.kernel.SeasonId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.CardSeriesDef
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.LexKeys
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
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.surfaces.answer.answerBar
import studio.surfaces.compare.ComparisonFrame
import studio.surfaces.compare.ImagePoint
import studio.surfaces.compare.pictures
import studio.testkit.VirtualDirector
import studio.ui.kit.Studio
import studio.ui.kit.StudioTheme
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.questionFrame
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import kotlin.coroutines.ContinuationInterceptor

/** Use a synthetic incoming line so full-screen references never depend on an unpublished episode. */
internal class InspectorComparison {
    private val player = Contact(ContactId("player"), "You", kind = ContactKind.ME)
    private val peer = Contact(ContactId("inspector"), "Inspector")
    private val thread =
        ThreadDef(ThreadId("desk"), peer.name, ThreadKind.CHAT, peer.name, AppId("chat"), listOf(peer.id, player.id))
    private val series = CardSeriesDef(CardId("notes"), "Field notes", "(?<n>[0-9]+) (?<text>.+)", COUNT)
    private val manifest =
        TitleManifest(
            TitleId("sample"),
            "Desk",
            FIRST,
            EngineApi.CURRENT,
            seasons = emptyList(),
            cardSeries = listOf(series),
        )
    private val cast = Cast(listOf(player, peer), listOf(thread))
    private val title =
        TitlePack(manifest, cast, emptyMap(), CatalogEntry.from(manifest), emptyMap(), emptyMap(), false)
    private val day = StoryDate(YEAR, FIRST, FIRST)
    private val header = PackHeader(manifest.id, SeasonId("s"), FIRST, "", day, "")
    private val answer = OptionDef(ArgumentSample.PLATE, targets = listOf(Target.Hotspot(AssetId(LATER), "plate")))
    private val prompt =
        InteractionDef(Presentation.TOOL, TOOL, Resolution.COMMIT, ArgumentSample.NUMBER, null, listOf(answer))
    private val arrival = Op.Say(peer.id, Body.Text(ArgumentSample.INSPECT), StoryInstant(day, StoryClock(MINUTE)))
    private val ops = listOf(Op.Enter(OpContext.InThread(thread.id)), arrival, Op.Ask(START), Op.Lock("End", true))
    private val source =
        buildJsonObject {
            put("form", "overlay")
            put("earlier", EARLIER)
            put("later", LATER)
            put("tapOn", LATER)
        }
    private val direction =
        mapOf(
            "choice.${ops.indexOfFirst { it is Op.Ask }}" to source,
            "art.$EARLIER" to photo(EARLIER, "23:48"),
            "art.$LATER" to photo(LATER, "23:58"),
        )
    private val pack = EpisodePack(header, ops, listOf(prompt), direction = direction)
    private val chat = ChatPlugins.forTitle(title).single { it.kind == "chat" }

    fun checkFirstFrame() {
        withInspector(pack) { _, route, host ->
            spokenScreen({ chat.Screen(route, host) }) {
                val text = initialNodes().flatMap { listOf(it.label, it.description) }
                check(text.any { peer.name in it }) { "The thread heading is missing on entry" }
                check(text.any { ArgumentSample.INSPECT in it }) { "The revealed line is missing on entry" }
                check(host.lex.text(LexKeys.CHAT_TODAY) in text) { "The day label is missing on entry" }
            }
        }
    }

    fun capture(
        config: ShotConfig,
        ring: ImagePoint?,
    ) {
        val name = if (ring == null) "compare-question" else "compare-ring"
        withInspector(pack) { session, route, host ->
            val visible = checkNotNull(session.state.value.interaction)
            val view = checkNotNull(session.state.value.argumentView(visible))
            val photos = ComparisonFrame(view, gate(false), gate(true))
            if (ring != null) photos.tap(ring)
            Shot.capture(name, config) {
                StudioTheme(dark = config.dark, reduceMotion = true) {
                    questionFrame(visible.prompt, TOOL) {
                        Column(Modifier.fillMaxSize()) {
                            Box(Modifier.weight(FILL)) { chat.Screen(route, host) }
                            comparisonPanel(photos)
                        }
                    }
                }
            }
        }
    }

    fun captureAward(config: ShotConfig) {
        val fields = mapOf("series" to series.id.value, "n" to COUNT.toString(), "text" to "Check the clock.")
        val event = Op.Sys(SysEvent("card", fields), arrival.at)
        val rows = listOf(ops.first(), arrival, event, Op.Ask(START), ops.last())
        val episode = EpisodePack(header, rows, listOf(prompt))
        withInspector(episode) { session, route, host ->
            check(session.state.value.interaction != null)
            Shot.capture("card-conversation", config) {
                StudioTheme(dark = config.dark, reduceMotion = true) {
                    chat.Screen(route, host)
                }
            }
        }
    }

    private fun withInspector(
        episode: EpisodePack,
        show: (TitleSession, AppRoute, SessionPhoneHost<AppRoute, SurfaceRequest, Unit>) -> Unit,
    ) {
        playing(episode).use { time ->
            val session = time.director
            session.intent(Intent.SetPace(Pace.INSTANT))
            time.advance(INITIAL)
            val notice =
                session.state.value.director.notices
                    .single()
            session.intent(Intent.Unlock(notice))
            time.advanceUntilIdle()
            val route = AppRoute(thread.host, thread.id)
            SessionPhoneHost(session, title, NoSheet, Unit) {}.use { host ->
                show(session, route, host)
            }
        }
    }

    private fun photo(
        id: String,
        taken: String,
    ) = buildJsonObject {
        putJsonArray("assets") { add(id) }
        put("taken", taken)
    }

    private fun playing(episode: EpisodePack) =
        VirtualDirector(
            { scope, clock ->
                val dispatcher = scope.coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
                TitleSession(scope, title, episode, clock, dispatcher = dispatcher)
            },
            { it.state },
        )

    private companion object {
        const val YEAR = 2028
        const val FIRST = 1
        const val COUNT = 2
        const val MINUTE = 1438
        const val TOOL = "compare"
        const val EARLIER = "gate-before"
        const val LATER = "gate-after"
        const val START = 0
        const val INITIAL = 0L
    }
}

@Composable
private fun comparisonPanel(photos: ComparisonFrame) {
    val lex = Studio.lexicon
    val body = Studio.type.body.copy(color = Studio.colors.onSurfaceHigh)
    Column(
        Modifier.fillMaxWidth().background(Studio.colors.surface0).padding(Studio.dimens.space12),
        verticalArrangement = Arrangement.spacedBy(Studio.dimens.space8),
    ) {
        photos.pictures(body)
        if (photos.ring.value !=
            null
        ) {
            answerBar(lex.text(LexKeys.COMPARE_CONFIRM), lex.text(LexKeys.DECISION_CONFIRM), body) {}
        }
    }
}

private const val FILL = 1f
