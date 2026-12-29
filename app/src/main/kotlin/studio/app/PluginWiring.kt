package studio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import studio.app.book3.PhaseWiring
import studio.app.book3.PlayingTitle
import studio.app.book3.phaseWirings
import studio.apps.chat.ChatPlugins
import studio.apps.chat.info.groupInfoArtifact
import studio.apps.chat.info.groupInfoExcerpt
import studio.apps.chat.info.groupInfoSource
import studio.apps.evidence.board.EvidenceBookmarks
import studio.apps.evidence.board.EvidenceReading
import studio.apps.evidence.detail.EvidenceActions
import studio.apps.evidence.detail.EvidenceMedia
import studio.apps.evidence.detail.EvidenceModels
import studio.apps.evidence.evidenceApp
import studio.apps.evidence.picker.EvidenceRecents
import studio.apps.files.doc.comparisonPages
import studio.apps.files.documentSource
import studio.apps.files.filesApp
import studio.apps.ledger.LedgerPlugin
import studio.apps.ledger.page.signedPageSource
import studio.engine.query.selectors
import studio.engine.session.PackSource
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.media.video.api.VideoEngine
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.OpContext
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.surfaces.cardSurface
import studio.surfaces.clock.clockSurface
import studio.surfaces.coach.coached
import studio.surfaces.compare.ComparePlugin
import studio.surfaces.cross.CrossPlugin
import studio.surfaces.search.SearchFeedback
import studio.surfaces.search.searchSurface
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.ScenePlugin
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.MessageLinks
import kotlin.coroutines.CoroutineContext

/** The verified media of one playback. [packs] also opens what no picture loader reads: a clip, a sound, a place. */
internal class PlaybackMedia(
    val images: AppImages,
    val models: EvidenceModels?,
    val packs: PackSource,
    /** The one player of this phone. Never open another. Null: show stills. */
    val video: VideoEngine? = null,
)

internal class PlaybackTools(
    val links: MessageLinks,
    val background: CoroutineContext,
    val feedback: SearchFeedback,
    val media: PlaybackMedia? = null,
) {
    val recent = EvidenceRecents()
}

internal object PluginWiring {
    val pendingApps: Set<String> = setOf("external")
    val pendingTools: Set<String> = setOf("clock", "compare", "search", "cross")

    /** Retain only the current playback's title resources. Never cache a session in the launcher registry. */
    fun install(
        title: TitlePack,
        pack: EpisodePack,
        owner: TitleSession,
        tools: PlaybackTools,
        details: ProofLinks = ProofLinks(owner, tools.links::openEvidence),
    ): Plugins = install(PlayingTitle(title, pack, owner, tools, details))

    /** Each phase stands behind the apps and tools below. The coach leaves a tool without a gesture unchanged. */
    fun install(
        at: PlayingTitle,
        phases: List<PhaseWiring> = phaseWirings,
    ): Plugins {
        val coach = at.title.manifest.phone.gestureCoach
        val later = phases.flatMap { phase -> phase.tools(at).map { it to phase.gestures[it.kind] } }
        return Plugins(
            applications = apps(at) + phases.flatMap { it.apps(at) },
            tools =
                tools(at).map { it.coached(at.owner, coach) } +
                    later.map { (tool, gesture) -> tool.coached(at.owner, coach, gesture) },
            scenes = later.mapNotNull { (tool) -> tool as? ScenePlugin },
        )
    }

    private fun apps(at: PlayingTitle): List<AppPlugin> =
        ChatPlugins.forTitle(at.title) +
            listOfNotNull(
                filesApp(at.owner, at.title, at.pack, at.tools.background),
                LedgerPlugin.forTitle(at.owner, at.title),
                inventory(at),
                ChatPlugins.recorder(at.title),
            )

    private fun tools(at: PlayingTitle): List<SurfacePlugin> =
        listOf(
            at.card,
            PlaceholderSurface("dialog"),
            clockSurface(at.owner, at.title, at.pack, groupInfoArtifact(at.title.cast)),
            searchSurface(at.owner, at.title, at.tools.background, at.tools.links::open, at.tools.feedback),
            ComparePlugin(
                at.owner,
                at.card,
                at.tools.feedback.choices,
                comparisonPages(at.owner, at.pack),
                at.tools.media
                    ?.images
                    ?.forComparison(at.title, at.pack) ?: { null },
            ),
            CrossPlugin(at.owner, at.card),
        )

    private fun inventory(at: PlayingTitle): AppPlugin {
        val title = at.title
        val episode = at.pack
        val evidence =
            EvidenceActions(
                answers = at.details.answers,
                history = at.owner.selectors::pinFacts,
                media =
                    EvidenceMedia(
                        openMessage = at.tools.links::openFromChat,
                        recent = at.tools.recent,
                        models = at.tools.media?.models,
                    ),
                bookmarks =
                    EvidenceBookmarks(
                        at.owner,
                        title.manifest,
                        title.cast::groupInfoExcerpt,
                        EvidenceReading(documentSource(at.owner, episode), signedPageSource()),
                        groupInfoSource(title.cast),
                    ),
            )
        return evidenceApp(evidence, episode.header.episode.toString()) { id ->
            episode.pins.firstOrNull { it.id == id }
        }
    }

    fun build(
        title: TitlePack? = null,
        phases: List<PhaseWiring> = phaseWirings,
    ): Plugins =
        Plugins(
            applications =
                (title?.let(ChatPlugins::forTitle) ?: listOf(ChatPlugins.chat, ChatPlugins.messages)) +
                    listOf(
                        PlaceholderApp("files", "Files") { Icons.Folder },
                        PlaceholderApp("ledger", "Ledger") { Icons.File },
                        evidenceApp(),
                        ChatPlugins.recorder(title),
                    ) + phases.flatMap { it.catalog(title) },
            tools =
                listOf(
                    cardSurface(
                        title
                            ?.manifest
                            ?.vocab
                            ?.tools
                            ?.keys
                            .orEmpty(),
                    ),
                    PlaceholderSurface("dialog"),
                ),
        )
}

internal class PlaceholderApp(
    override val kind: String,
    private val label: String,
    private val icon: () -> ImageVector,
) : AppPlugin {
    override val defaultIcon: ImageVector get() = icon()
    override val labelKey: String = "app.$kind"

    @Composable
    override fun Screen(
        route: AppRoute,
        host: AppPluginHost,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(label)
        }
    }

    override fun badge(state: SessionState): Int =
        state.director.notices.count { (it.context as? OpContext.InApp)?.id?.value == kind }
}

private class PlaceholderSurface(
    override val kind: String,
) : SurfacePlugin {
    @Composable
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val prompt = request.interaction
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text(prompt.prompt)
            for (option in prompt.options) {
                QuietButton(option.label, { host.choose(option.index) }, enabled = !option.tried)
            }
            if (prompt.dismissible) QuietButton("Close", host::dismiss)
        }
    }
}
