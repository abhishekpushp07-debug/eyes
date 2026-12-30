package studio.engine.query

import kotlinx.serialization.json.JsonObject
import studio.engine.HandOverStory
import studio.engine.HandOverStory.Companion.ASH
import studio.engine.HandOverStory.Companion.KIT
import studio.engine.vm.Input
import studio.kernel.ContactId
import studio.kernel.FlagId
import studio.kernel.StoryClock
import studio.kernel.StoryDate
import studio.kernel.StoryInstant
import studio.script.model.ir.ChoiceResult
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OptionDef
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.story.DeviceName
import studio.script.model.story.DeviceNames
import studio.script.model.story.WatchRule
import studio.script.model.story.WatchWay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The names of the page of devices, as they stand in a pack. */
internal fun deviceNames(names: Map<String, DeviceName>): Map<String, JsonObject> =
    mapOf(DeviceNames.TABLE.name to DeviceNames.TABLE.encode(DeviceNames(names)))

// The numbers are items, ops and minutes of the small stories written beside them.
@Suppress("MagicNumber")
internal class WatchDevicesTest {
    private val noon = StoryInstant(StoryDate(2020, 3, 2), StoryClock(720))
    private val words =
        deviceNames(
            mapOf(
                "laptop" to DeviceName("Lamp desk", "Harbour"),
                "tablet" to DeviceName("Old tablet", "Kitchen"),
                "torch" to DeviceName("Night Light"),
            ),
        )
    private val laptop = rule("laptop", through = PLAYER, given = "-CUT")
    private val tablet = own("tablet", given = "-OFF")

    /** A second device of the player: it reads nothing that he does not, and somebody holds it. */
    private fun own(
        id: String,
        given: String? = null,
        from: Int = -1,
        by: ContactId = ONA,
    ) = WatchRule(id, by, PLAYER, emptyList(), WatchWay.LINKED, from, given = given?.let(::flags))

    private fun story(
        rules: List<WatchRule>,
        vararg ops: Op,
        resolve: Resolution = Resolution.COMMIT,
    ): WatchStory {
        val ask = question("CUT" to emptyList(), "OFF" to emptyList(), "KEEP" to emptyList(), resolve = resolve)
        return WatchStory(rules, listOf(inThread(ONA_CHAT)) + ops, listOf(ask), direction = words)
    }

    @Test
    fun hisOwnDeviceAndAnyOtherAreRowsOfOneKind() {
        val rows = story(listOf(laptop, tablet), say(ONA, at = noon), Op.Ask(0)).at().devices()
        assertEquals(
            listOf(
                Watch.Device("Lamp desk", "Harbour", noon, app = false, open = true, answer = 0),
                Watch.Device("Old tablet", "Kitchen", noon, app = false, open = true, answer = 1),
            ),
            rows,
        )
    }

    @Test
    fun aRowThatWasShutStaysWithItsLastMinute() {
        val story = story(listOf(laptop, tablet), say(ONA, at = noon), Op.Ask(0), say(ONA, at = noon + 9L))
        story.play(Input.Choose(0, 0))
        val (cut, kept) = story.at().devices()
        assertEquals(Watch.Device("Lamp desk", "Harbour", noon, app = false, open = false, answer = null), cut)
        assertEquals(Watch.Device("Old tablet", "Kitchen", noon + 9L, app = false, open = true, answer = null), kept)
        assertEquals(story.at().devices(), story.replayed().at().devices())
        assertEquals(
            emptyList(),
            WatchStory(listOf(laptop), listOf(say(ONA)), carried = setOf(FlagId("CUT"))).at().devices(),
        )
    }

    /** Whoever holds it wrote to the group on the other phone at nine past noon. On this one she was last there at noon. */
    @Test
    fun theLastMinuteOfADeviceIsThatOfThePhoneInHand() {
        val hour = HandOverStory()
        val away = listOf(hour.handOver(KIT, noon + 9L), inThread(CLUB), say(ONA, at = noon + 9L))
        val ops = listOf(inThread(ONA_CHAT), say(ONA, at = noon)) + away + hour.handOver(ASH, noon + 1L)
        val story = WatchStory(listOf(own("tablet")), ops, direction = words, elsewhere = listOf(CLUB))
        assertEquals(listOf(noon), story.at().devices().map { it.active })
        assertEquals(listOf(noon + 9L), story.at(story.world.seq.dec()).devices().map { it.active })
    }

    /** Somebody reads along on the account of the second phone. The page of the first one does not say so. */
    @Test
    fun aDeviceOnTheAccountOfAnotherPhoneIsNotOnThisPage() {
        val there = rule("laptop", through = PLAYER, threads = listOf(TOVE_CHAT))
        val ops = listOf(inThread(ONA_CHAT), say(ONA), HandOverStory().handOver(KIT, null))
        val story = WatchStory(listOf(own("tablet"), there), ops, direction = words, elsewhere = listOf(TOVE_CHAT))
        assertEquals(listOf("Old tablet"), story.at(1).devices().map { it.name })
        assertEquals(
            setOf("Old tablet", "Lamp desk"),
            story
                .at()
                .devices()
                .map { it.name }
                .toSet(),
        )
    }

    @Test
    fun rowsStandInTheOrderInWhichTheyWereOpened() {
        val torch = rule("torch", through = PLAYER, way = WatchWay.GRANTED, from = 2)
        val story = story(listOf(torch, own("tablet", from = 1), laptop), say(ONA, at = noon), say(ONA, at = noon + 1L))
        assertEquals(listOf("Lamp desk", "Old tablet", "Night Light"), story.at().devices().map { it.name })
        assertEquals(listOf(false, false, true), story.at().devices().map { it.app })
        assertEquals(
            listOf(1, 2, 3),
            (0..2).map { story.at(it).devices().size },
            "none before its item is on the screen",
        )
    }

    @Test
    fun whatThePlayerCannotReachIsNotOnHisPage() {
        val hers = rule("laptop")
        val hand = rule("tablet", through = PLAYER, way = WatchWay.IN_HAND)
        assertEquals(emptyList(), story(listOf(hers, hand), say(ONA)).at().devices())
    }

    @Test
    fun aNumberStandsOnlyWhileTheStoryAsksAndOnlyWhereAnAnswerIsLeft() {
        val unasked = story(listOf(laptop), say(ONA)).at().devices()
        assertEquals(listOf(null), unasked.map { it.answer })
        val late = story(listOf(laptop, tablet), Op.Ask(0), say(ONA), say(PLAYER), resolve = Resolution.OPTIONAL)
        assertEquals(listOf(0, 1), late.at().devices().map { it.answer })
        val locked = late.at { it.copy(locked = true) }
        assertEquals(listOf(null, null), locked.devices().map { it.answer })
        assertEquals(
            listOf(null, null),
            late
                .play(Input.Choose(0, 0))
                .at()
                .devices()
                .map { it.answer },
        )
    }

    @Test
    fun eachNumberShutsItsOwnRowAndNoOther() {
        fun numbers(
            rules: List<WatchRule>,
            vararg options: OptionDef,
            carried: Set<FlagId> = emptySet(),
        ): WatchStory {
            val ask = InteractionDef(Presentation.CARD, null, Resolution.RETRY, "Which?", null, options.toList())
            return WatchStory(rules, listOf(inThread(ONA_CHAT), Op.Ask(0)), listOf(ask), carried, words)
        }
        val shut = { id: String -> pill("watch.closed", "rule" to id) }
        val opened = pill("watch.opened", "rule" to "laptop")
        val plain = listOf(rule("laptop", through = PLAYER), own("tablet"))
        val byLine = numbers(plain, OptionDef("Keep"), OptionDef("Out", outcome = listOf(shut("tablet"))))
        assertEquals(listOf(null, 1), byLine.at().devices().map { it.answer })
        val opens =
            numbers(
                listOf(own("tablet", "LENT")),
                OptionDef("Lend", flags = listOf(FlagId("LENT"))),
                carried = setOf(FlagId("LENT")),
            )
        assertEquals(listOf(null), opens.at().devices().map { it.answer }, "what holds it open does not shut it")
        val again = OptionDef("Try", result = ChoiceResult.WRONG, outcome = listOf(shut("laptop"), opened))
        val twice = numbers(plain, again, OptionDef("Out", outcome = listOf(shut("laptop"))))
        assertEquals(listOf(0, null), twice.at().devices().map { it.answer })
        assertEquals(
            listOf(1, null),
            twice
                .play(Input.Choose(0, 0))
                .at()
                .devices()
                .map { it.answer },
            "tried and gone",
        )
    }

    /** Law 3: an answer without a place on the page would be out of reach. */
    @Test
    fun thePageTakesTheQuestionOnlyWhenItCanTakeEveryAnswer() {
        val out = OptionDef("Out", flags = listOf(FlagId("OFF")))
        val cut = OptionDef("Cut", flags = listOf(FlagId("CUT")))
        val both = OptionDef("All", flags = cut.flags + out.flags)
        val keep = OptionDef("Keep")

        fun takes(
            vararg options: OptionDef,
            rules: List<WatchRule> = listOf(laptop, tablet),
            names: Map<String, JsonObject> = words,
        ): Boolean {
            val ask = InteractionDef(Presentation.TOOL, "devices", Resolution.COMMIT, "Which?", null, options.toList())
            val story = WatchStory(rules, listOf(inThread(ONA_CHAT), Op.Ask(0)), listOf(ask), direction = names)
            return story.at().answeredByDevices()
        }
        assertTrue(takes(cut, out, keep))
        assertTrue(takes(out), "Back is enough to leave it")
        assertFalse(takes(keep, OptionDef("Ask her")), "nothing to shut")
        assertFalse(takes(out, keep, OptionDef("Ask her")), "neither shuts a row nor leaves it")
        assertFalse(takes(both, keep), "two rows with one answer")
        assertFalse(takes(out, OptionDef("Smash it", flags = out.flags)), "one row with two answers")
        val nameless = deviceNames(mapOf("tablet" to DeviceName("Old tablet")))
        assertFalse(takes(cut, out, names = nameless), "a device without a row")
        val hers = listOf(rule("laptop", given = "-CUT"), tablet)
        assertFalse(takes(cut, out, rules = hers), "somebody else's account")
        assertFalse(takes(both, keep, rules = hers), "it does more than its row says")
        assertFalse(story(listOf(laptop, tablet), say(ONA)).at().answeredByDevices(), "nothing is asked")
    }

    @Test
    fun aRowWithoutANameIsNoRow() {
        val one = deviceNames(mapOf("laptop" to DeviceName("Lamp desk")))
        val bare = WatchStory(listOf(laptop, tablet), listOf(say(ONA)), direction = one)
        assertEquals(listOf("Lamp desk"), bare.at().devices().map { it.name })
    }

    /** The words of anybody else would make the player's own tablet look like the watcher's. */
    @Test
    fun aDeviceIsAsRecentAsWhoeverHoldsIt() {
        val desk = rule("laptop", through = PLAYER, threads = listOf(TOVE_CHAT), from = 2)
        val lines =
            arrayOf(
                say(ONA, at = noon),
                say(ONA, at = noon + 5L),
                inThread(TOVE_CHAT),
                say(TOVE, at = noon + 8L),
                inThread(ONA_CHAT),
                say(ONA, at = noon + 20L),
            )
        val story = story(listOf(desk, own("tablet", by = TOVE)), *lines)
        assertEquals(listOf(5L, 8L, 8L), (2..4).map { story.at(it).minutes("Lamp desk") })
        assertEquals(listOf(null, 8L, 8L), (2..4).map { story.at(it).minutes("Old tablet") })
        val ona = story(listOf(tablet), *lines)
        assertEquals(20L, ona.at().minutes("Old tablet"))
        assertEquals(20L, ona.deleting(ONA_CHAT, ona.world.seq).minutes("Old tablet"), "taken back is written too")
        val everywhere = arrayOf(*lines, inThread(CLUB), say(TOVE, at = noon + 30L), say(ONA, at = noon + 31L))
        assertEquals(30L, story(listOf(own("tablet", by = TOVE)), *everywhere).at().minutes("Old tablet"))
        val late = story(listOf(own("tablet", by = TOVE, from = 6)), *lines)
        assertEquals(20L, late.at().minutes("Old tablet"), "it was in use when it was let in")
    }

    /** No minute is better than a wrong one. */
    @Test
    fun aDeviceThatNobodyHoldsSaysNoMinute() {
        for (nobody in listOf(PLAYER, TOVE)) {
            val story = story(listOf(own("tablet", by = nobody)), say(ONA, at = noon), say(PLAYER, at = noon + 1L))
            assertNull(story.play(Input.Send).at().minutes("Old tablet"), "$nobody")
        }
    }

    private fun Watching.minutes(name: String): Long? = devices().first { it.name == name }.active?.let { it - noon }
}
