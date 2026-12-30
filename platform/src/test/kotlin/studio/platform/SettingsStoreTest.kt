package studio.platform

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import studio.engine.director.Pace
import studio.engine.director.TimePolicy
import studio.engine.session.FileSpace
import studio.kernel.TitleId
import studio.testkit.Fixtures
import kotlin.coroutines.ContinuationInterceptor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

internal class SettingsStoreTest {
    @Test
    fun defaultsPersistAndCorruptFilesAreRewritten() =
        runTest {
            val files = PrivateFiles()
            val io = checkNotNull(coroutineContext[ContinuationInterceptor])
            val store = SettingsStore.open(files, io)
            assertEquals(Settings(), store.state.value)
            val defaults = checkNotNull(files.read(MAIN))
            val expected =
                Settings(
                    pace = Pace.FAST,
                    autoSend = true,
                    haptics = false,
                    interfaceVolume = QUIET,
                    voiceVolume = QUIET,
                    ambienceVolume = QUIET,
                    reduceMotion = true,
                    textSizeStep = STEP,
                    quality = Quality.LOW,
                    objects3d = false,
                    soundWords = true,
                    knowsPull = true,
                    knowsFaders = true,
                    knowsHead = true,
                    lastTitle = TitleId("mini"),
                    timePolicy = TimePolicy.Extended,
                    countdownsMet = setOf(TitleId("mini"), TitleId("p64")),
                )
            assertTrue(store.update { expected })
            assertEquals(expected, store.state.value)
            assertEquals(expected, SettingsStore.open(files, io).state.value)
            files.writeTemp(MAIN, "broken".encodeToByteArray())
            assertEquals(Settings(), SettingsStore.open(files, io).state.value)
            assertTrue(defaults.contentEquals(files.read(MAIN)))
        }

    @Test
    fun settingsSavedBefore3dKeepTheirValuesAndDefaultToObjectsOn() {
        val previous = Settings(haptics = false, reduceMotion = true)
        val knows = setOf("knowsPull", "knowsFaders", "knowsHead")
        val since = setOf("objects3d", "soundEnabled", "lightHaptics", "soundWords") + knows
        assertEquals(
            previous,
            JsonObject(previous.json() - since).settings(),
        )
    }

    /** A file as this version writes it. Whoever has switched the clocks off never gets them back by an update. */
    @Test
    fun aChoiceOfClocksOnceWrittenStaysReadable() {
        val chosen =
            Settings(
                pace = Pace.FAST,
                timePolicy = TimePolicy.Untimed,
                countdownsMet = setOf(TitleId("mini"), TitleId("p64")),
            )
        val written = Fixtures.read("platform/src/test/fixtures/settings-with-clocks.json")
        assertEquals(chosen, Json.parseToJsonElement(written).jsonObject.settings())
        assertEquals(written.trim(), chosen.json().toString())
    }

    @Test
    fun aMalformedBooleanStartsFreshAndReplacesTheCorruptFile() =
        runTest {
            val files = PrivateFiles()
            val io = checkNotNull(coroutineContext[ContinuationInterceptor])
            val store = SettingsStore.open(files, io)
            val defaults = checkNotNull(files.read(MAIN))
            val chosen =
                store.state.value
                    .copy(quality = Quality.HIGH, soundWords = false)
                    .json()
            val saved = chosen.toString()
            val flags =
                listOf(
                    "autoSend",
                    "haptics",
                    "reduceMotion",
                    "soundEnabled",
                    "lightHaptics",
                    "objects3d",
                    "soundWords",
                    "knowsPull",
                    "knowsFaders",
                    "knowsHead",
                )
            for (flag in flags) {
                val before = chosen.getValue(flag).toString()
                val damage = saved.replace("\"$flag\":$before", "\"$flag\":\"trux\"")
                assertTrue(damage != saved)
                files.writeTemp(MAIN, damage.encodeToByteArray())
                assertEquals(Settings(), SettingsStore.open(files, io).state.value)
                assertTrue(defaults.contentEquals(files.read(MAIN)))
            }
        }

    @Test
    fun aFailedWriteCannotPublishOrLosePreferences() =
        runTest {
            val files = PrivateFiles()
            val io = checkNotNull(coroutineContext[ContinuationInterceptor])
            val store = SettingsStore.open(files, io)
            assertTrue(store.update { it.copy(haptics = false) })
            val previous = store.state.value
            files.rejectRename = true
            assertFalse(store.update { it.copy(reduceMotion = true) })
            assertEquals(previous, store.state.value)
            files.rejectRename = false
            assertEquals(previous, SettingsStore.open(files, io).state.value)
        }

    private class PrivateFiles : FileSpace {
        private val data = mutableMapOf<String, ByteArray>()
        var rejectRename = false

        override fun read(name: String): ByteArray? = data[name]?.copyOf()

        override fun writeTemp(
            name: String,
            bytes: ByteArray,
        ) {
            data[name] = bytes.copyOf()
        }

        override fun sync(name: String) {
            check(data.containsKey(name))
        }

        override fun rename(
            from: String,
            to: String,
        ): Boolean {
            if (rejectRename && to == MAIN) return false
            data[to] = data.remove(from) ?: return false
            return true
        }

        override fun delete(name: String) {
            data.remove(name)
        }

        override fun list(): PersistentList<String> = data.keys.toPersistentList()
    }

    private companion object {
        const val MAIN = "settings.json"
        const val STEP = 2
        const val QUIET = 0.25f
    }
}
