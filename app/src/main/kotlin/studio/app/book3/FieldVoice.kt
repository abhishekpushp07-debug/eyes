package studio.app.book3

import android.media.AudioAttributes
import android.media.MediaDataSource
import android.media.MediaPlayer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withContext
import studio.app.openVerifiedMedia
import studio.app.readPackBytes
import studio.kernel.AssetId
import studio.kernel.ContentHash
import kotlin.math.min

private const val VOICE_BYTES = 2_000_000
private const val END = -1

/** `TitleSound.lease`: who speaks gives the voice back by closing it, and hears when somebody else takes it. */
internal typealias VoiceLease = (silence: () -> Unit, volume: (Float) -> Unit) -> AutoCloseable?

/** The file of a call. Null for one that is missing, torn or not the one the title was signed with. */
internal suspend fun PlayingTitle.voice(call: AssetId): ByteArray? =
    withContext(tools.background) {
        val hash = title.assets[call.value]?.let { runCatching { ContentHash(it) }.getOrNull() }
        val file = hash?.let { tools.media?.packs?.openVerifiedMedia(title.manifest.id, call, it) }
        file?.getOrNull()?.readPackBytes(VOICE_BYTES)
    }

/** Says it once. Comes back when it is over, or at once where nothing may speak or the file is no sound. */
internal suspend fun speak(
    file: ByteArray,
    lease: VoiceLease,
) {
    val over = CompletableDeferred<Unit>()
    val player = MediaPlayer()
    var turn: AutoCloseable? = null
    try {
        player.setAudioAttributes(SPEECH)
        player.setOnCompletionListener { over.complete(Unit) }
        player.setOnErrorListener { _, _, _ -> over.complete(Unit) }
        player.setOnPreparedListener {
            turn = lease({ over.complete(Unit) }) { player.setVolume(it, it) }
            if (turn == null) over.complete(Unit) else player.start()
        }
        player.setDataSource(Held(file))
        player.prepareAsync()
        over.await()
    } finally {
        player.release()
        turn?.close()
    }
}

private val SPEECH =
    AudioAttributes
        .Builder()
        .setUsage(AudioAttributes.USAGE_GAME)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

private class Held(
    private val file: ByteArray,
) : MediaDataSource() {
    override fun getSize(): Long = file.size.toLong()

    override fun readAt(
        position: Long,
        buffer: ByteArray,
        offset: Int,
        size: Int,
    ): Int {
        if (position >= file.size) return END
        val from = position.toInt()
        val count = min(size, file.size - from)
        file.copyInto(buffer, offset, from, from + count)
        return count
    }

    override fun close(): Unit = Unit
}
