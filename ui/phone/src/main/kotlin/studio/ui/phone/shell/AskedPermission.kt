package studio.ui.phone.shell

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.InteractionView
import studio.engine.world.Item
import studio.script.model.ir.SysEvent
import studio.ui.kit.Studio
import studio.ui.kit.components.SecondaryButton
import studio.ui.kit.components.Text
import studio.ui.phone.notify.AppNotices

private const val CORNER_DP = 22
private const val SHARE = 1f
private const val FIRST = 1

/**
 * An app wants more than it has. [wants] is what it says itself, [question] is what the story asks about it. What it
 * showed just before is [shown] with it: that is what the request is about, and the dialog covers the page it is on.
 */
@Immutable
internal data class AskedPermission(
    val app: String,
    val wants: String,
    val question: String,
    val answers: PersistentList<String>,
    val shown: PersistentList<String> = persistentListOf(),
)

/** What the app had said right before it asked, line by line. */
internal fun List<Item>.wordsBefore(
    request: Int,
    app: String,
): PersistentList<String> {
    val event = (getOrNull(request.dec()) as? Item.Pill)?.event
    val text = event?.fields?.get("text").takeIf { event?.kind == "app.notice" && event.fields["app"] == app }
    return text?.let(AppNotices::lines).orEmpty().toPersistentList()
}

/** Null for a request without the words of the app: then it is an ordinary question. */
internal fun InteractionView.permission(
    request: SysEvent?,
    app: String,
    shown: PersistentList<String> = persistentListOf(),
): AskedPermission? {
    val wants = request?.fields?.get("perms")?.takeIf(String::isNotBlank) ?: return null
    return AskedPermission(
        app,
        wants.replaceFirstChar(Char::uppercaseChar),
        prompt,
        options
            .map {
                it.label
            }.toPersistentList(),
        shown,
    )
}

/** The words of the app come first and are the clearer ones. It is read out in one go. */
private fun AskedPermission.body(quiet: SpanStyle): AnnotatedString =
    buildAnnotatedString {
        append(wants)
        if (shown.isNotEmpty()) {
            append("\n\n")
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(shown.first()) }
            for (line in shown.drop(FIRST)) append("\n" + line)
        }
        if (question.isNotBlank()) withStyle(quiet) { append("\n\n" + question) }
    }

/** The app's words may be long and scroll. The answers stand below them and stay in sight. */
@Composable
internal fun askedPermission(
    asked: AskedPermission,
    choose: (Int) -> Unit,
    icon: @Composable () -> Unit,
) {
    val size = Studio.dimens
    val colors = Studio.colors
    Column(
        Modifier
            .fillMaxWidth()
            .semantics { paneTitle = asked.app }
            .background(colors.surface1, RoundedCornerShape(CORNER_DP.dp))
            .padding(size.space16),
        verticalArrangement = Arrangement.spacedBy(size.space16),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(size.space8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            icon()
            Text(asked.app, Modifier.semantics { heading() }, style = Studio.type.header)
        }
        val quiet = SpanStyle(colors.onSurfaceMedium)
        BasicText(
            remember(asked, quiet) { asked.body(quiet) },
            Modifier.weight(SHARE, fill = false).verticalScroll(rememberScrollState()),
            Studio.type.body.copy(color = colors.onSurfaceHigh),
        )
        answers(asked.answers, choose)
    }
}

/** Each has the whole width and the height of the longest, so that none looks like the one to take. */
@Composable
private fun answers(
    labels: PersistentList<String>,
    choose: (Int) -> Unit,
) {
    Column(Modifier.height(IntrinsicSize.Min), Arrangement.spacedBy(Studio.dimens.space8)) {
        labels.forEachIndexed { index, label ->
            SecondaryButton(label, { choose(index) }, Modifier.fillMaxWidth().weight(SHARE))
        }
    }
}
