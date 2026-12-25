package studio.app

import android.os.Build
import android.os.Trace
import kotlinx.collections.immutable.PersistentList
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import studio.engine.save.SaveFile
import studio.engine.session.CatalogItem
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.TitleId
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack
import java.io.IOException

internal class StartupData(
    val catalog: Outcome<PersistentList<CatalogItem>>,
    val restored: TitleId?,
    val unavailable: Map<TitleId, ProblemCode> = emptyMap(),
)

internal class Startup(
    private val graph: AppGraph,
) {
    suspend fun load(restored: TitleId?): StartupData =
        withContext(graph.dispatchers.io) {
            coroutineScope {
                val settings = async { stage("settings") { graph.loadSettings() } }
                val catalog = async { stage("catalog") { graph.catalog.load() } }
                val reader =
                    async {
                        traced("serializers") {
                            TitlePack.serializer()
                            EpisodePack.serializer()
                            SaveFile.serializer()
                        }
                    }
                val slot = async { restored?.let { traced("slot") { preload(it) } } }
                reader.await()
                settings.await()
                slot.await()
                val listing = catalog.await()
                val installed =
                    restored?.takeIf { id ->
                        listing.entries.getOrNull()?.any { it.entry.id == id } == true || id in listing.unavailable
                    }
                StartupData(listing.entries, installed, listing.unavailable)
            }
        }

    private fun preload(id: TitleId) {
        try {
            val store = graph.store(id)
            if (store.exists()) store.load()
        } catch (_: IOException) {
            // Loader rechecks the slot at the ownership boundary and returns the typed error.
            return
        }
    }
}

internal inline fun <T> traced(
    name: String,
    action: () -> T,
): T {
    Trace.beginSection("studio.startup.$name")
    return try {
        action()
    } finally {
        Trace.endSection()
    }
}

/** Coroutine work may resume on another worker. Synchronous sections must stay on one thread. */
private suspend fun <T> stage(
    name: String,
    action: suspend () -> T,
): T {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return action()
    val label = "studio.startup.$name"
    val cookie = System.identityHashCode(action)
    Trace.beginAsyncSection(label, cookie)
    return try {
        action()
    } finally {
        Trace.endAsyncSection(label, cookie)
    }
}
