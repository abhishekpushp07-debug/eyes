package studio.app

import android.os.Build
import android.os.Trace
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import studio.engine.session.catalog
import studio.kernel.Outcome
import studio.kernel.TitleId
import studio.script.model.CatalogEntry
import studio.script.model.ir.EpisodePack
import studio.script.model.pack.TitlePack

internal class StartupData(
    val catalog: Outcome<List<CatalogEntry>>,
    val restored: TitleId?,
)

internal class Startup(
    private val graph: AppGraph,
) {
    suspend fun load(restored: TitleId?): StartupData =
        withContext(graph.dispatchers.io) {
            coroutineScope {
                val catalog = async { stage("catalog") { graph.packs.catalog() } }
                val reader =
                    async {
                        traced("serializers") {
                            TitlePack.serializer()
                            EpisodePack.serializer()
                        }
                    }
                reader.await()
                val entries = catalog.await()
                StartupData(entries, restored?.takeIf { id -> entries.getOrNull()?.any { it.id == id } == true })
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
