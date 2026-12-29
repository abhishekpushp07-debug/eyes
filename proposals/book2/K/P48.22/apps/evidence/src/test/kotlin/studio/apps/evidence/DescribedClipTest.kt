package studio.apps.evidence

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import studio.apps.evidence.clip.ClipAction
import studio.apps.evidence.clip.ClipButton
import studio.apps.evidence.clip.ClipForm
import studio.apps.evidence.clip.ClipInstant
import studio.apps.evidence.clip.ClipQuestion
import studio.apps.evidence.clip.ClipTwins
import studio.apps.evidence.clip.ClipZoom
import studio.apps.evidence.clip.DescribedClip
import studio.apps.evidence.clip.NamedPoint
import studio.apps.evidence.clip.StepControls
import studio.kernel.AssetId
import studio.media.video.api.ClipRef
import studio.media.video.fake.FakeVideoEngine
import studio.script.model.ir.Moment
import studio.script.model.ir.RegionAt
import studio.script.model.ir.RegionId
import studio.script.model.ir.Stretch
import studio.script.model.ir.Target
import studio.ui.phone.media.ImagePoint

internal class ClipRoute(form: ClipForm, small: Boolean = true, bad: Boolean = false) {
    var now = 0L
    val clip = ClipRef(AssetId("sample"), small, false, 100, 25)
    val engine = FakeVideoEngine { now }
    val player = engine.open(clip)
    private val view = ImagePoint(400f, 300f)
    val zoom = ClipZoom(view * 3f, view)
    var clock: () -> Long = { now }
    private val twins = ClipTwins(StepControls(player), zoom, view, { clock() }, 700)
    val answer = ClipQuestion(clip, form).enter(twins::cancel)
    val sent = mutableListOf<Target>()
    val point = RegionId("p")
    var beforeLabel: () -> Unit = {}
    val described = DescribedClip(
        answer, twins, clip.frameCount,
        listOf(ClipInstant(13, "First change"), ClipInstant(68, if (bad) " " else "Second change")),
        { listOf(NamedPoint(if (bad) "" else "Circle", .3f, .4f), NamedPoint("Square", .7f, .4f)) },
        ::hit, {
            beforeLabel()
            if (bad && it == ClipAction.UP) "Square" else it.name
        },
    ) { answer.confirmed(it, sent::add) }

    fun hit(frame: Int, x: Float, y: Float): RegionId? = when {
        frame !in 0..99 || y != .4f -> null
        x == .3f -> point
        x == .7f -> RegionId("q")
        else -> null
    }

    fun buttons() = described.buttons(player.frame(), player.state.value)
    fun tap(vararg labels: String) = labels.forEach { findButton(buttons(), it).activate() }
}

internal fun findButton(nodes: List<ClipButton>, label: String): ClipButton {
    nodes.forEachIndexed { i, node -> check(node.name.isNotBlank()) { "button[$i]" } }
    check(nodes.map { it.name }.distinct().size == nodes.size) { "ambiguous" }
    return nodes.single { it.name == label }
}

class DescribedClipTest {
    @Test fun namedActionsAloneAnswerAllThreeFormsOnSmallAndStills() {
        for (small in listOf(false, true)) for (form in ClipForm.entries) with(ClipRoute(form, small)) {
            player.play()
            tap("DESCRIPTION", "First change")
            now += 86_400_000
            assertEquals(13, player.frame())
            if (!small) assertEquals(25, engine.stillFrame())
            val expected = when (form) {
                ClipForm.MOMENT -> Moment(clip.assetId, 13)
                ClipForm.STRETCH -> {
                    tap("FROM", "Second change", "TO")
                    Stretch(clip.assetId, 13, 68)
                }
                ClipForm.REGION -> {
                    tap("Circle")
                    RegionAt(clip.assetId, 13, point)
                }
            }
            tap("ARM")
            assertTrue(sent.isEmpty())
            tap("CONFIRM")
            assertEquals(expected, sent.single())
            described.close()
            assertTrue(buttons().isEmpty())
        }
    }

    @Test fun endpointsMaySetAnEntireStretch() = with(ClipRoute(ClipForm.STRETCH)) {
        tap("FROM")
        player.play()
        now = 4_000
        tap("TO", "ARM", "CONFIRM")
        assertEquals(Stretch(clip.assetId, 0, 99), sent.single())
    }

    @Test fun aSilentOrAmbiguousControlBreaksTheRoute() {
        val button = ClipButton("OK") {}
        assertFailsWith<IllegalStateException> { findButton(listOf(button, ClipButton(" ") {}), "OK") }
        assertFailsWith<IllegalStateException> { findButton(listOf(button, button), "OK") }
        with(ClipRoute(ClipForm.REGION, bad = true)) {
            tap("DESCRIPTION", "First change")
            assertTrue(buttons().none { it.name.isBlank() || it.name == "Square" })
        }
    }

    @Test fun aReplacementDuringLabelLookupWinsEvenWhenTheFrameMatches() = with(ClipRoute(ClipForm.MOMENT)) {
        lateinit var next: ClipButton
        beforeLabel = {
            beforeLabel = {}
            next = findButton(buttons(), "NEXT")
        }
        assertTrue(buttons().isEmpty())
        next.activate()
        next.activate()
        assertEquals(1, player.frame())
    }

    @Test fun withdrawalDuringLabelLookupPublishesNoControls() = with(ClipRoute(ClipForm.MOMENT, small = false)) {
        tap("DESCRIPTION", "First change", "ARM")
        val old = findButton(buttons(), "CONFIRM")
        beforeLabel = {
            beforeLabel = {}
            answer.leave()
        }
        val withdrawn = buttons()
        old.activate()
        assertTrue(withdrawn.isEmpty())
        assertTrue(sent.isEmpty())
        assertEquals(25, engine.stillFrame())
        tap("ARM", "CONFIRM")
        assertEquals(Moment(clip.assetId, 13), sent.single())
    }

    @Test fun aRetainedPointCannotSelectAfterReturnToTheSameFrameBeforeRebinding() {
        for (small in listOf(false, true)) with(ClipRoute(ClipForm.REGION, small)) {
            tap("DESCRIPTION", "First change")
            val old = findButton(buttons(), "Circle")
            answer.leave()
            answer.present(player.frame(), player.state.value)
            old.activate()
            assertEquals(null, answer.preview)
            tap("Square", "ARM", "CONFIRM")
            assertEquals(RegionAt(clip.assetId, 13, RegionId("q")), sent.single())
        }
    }

    @Test fun mismatchedPresentationAndRetiredControlsCannotSelectOrSeek() = with(ClipRoute(ClipForm.REGION)) {
        tap("DESCRIPTION", "First change")
        val stale = findButton(buttons(), "Circle")
        val pending = described.buttons(12, player.state.value)
        assertTrue(pending.none { it.name == "Circle" })
        stale.activate()
        assertEquals(null, answer.preview)
        val old = findButton(buttons(), "Second change")
        described.close()
        old.activate()
        assertEquals(13, player.frame())
    }
}
