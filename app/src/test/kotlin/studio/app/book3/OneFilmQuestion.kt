package studio.app.book3

import studio.engine.session.PackSource
import studio.engine.world.EpisodeKey
import studio.kernel.ContactId
import studio.kernel.TitleId
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.pack.TitlePack

/**
 * The title `p54` with only one of its six questions. Whatever came before that one stands where it stood, for the
 * films, the wall and the questions are counted by their place in the evening. A test may put something [around] it.
 */
internal abstract class OneFilmQuestion(
    private val question: Int,
) : FilmApp() {
    protected open fun around(ask: Op): List<Op> = listOf(ask)

    protected open fun title(title: TitlePack): TitlePack = title

    override fun source(): PackSource {
        val packs = super.source()
        return object : PackSource by packs {
            override suspend fun title(id: TitleId) =
                packs.title(id).map { if (id == FILMS) this@OneFilmQuestion.title(it) else it }

            override suspend fun episode(key: EpisodeKey) =
                packs.episode(key).map { if (key.title == FILMS) it.asksOnce() else it }
        }
    }

    private fun EpisodePack.asksOnce(): EpisodePack {
        val at = ops.indexOfFirst { it is Op.Ask && it.interaction == question }
        val before = ops.take(at).map { if (it is Op.Ask) Op.Say(BRAE, Body.Text("Look at it.")) else it }
        val asked = around(ops[at])
        val artifact = "$CHOICE${at + asked.indexOf(ops[at])}" to checkNotNull(direction["$CHOICE$at"])
        val earlier = { name: String -> (name.substringAfterLast('.').toIntOrNull() ?: START) < at }
        val told = direction.filterKeys { !it.startsWith(CHOICE) && earlier(it) }
        return EpisodePack(
            header,
            before + asked + ops.last(),
            interactions,
            pages,
            pins,
            places,
            assets,
            told + artifact,
            infoPages,
            tables = tables,
        )
    }

    protected companion object {
        val FILMS = TitleId("p54")
        val BRAE = ContactId("brae")
        private const val CHOICE = "choice."
        private const val START = 0
    }
}
