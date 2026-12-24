package studio.apps.evidence.drop

import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import studio.apps.evidence.GrantAnnouncements
import studio.engine.world.Item
import studio.kernel.Lexicon
import studio.kernel.PinId
import studio.script.model.LexKeys

private const val FIRST = 0
private const val UNANNOUNCED = 0L
private const val ANNOUNCEMENT_MS = 2_500L
private const val SEPARATION_MS = 200L

/** Give consecutive grants separate live-region changes. Never replay the old count on a restored screen. */
@Stable
internal class GrantSpeech(
    private val manager: AccessibilityManager?,
    private val lexicon: Lexicon,
    private val revealed: (Item.PinDrop) -> Boolean,
) {
    private class Notice(
        val row: Item.PinDrop,
        val text: String,
    )

    private val events = GrantAnnouncements(UNANNOUNCED)
    private val pending = mutableStateListOf<Notice>()

    fun revokeMissing(held: Set<PinId>) {
        if (pending.isNotEmpty()) pending.removeAll { it.row.pin !in held }
    }

    fun accept(
        row: Item.PinDrop,
        resolve: (PinId) -> String,
    ) {
        if (manager?.isEnabled != true || !revealed(row)) return
        events.announce(
            row.seq.toLong(),
            resolve(row.pin),
            { lexicon.text(LexKeys.EVIDENCE_SAVED, "title" to it) },
            { pending += Notice(row, it) },
        )
    }

    @Composable
    fun announce(content: @Composable (String?) -> Unit) {
        val next = pending.firstOrNull()
        val current = next?.takeIf { manager?.isEnabled == true && revealed(it.row) }
        var quiet by remember(next) { mutableStateOf(false) }
        if (next != null) {
            LaunchedEffect(next, current) {
                if (current != null) {
                    delay(ANNOUNCEMENT_MS)
                    // A blank interval lets two consecutive identical titles trigger separate events.
                    quiet = true
                    delay(SEPARATION_MS)
                }
                if (pending.firstOrNull() === next) pending.removeAt(FIRST)
            }
        }
        content(if (quiet) null else current?.text)
    }
}
