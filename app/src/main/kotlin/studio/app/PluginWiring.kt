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
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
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
import studio.surfaces.sessionCard
import studio.ui.kit.components.QuietButton
import studio.ui.kit.components.Text
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.Plugins
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.MessageLinks
import kotlin.coroutines.CoroutineContext

internal class PlaybackTools(
    val links: MessageLinks,
    val background: CoroutineContext,
    val feedback: SearchFeedback,
    val images: AppImages? = null,
    val models: EvidenceModels? = null,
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
    ): Plugins {
        require(pack.header.title == title.manifest.id)
        val coach = title.manifest.phone.gestureCoach
        val card = sessionCard(owner, title.manifest.vocab.tools.keys, tools.feedback.choices)
        return Plugins(
            applications =
                ChatPlugins.forTitle(title) +
                    listOfNotNull(
                        filesApp(owner, title, pack, tools.background),
                        LedgerPlugin.forTitle(owner, title),
                        inventory(title, pack, owner, tools, details),
                        PlaceholderApp("recorder", "Recorder") { Icons.Mic },
                    ),
            tools =
                listOf(
                    card,
                    PlaceholderSurface("dialog"),
                    clockSurface(owner, title, pack, groupInfoArtifact(title.cast)).coached(owner, coach),
                    searchSurface(
                        owner,
                        title,
                        tools.background,
                        tools.links::open,
                        tools.feedback,
                    ).coached(owner, coach),
                    ComparePlugin(
                        owner,
                        card,
                        tools.feedback.choices,
                        comparisonPages(owner, pack),
                        tools.images?.forComparison(title, pack) ?: { null },
                    ).coached(owner, coach),
                    CrossPlugin(owner, card).coached(owner, coach),
                ),
        )
    }

    private fun inventory(
        title: TitlePack,
        pack: EpisodePack,
        owner: TitleSession,
        tools: PlaybackTools,
        details: ProofLinks,
    ): AppPlugin {
        val evidence =
            EvidenceActions(
                answers = details.answers,
                history = owner.selectors::pinFacts,
                media =
                    EvidenceMedia(
                        openMessage = tools.links::openFromChat,
                        recent = tools.recent,
                        models = tools.models,
                    ),
                bookmarks =
                    EvidenceBookmarks(
                        owner,
                        title.manifest,
                        title.cast::groupInfoExcerpt,
                        EvidenceReading(documentSource(owner, pack), signedPageSource()),
                        groupInfoSource(title.cast),
                    ),
            )
        return evidenceApp(evidence, pack.header.episode.toString()) { id -> pack.pins.firstOrNull { it.id == id } }
    }

    fun build(title: TitlePack? = null): Plugins =
        Plugins(
            applications =
                (title?.let(ChatPlugins::forTitle) ?: listOf(ChatPlugins.chat, ChatPlugins.messages)) +
                    listOf(
                        PlaceholderApp("files", "Files") { Icons.Folder },
                        PlaceholderApp("ledger", "Ledger") { Icons.File },
                        evidenceApp(),
                        PlaceholderApp("recorder", "Recorder") { Icons.Mic },
                    ),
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

private class PlaceholderApp(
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
