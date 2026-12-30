package studio.apps.ledger

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.coroutines.launch
import studio.apps.ledger.book.NotebookArchive
import studio.apps.ledger.book.notebookHome
import studio.apps.ledger.book.pageMenu
import studio.apps.ledger.page.LedgerPage
import studio.apps.ledger.page.PageChoice
import studio.apps.ledger.page.PageInk
import studio.apps.ledger.page.PageReply
import studio.apps.ledger.page.closeDay
import studio.apps.ledger.page.display
import studio.apps.ledger.page.editPage
import studio.apps.ledger.page.noteDraft
import studio.apps.ledger.page.notebookInk
import studio.apps.ledger.page.onPage
import studio.apps.ledger.page.readPage
import studio.engine.query.NotebookPage
import studio.engine.query.NotebookReader
import studio.engine.session.SessionState
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.script.model.LexKeys
import studio.script.model.pack.TitlePack
import studio.ui.kit.Studio
import studio.ui.kit.icons.Icons
import studio.ui.phone.cards.CardCollection
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest

/** The launcher uses the title's app definition. These defaults apply only to missing artwork or labels. */
public class LedgerPlugin private constructor(
    private val owner: TitleSession,
    private val title: TitlePack,
    private val mounted: SessionPhoneHost<AppRoute, SurfaceRequest, *>?,
    private val id: AppId,
) : AppPlugin {
    private val reader = NotebookReader(owner, title.manifest)
    override val kind: String = KIND
    override val defaultIcon: ImageVector get() = Icons.File
    override val labelKey: String = "app.ledger"

    override fun badge(state: SessionState): Int =
        if (mounted?.attachedTo(owner) != false && reader.badged(state)) PENDING else NONE

    /** The title of the host has the look of the phone in his hand. It is another object there, and the same story. */
    private fun owns(host: AppPluginHost): Boolean =
        host.title.manifest.id == title.manifest.id && (mounted == null || host === mounted) &&
            (host as? SessionPhoneHost<*, *, *>)?.attachedTo(owner) == true

    internal fun visible(
        state: SessionState,
        route: AppRoute,
        host: AppPluginHost,
    ): LedgerPage? {
        if (!owns(host) || route.app != id || route.thread != null) return null
        return reader.page(state)?.display()
    }

    @Composable
    override fun Screen(
        route: AppRoute,
        host: AppPluginHost,
    ) {
        val state by owner.state.collectAsState()
        if (state !== owner.state.value || !owns(host)) return
        if (route.app != id || route.thread != null) return
        val page = remember(state, route, host) { visible(state, route, host) }
        val scope = rememberCoroutineScope()
        val ink = notebookInk(Studio.colors, Studio.type)
        var signing by remember(state.playback) { mutableStateOf<Int?>(null) }
        if (page == null) {
            archive(state, host, ink, signing) { signing = null }
            return
        }
        val token = host.title.manifest.vocab.unknownToken
        val label = host.lex.text(LexKeys.LEDGER_COMMIT)
        val draft = remember(owner, state.playback, page.number) { page.noteDraft(owner, state) }
        pageMenu({ archive(state, host, ink, null) {} }) {
            draft.editPage(page, ink, token, label) { input, result ->
                if (!owns(host) || reader.page(state)?.number != input.page) {
                    result(false)
                } else {
                    signing = page.number
                    owner.playFrom(state, input) { accepted, _ ->
                        scope.launch {
                            if (!accepted) signing = null
                            result(accepted)
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun archive(
        state: SessionState,
        host: AppPluginHost,
        ink: PageInk,
        signing: Int?,
        finish: () -> Unit,
    ) {
        val pages = remember(state) { reader.signed(state) }
        val signed = pages.firstOrNull()
        if (signed != null && signed.number == signing) {
            closeDay(signed.display(), checkNotNull(signed.written), ink, title.manifest.vocab.unknownToken, finish)
            return
        }
        val question = signed?.let { inline(state, host, it.number) }
        val synced = reader.synced(state)
        if (signed != null && question != null && !question.readOnly) {
            readPage(signed.display(), checkNotNull(signed.written), ink, synced, question)
        } else {
            var past by remember(reader, state) { mutableStateOf<List<NotebookPage>>(emptyList()) }
            LaunchedEffect(reader, state) { past = reader.previous(state) }
            val archive =
                remember(state, pages, past, synced, question) {
                    NotebookArchive(reader, state, pages + past, synced?.takeIf { signed != null }, question)
                }
            val collection = remember(title, state.view) { CardCollection(title, state) }
            notebookHome(collection, ink, archive)
        }
    }

    @Composable
    private fun inline(
        state: SessionState,
        host: AppPluginHost,
        page: Int,
    ): PageChoice<studio.engine.query.OptionView>? {
        val scope = rememberCoroutineScope()
        var reply by remember(state.playback, page) { mutableStateOf<PageReply?>(null) }
        val prior = reply
        return remember(state, host, prior) {
            val choice = reader.inline(state)
            val choose: (Input.Choose) -> Unit = { input ->
                if (choice != null && owns(host)) {
                    owner.playFrom(state, input) { accepted, _ ->
                        if (accepted) scope.launch { reply = PageReply(choice, state.view.revealed) }
                    }
                }
            }
            if (prior == null) {
                choice?.onPage(choose)
            } else {
                prior.present(choice, reader.narration(state, page, prior.after), choose)
            }
        }
    }

    public companion object {
        private const val KIND = "ledger"
        private const val PENDING = 1
        private const val NONE = 0

        /** Build the launcher registry before the navigator mounts its host. Validate that host on every action. */
        public fun forTitle(
            owner: TitleSession,
            title: TitlePack,
        ): LedgerPlugin? {
            val app = title.manifest.apps.singleOrNull { it.kind == KIND } ?: return null
            return LedgerPlugin(owner, title, null, app.id)
        }

        public fun attach(
            owner: TitleSession,
            host: SessionPhoneHost<AppRoute, SurfaceRequest, *>,
        ): LedgerPlugin? {
            if (!host.attachedTo(owner)) return null
            val app =
                host.title.manifest.apps
                    .singleOrNull { it.kind == KIND } ?: return null
            return LedgerPlugin(owner, host.title, host, app.id)
        }
    }
}
