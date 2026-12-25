package studio.app

import kotlinx.collections.immutable.PersistentList
import kotlinx.coroutines.withContext
import studio.engine.save.AtomicStore
import studio.engine.session.CatalogItem
import studio.engine.session.CatalogLoader
import studio.engine.session.PackSource
import studio.kernel.Outcome
import studio.kernel.ProblemCode
import studio.kernel.TitleId
import studio.script.model.pack.TitlePack
import java.io.IOException
import kotlin.coroutines.CoroutineContext

internal class LibraryCatalog(
    private val packs: PackSource,
    private val stores: (TitleId) -> AtomicStore,
    private val io: CoroutineContext,
) {
    suspend fun load(): LibraryListing =
        withContext(io) {
            try {
                val readable = mutableMapOf<TitleId, Outcome.Ok<TitlePack>>()
                val unavailable = mutableMapOf<TitleId, ProblemCode>()
                for (id in packs.titles()) {
                    when (val result = readTitle(id)) {
                        is Outcome.Ok -> {
                            readable[id] = result
                        }

                        is Outcome.Err -> {
                            unavailable[id] =
                                result.problems.firstOrNull()?.code ?: ProblemCode.PACK_INVARIANT
                        }
                    }
                }
                val selection =
                    object : PackSource by packs {
                        override suspend fun titles(): List<TitleId> = readable.keys.toList()

                        override suspend fun title(id: TitleId): Outcome<TitlePack> = readable.getValue(id)
                    }
                LibraryListing(CatalogLoader(selection, stores, io).load(), unavailable)
            } catch (_: IOException) {
                LibraryListing(Outcome.Err(emptyList()), emptyMap())
            }
        }

    private suspend fun readTitle(id: TitleId): Outcome<TitlePack> =
        try {
            packs.title(id)
        } catch (_: IOException) {
            Outcome.Err(emptyList())
        }
}

internal data class LibraryListing(
    val entries: Outcome<PersistentList<CatalogItem>>,
    val unavailable: Map<TitleId, ProblemCode>,
)
