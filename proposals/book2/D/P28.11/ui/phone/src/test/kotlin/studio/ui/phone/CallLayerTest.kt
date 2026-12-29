package studio.ui.phone

import kotlin.test.*
import studio.engine.query.Kind
import studio.engine.session.CallFact.*
import studio.engine.session.CallSelector
import studio.engine.session.CallState
import studio.ui.phone.shell.CallLayer
import studio.ui.phone.shell.CallLayer.Base
import studio.ui.phone.shell.CallLayer.Form
import studio.ui.phone.shell.CallLayer.Underlay

internal class CallLayerTest {
    private val shell = CallLayer()
    private val ring = Open("one", "a", 0, Kind.Incoming)
    private val selector = CallSelector().apply { accept(ring) }
    private val chat = Underlay(Base.APP, "conversation")
    private val surface = Underlay(Base.SURFACE, "surface")
    private val lock = Underlay(Base.LOCK, "lock")

    private fun CallLayer.Frame.order() = buildList<String> {
        draw({ add(it.route) }, { add(it.form.name) }, { add(it.contact) }, { add("banner") }, { add("dialog") })
    }

    @Test fun ringCoversAppSurfaceAndLockBeneathBannersAndDialogs() {
        for (base in listOf(chat, surface, lock)) {
            val frame = shell.update(selector, "one", base, banner = true, systemDialog = true)
            assertSame(selector.call, frame.screen?.call)
            val form = if (base == lock) Form.LOCK_INCOMING else Form.STANDARD
            assertEquals(listOf(base.route, form.name, "banner", "dialog"), frame.order())
            assertNull(shell.beginBack())
        }
    }

    @Test fun previewTargetsExactUnderlayAndCancellationOrRouteChangeRetiresIt() {
        shell.update(selector, "one", chat)
        val back = assertNotNull(shell.beginBack())
        back.preview(0.4f)
        back.preview(Float.NaN)
        val preview = shell.update(selector, "one", chat)
        assertSame(chat, preview.beneath)
        assertEquals(0.4f, preview.screen?.backProgress)
        back.cancel()
        back.commit()
        assertNull(assertNotNull(shell.update(selector, "one", chat).screen).backProgress)
        val stale = assertNotNull(shell.beginBack())
        shell.update(selector, "one", surface)
        stale.commit()
        assertNotNull(shell.update(selector, "one", surface).screen)
    }

    @Test fun backAndChipPreserveSelectionAndHistoryAcrossAnswerAndTicks() {
        val before = selector.call
        val rows = selector.callLog().entries
        shell.update(selector, "one", chat)
        assertNotNull(shell.beginBack()).commit()
        val shrunk = shell.update(selector, "one", chat, 5_999)
        assertNull(shrunk.screen)
        val chip = assertNotNull(shrunk.statusChip)
        assertEquals("a", chip.contact)
        assertEquals("00:05", chip.timeAt())
        assertSame(before, selector.call)
        assertEquals(rows, selector.callLog().entries)
        selector.accept(Answer("one"))
        assertEquals("00:00", shell.update(selector, "one", chat, 5_999).statusChip?.timeAt())
        selector.accept(Position("one", 60_999, null))
        assertEquals("01:00", shell.update(selector, "one", chat).statusChip?.timeAt())
        chip.onTap()
        assertSame(selector.call, shell.update(selector, "one", chat).screen?.call)
        assertNotNull(shell.beginBack()).commit()
        chip.onTap()
        assertNull(shell.update(selector, "one", chat).screen)
        selector.accept(Finish("one", 61))
        assertEquals(listOf("conversation"), shell.update(selector, "one", chat).order())
        assertNull(shell.beginBack())
    }

    @Test fun lockingAndDialogDismissalInvalidateCoveredTaps() {
        shell.update(selector, "one", chat)
        assertNotNull(shell.beginBack()).commit()
        val first = assertNotNull(shell.update(selector, "one", chat).statusChip)
        assertEquals(Form.LOCK_INCOMING, shell.update(selector, "one", lock).screen?.form)
        assertNotNull(shell.beginBack()).commit()
        val covered = assertNotNull(shell.update(selector, "one", lock, systemDialog = true).statusChip)
        covered.onTap()
        val current = assertNotNull(shell.update(selector, "one", lock).statusChip)
        first.onTap()
        covered.onTap()
        assertNull(shell.update(selector, "one", lock).screen)
        current.onTap()
        assertEquals(Form.LOCK_INCOMING, shell.update(selector, "one", lock).screen?.form)
    }

    @Test fun wrongRingIdAndReplacementFromSameContactCannotReuseGestures() {
        shell.update(selector, "one", chat)
        val old = assertNotNull(shell.beginBack())
        selector.accept(Resolve("one", Kind.Missed))
        selector.accept(ring.copy(id = "two"))
        assertNull(shell.update(selector, "one", chat).screen)
        shell.update(selector, "two", chat)
        old.commit()
        assertNotNull(shell.update(selector, "two", chat).screen)
        assertNotNull(shell.beginBack()).commit()
        val stale = assertNotNull(shell.update(selector, "two", chat).statusChip)
        val restored = CallSelector().apply { accept(ring.copy(id = "two")) }
        assertNotNull(shell.update(restored, "two", chat).screen)
        assertNotNull(shell.beginBack()).commit()
        stale.onTap()
        assertNull(shell.update(restored, "two", chat).screen)
    }

    @Test fun outgoingRingsUnderBannerThenShrinksOnLockAndClearsAtBoundary() {
        val outgoing = CallSelector().apply { accept(ring.copy(kind = Kind.Outgoing)) }
        val frame = shell.update(outgoing, "one", chat, banner = true)
        assertEquals(listOf("conversation", "STANDARD", "banner"), frame.order())
        assertEquals(listOf("lock", "a"), shell.update(outgoing, "one", lock).order())
        assertIs<CallState.Dialing>(outgoing.call)
        outgoing.accept(Clear("one"))
        assertEquals(listOf("lock"), shell.update(outgoing, null, lock).order())
    }
}
