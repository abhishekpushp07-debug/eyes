package studio.apps.chat

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import studio.engine.session.SessionState
import studio.kernel.StoryClock
import studio.script.model.ir.OpContext
import studio.script.model.ir.Presentation
import studio.script.model.ir.Target
import studio.ui.kit.icons.Icons
import studio.ui.phone.plugin.AppPlugin
import studio.ui.phone.plugin.AppPluginHost
import studio.ui.phone.plugin.AppRoute
import studio.ui.phone.plugin.SurfaceHost
import studio.ui.phone.plugin.SurfacePlugin
import studio.ui.phone.plugin.SurfaceRequest

/** Mirror the four installed placeholders. App notices can interrupt a conversation. */
internal val exchangeApps =
    listOf(
        ExchangeApp("files") { Icons.Folder },
        ExchangeApp("ledger") { Icons.File },
        ExchangeApp("evidence") { Icons.Pin },
        ExchangeApp("recorder") { Icons.Mic },
    )

internal class ExchangeApp(
    override val kind: String,
    private val icon: () -> ImageVector,
) : AppPlugin {
    override val labelKey = "app.$kind"
    override val defaultIcon: ImageVector get() = icon()

    @Composable
    @Suppress("ktlint:standard:function-naming")
    override fun Screen(
        route: AppRoute,
        host: AppPluginHost,
    ) {
        BasicText(kind)
    }

    override fun badge(state: SessionState): Int =
        state.director.notices.count { (it.context as? OpContext.InApp)?.id?.value == kind }
}

/** No solution data in this placeholder. A bound tool accepts a time typed on ten keys. */
internal object ExchangeSheet : SurfacePlugin {
    override val kind = "card"
    const val CONFIRM = "Confirm time"
    private const val DIGITS = 4
    private const val HALF = 2
    private const val FIRST = 0
    private const val LAST = 9
    private const val KEYS = 5
    private const val PAD = 10

    @Composable
    @Suppress("ktlint:standard:function-naming")
    override fun Surface(
        request: SurfaceRequest,
        host: SurfaceHost<Target>,
    ) {
        Column {
            if (request.interaction.present == Presentation.TOOL) clock(host)
            request.interaction.options.forEach { option ->
                BasicText(option.label, Modifier.clickable(enabled = !option.tried) { host.choose(option.index) })
            }
        }
    }

    @Composable
    private fun clock(host: SurfaceHost<Target>) {
        var typed by remember(host) { mutableStateOf("") }
        val text = typed.take(HALF) + ":" + typed.drop(HALF)
        val value = StoryClock.parse(text).getOrNull()?.takeIf { typed.length == DIGITS }
        BasicText(text)
        for (group in (FIRST..LAST).chunked(KEYS)) {
            Row {
                for (digit in group) {
                    val key = Modifier.clickable { typed = (typed + digit).takeLast(DIGITS) }.padding(PAD.dp)
                    BasicText(digit.toString(), key)
                }
            }
        }
        val confirm =
            Modifier.clickable(enabled = value != null) {
                if (value != null) host.submit(Target.Time(value, value))
            }
        BasicText(CONFIRM, confirm)
    }
}

internal fun ExchangePlan.openTool(
    driver: SemanticDriver,
    current: SessionState,
) {
    val kind = checkNotNull(current.interaction).tool.orEmpty()
    val label =
        title.manifest.vocab.tools.entries
            .firstOrNull { it.value == kind }
            ?.key ?: kind
    driver.tap(label)
}

internal fun ExchangePlan.enterTime(
    view: ComposeView,
    driver: SemanticDriver,
    current: SessionState,
    clock: Target.Time,
) {
    openTool(driver, current)
    view.layoutChat()
    val digits = clock.from.format().filter(Char::isDigit)
    digits.forEach { driver.tap(it.toString()) }
    driver.tap(ExchangeSheet.CONFIRM)
}
