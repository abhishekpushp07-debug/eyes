package studio.surfaces

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import studio.apps.ledger.LedgerPlugin
import studio.engine.query.NotebookReader
import studio.engine.session.Intent
import studio.engine.vm.Input
import studio.kernel.AppId
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PagePart
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SessionPhoneHost
import studio.ui.phone.plugin.SurfaceRequest
import studio.ui.phone.shell.PhoneNavigator

internal fun spokenLedger() {
    ToolSession(::pageFixture).use { phone ->
        val context = (phone.pack.ops.first() as Op.Enter).context as OpContext.InApp
        phone.session.intent(Intent.Focus(context))
        phone.settle()
        val page = phone.pack.pages.first()
        val count = page.lines.flatten().count { it is PagePart.Blank }
        val words = List(count) { page.bank.first() }
        phone.ledgerEntry(context.id, words) { sign ->
            phone.play(Input.Fill(FIRST, List(count) { FIRST }), sign)
        }
        val visible = NotebookReader(phone.session, phone.title.manifest)
        check(visible.signed(phone.state).single().written == words)
    }
}

internal fun ToolSession.ledgerEntry(
    app: AppId,
    words: List<String>,
    dispatch: (() -> Unit) -> Unit,
) {
    SessionPhoneHost(session, title, NoSheet, Unit) {}.use { host ->
        val ledger = checkNotNull(LedgerPlugin.attach(session, host))
        spokenScreen({ ledger.Screen(AppRoute(app), host) }) {
            fillEveryBlank(this@ledgerEntry, words)
            dispatch { sign() }
            check(gaps().isEmpty())
        }
    }
}

private fun SpokenScreen.fillEveryBlank(
    phone: ToolSession,
    words: List<String>,
) {
    val page = phone.pack.pages.first()
    val count = words.size
    val before = phone.state.committedInputs
    check(nodes().none { it.config.getOrNull(SemanticsActions.OnLongClick) != null })
    repeat(count) { index ->
        val gaps = gaps()
        check(gaps.size == count && gaps.map { it.description }.toSet().size == count)
        gaps[index].activate()
        val lists = nodes().mapNotNull { it.config.getOrNull(SemanticsProperties.CollectionInfo) }
        check(lists.any { it.rowCount == page.bank.distinct().size })
        val word = words[index]
        pick(word)
        phone.settle()
        val contents = gaps().map { it.description }
        check(word in contents[index]) { "Expected word '$word' in blank $index, got $contents" }
    }
    check(phone.state.committedInputs == before)
}

private fun SpokenScreen.gaps(): List<SemanticsNode> =
    nodes().filter {
        it.clickable && it.description.isNotBlank() &&
            it.config.getOrNull(SemanticsProperties.Selected) != null
    }

private fun pageFixture(source: EpisodePack): EpisodePack {
    val location =
        source.ops
            .takeWhile { it !is Op.Page }
            .filterIsInstance<Op.Enter>()
            .last()
    val ops = listOf(location, Op.Page(FIRST), Op.Ask(FIRST), Op.Lock("End", true))
    return EpisodePack(source.header, ops, source.interactions, source.pages).withHashes()
}

private object NoSheet : PhoneNavigator<AppRoute, SurfaceRequest> {
    override fun open(
        app: AppId,
        route: AppRoute,
    ): Unit = unexpected()

    override fun push(route: AppRoute): Unit = unexpected()

    override fun back(): Unit = unexpected()

    override fun home(): Unit = unexpected()

    override fun showSurface(request: SurfaceRequest): Unit = unexpected()

    private fun unexpected(): Nothing = error("A notebook entry does not navigate or open a sheet")
}

private const val FIRST = 0
