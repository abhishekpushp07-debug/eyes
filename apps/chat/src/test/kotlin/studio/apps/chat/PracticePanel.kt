package studio.apps.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import studio.engine.director.DirectorMode
import studio.engine.query.selectors
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest

/** Temporary sheets for later-phase actions. All options come from published projections. */
internal class PracticePanel(
    private val session: TitleSession,
    private val title: TitlePack,
    private val pack: EpisodePack,
    private val page: PracticePage,
) : SurfacePlugin {
    override val kind = ExchangeSheet.kind

    @Composable
    fun supplementalActions() {
        val state by session.state.collectAsState()
        if (state.director.mode != DirectorMode.IDLE || state.director.locked) return
        val view = state.view
        val prompt = state.interaction
        Column(Modifier.background(Color.White)) {
            view.offers.keys.forEach { offered ->
                val label = pack.pins.single { it.id == offered }.title
                button(keepLabel(label)) { session.intent(Intent.Play(Input.PinIt(offered))) }
            }
            if (prompt?.present == Presentation.ACTION) {
                prompt.actTargets.filterIsInstance<Target.Thread>().forEach { target ->
                    val label =
                        title.cast.threads
                            .single { it.id == target.id }
                            .title
                    button(visitLabel(label)) { session.intent(Intent.Play(Input.Submit(prompt.index, target))) }
                }
            }
            if (view.revealed == page.revealed && prompt == null && state.director.ready == null) {
                pageBank()
            }
        }
    }

    @Composable
    private fun pageBank() {
        var filled by remember { mutableStateOf(emptyList<Int>()) }
        page.bank.forEachIndexed { index, word ->
            button(bankLabel(index, word)) {
                if (filled.size < page.blanks) filled = filled + index
            }
        }
        if (filled.size == page.blanks) {
            button(FILL) { session.intent(Intent.Play(Input.Fill(page.index, filled))) }
        }
    }

    @Composable
    @Suppress("ktlint:standard:function-naming")
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        val prompt = request.interaction
        when {
            prompt.present == Presentation.PROOF -> {
                val grants by remember { session.selectors.pins }.collectAsState(initial = null)
                Column {
                    pack.pins.filter { it.id in grants?.held.orEmpty() }.forEach { pin ->
                        button(pin.title) { host.submit(Target.Pin(pin.id)) }
                    }
                }
            }

            prompt.tool == "compare" -> {
                comparison(host)
            }

            prompt.tool == "search" -> {
                search(host)
            }

            else -> {
                ExchangeSheet.Surface(request, host)
            }
        }
    }

    @Composable
    private fun comparison(host: SurfaceHost<Target>) {
        val available = session.state.value.view
        Column {
            for ((target, label) in visibleRegions(available, title, pack)) {
                button(label) { host.submit(target) }
            }
        }
    }

    @Composable
    private fun search(host: SurfaceHost<Target>) {
        val rows = searchRows(session.state.value.view, title)
        var offset by remember(host) { mutableStateOf(FIRST) }
        Column {
            rows.drop(offset).take(ROWS).forEach { result ->
                button(result.second) { host.submit(result.first) }
            }
            if (offset + ROWS < rows.size) button(MORE) { offset += ROWS }
        }
    }

    @Composable
    private fun button(
        label: String,
        action: () -> Unit,
    ) {
        BasicText(label, Modifier.clickable(onClick = action).padding(SPACE.dp), maxLines = LINES)
    }

    companion object {
        const val FILL = "Submit page"
        const val MORE = "Earlier messages"
        const val ROWS = 8
        private const val FIRST = 0
        private const val SPACE = 6
        private const val LINES = 2

        fun visitLabel(title: String) = "Visit $title"

        fun keepLabel(title: String) = "Keep $title"

        fun bankLabel(
            index: Int,
            word: String,
        ) = "Bank $index $word"
    }
}
