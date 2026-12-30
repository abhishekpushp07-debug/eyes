package studio.script.cli.round

import studio.panel.round.StandIn
import kotlin.test.Test
import kotlin.test.assertEquals

@Suppress("MagicNumber") // Episodes count from one.
class RoundStandInsTest {
    private val names = setOf("wall", "lobby", "attic", "return-slip", "cellar")

    /**
     * The practice title. Its wallpaper is a stand-in that somebody sends as a photo in the second episode, and two
     * pictures of bindings have no file: `return-slip` in the first episode, `cellar` in the second. The view out of a
     * place is called `lobby` like a photo that has no file either.
     */
    private fun standIns(through: String): List<StandIn> {
        val round = PracticeRound()
        round.picture("box-back", "wall")
        round.picture("box-front", "attic")
        round.picture("box-front", "lobby", folder = "place")
        round.change("title.toml", "[phone]", "[phone]\nwallpaper = \"wall\"")
        round.photos("e1", "23:50 Nell", "lobby")
        round.photos("e2", "00:05 Nell", "wall", "attic")
        round.bind("e2", "pin(P04)", "cellar")
        return RoundTitle.of(round.title, through).met.standIns()
    }

    @Test
    fun theBuildSaysWhereAThingBelongs() {
        val all = standIns("s1/e01").filter { it.asset in names }
        val places = mapOf("wall" to 0, "lobby" to 1, "return-slip" to 1, "attic" to 2, "cellar" to 2)
        assertEquals(places, all.associate { it.asset to it.episode })
        assertEquals(
            setOf("wall", "attic"),
            all
                .filter {
                    it.digest != null
                }.map { it.asset }
                .toSet(),
            "nobody says yes to another file",
        )
    }
}
