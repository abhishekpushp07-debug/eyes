package studio.apps.chat.timeline

import android.content.Context
import androidx.emoji2.text.DefaultEmojiCompatConfig
import androidx.emoji2.text.EmojiCompat
import java.util.concurrent.Executor

/** Keep only the process context. Provider discovery starts on the supplied worker after first use. */
internal fun emojiLoader(
    context: Context,
    worker: Executor,
): Emoji {
    val app = context.applicationContext
    return Emoji(worker) { DownloadableEmoji.install(app) }
}

private object DownloadableEmoji {
    @Synchronized
    fun install(app: Context) {
        if (EmojiCompat.isConfigured()) return
        val config = DefaultEmojiCompatConfig.create(app) ?: return
        config.setMetadataLoadStrategy(EmojiCompat.LOAD_STRATEGY_MANUAL)
        EmojiCompat.init(config).load()
    }
}
