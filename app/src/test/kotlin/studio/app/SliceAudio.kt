package studio.app

import android.content.res.AssetFileDescriptor
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowSoundPool

/** Bridge asset descriptors to Robolectric's tracked output and complete the real reads asynchronously. */
@Implements(SoundPool::class)
internal class SliceAudio : ShadowSoundPool() {
    private val samples = mutableListOf<String>()

    @Implementation
    override fun setOnLoadCompleteListener(value: SoundPool.OnLoadCompleteListener?) {
        if (value != null) open.add(this)
        super.setOnLoadCompleteListener(value)
    }

    @Implementation
    fun load(
        asset: AssetFileDescriptor,
        priority: Int,
    ): Int {
        check(asset.length > NONE)
        val name = "cue-${samples.size}"
        samples.add(name)
        val id = super.load(name, priority)
        Handler(Looper.getMainLooper()).post { notifyPathLoaded(name, true) }
        return id
    }

    @Implementation
    fun release() {
        if (samples.any(::wasPathPlayed)) heard = true
        check(open.remove(this))
    }

    companion object {
        private const val NONE = 0
        private val open = mutableSetOf<SliceAudio>()
        private var heard = false

        fun verifyClosed() {
            check(heard && open.isEmpty()) { "Sound output was silent or not released" }
            heard = false
        }
    }
}
