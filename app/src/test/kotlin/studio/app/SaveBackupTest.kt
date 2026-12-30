package studio.app

import android.app.Application
import android.content.Context
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import studio.engine.save.AtomicStore
import studio.kernel.TitleId
import studio.platform.seal.DoorKeys
import studio.script.model.seal.Door
import java.io.File
import kotlin.test.assertEquals

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Config.NEWEST_SDK], application = Application::class)
internal class SaveBackupTest {
    private val app: Context = RuntimeEnvironment.getApplication()
    private val sealed = requireNotNull(TitleId.of("sealed").getOrNull())

    private fun file(path: String) =
        File(app.filesDir, path).apply {
            requireNotNull(parentFile).mkdirs()
            writeText("{}")
        }

    private fun kept() = filesToKeep(app).map { it.relativeTo(app.filesDir.canonicalFile).path }.toSet()

    /** The door says: what happens here stays on this phone. */
    @Test
    fun theSaveOfASealedTitleNeverLeavesThePhone() {
        for (name in listOf("open", "sealed")) file("saves/$name/$SLOT")
        file("saves/open/${AtomicStore.BACKUP}")
        file("saves/No Title/$SLOT")
        file("settings.json")
        val open = setOf("saves/open/$SLOT", "settings.json")
        assertEquals(open + "saves/sealed/$SLOT", kept())
        val keys = DoorKeys(app)
        keys.keep(sealed, Door(FIRST, "7QF2M9XA", "ring"), ByteArray(KEY))
        assertEquals(open, kept())
        keys.forget(sealed)
        assertEquals(
            open + "saves/sealed/$SLOT",
            kept(),
            "a public build of the same title is a title like any other",
        )
    }

    private companion object {
        const val SLOT = AtomicStore.MAIN
        const val FIRST = 1
        const val KEY = 32
    }
}
