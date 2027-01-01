package studio.media.video

import android.view.Surface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import studio.apps.evidence.clip.ClipForm
import studio.apps.evidence.clip.ClipQuestion
import studio.engine.vm.accepts
import studio.media.video.api.PlaybackState
import studio.media.video.host.ClipFault
import studio.media.video.host.ClipPicture
import studio.media.video.host.ClipSize
import studio.media.video.host.StillsPlayback
import studio.platform.memory.Pool
import studio.platform.memory.PoolKind
import studio.script.compiler.bind.TimeBinding
import studio.script.compiler.bind.TimeForm
import studio.script.compiler.bind.TimeOption
import studio.script.compiler.bind.bindStripTimes

class ClipFaultsTest {
    private data class World(val open: Boolean = true, val score: Int = 0)

    private class Pictures : Pool {
        override val name = PoolKind.DECODED_PICTURES.id
        var resident = 0L
        var unreadable: () -> Boolean = { false }
        override fun bytes() = if (unreadable()) -1L else resident
        override fun trim(toBytes: Long) = Unit
    }

    private fun run(fault: ClipFault?, small: Boolean = false, failRefund: Boolean = false): World {
        val images = Pictures()
        val f = ClipFixture(images)
        val ref = f.clip
        val options = bindStripTimes(ref.assetId, 120, 24, listOf(TimeForm.At("1.3", "0.5"))) { _, _ -> false }
        val option = (options as TimeBinding.Bound).options.single() as TimeOption.At
        val answer = ClipQuestion(ref, ClipForm.MOMENT).enter {}
        var world = World()
        val p = f.open(lighter = small)
        p.attach(Surface())
        f.free = failRefund || fault != ClipFault.NO_DECODER
        p.play()
        var report = p.captureFaults()
        f.now = 1300
        if (fault == ClipFault.SURFACE_LOST) {
            report(fault)
            report(fault)
            assertEquals(ClipSize.LARGE, p.size)
            p.attach(Surface())
            p.play()
            report = p.captureFaults()
        }
        if (failRefund) {
            images.resident = -1
            assertFailsWith<IllegalArgumentException> { report(checkNotNull(fault)) }
            assertEquals(ClipSize.STILLS, p.size)
            assertEquals(listOf(fault), f.diagnostics)
            report(ClipFault.DAMAGED_FILE)
            report(ClipFault.DECODER_ERROR)
            assertFailsWith<IllegalArgumentException> { p.seekTo(39) }
            assertFailsWith<IllegalArgumentException> { p.step(1) }
            assertFailsWith<IllegalArgumentException> { p.play() }
            assertEquals(PlaybackState.Paused(31), p.state.value)
            assertTrue(!f.voice && !f.screen)
            assertEquals(-1, f.releasedAt)
            images.resident = 0
            assertEquals(4608L, f.lease.bytes())
            p.play()
            assertEquals(31, f.releasedAt)
            assertEquals(512L, f.lease.bytes())
            assertEquals(1, f.attempts.size)
            assertTrue(f.screen && !f.voice)
        } else if (fault != null && fault != ClipFault.NO_DECODER) report(fault)
        p.pause()
        assertEquals(when {
            fault != null -> ClipSize.STILLS
            small -> ClipSize.SMALL
            else -> ClipSize.LARGE
        }, p.size)
        val picture = assertNotNull(p.picture())
        assertEquals(ClipPicture(31, if (fault == null) 31 else 24, "key.31"), picture)
        assertTrue(world.open)
        answer.present(picture.frame, p.state.value)
        assertTrue(answer.confirmed(assertNotNull(answer.preview)) { target ->
            if (!world.open || !option.target.accepts(target, option.within, ref.frameCount)) false else {
                world = World(false, world.score + 1)
                true
            }
        })
        if (fault != null) {
            val attempts = f.attempts.size
            p.attach(Surface())
            repeat(3) {
                report(fault)
                p.play()
                p.pause()
            }
            assertEquals(attempts, f.attempts.size)
            assertEquals(listOf(fault), f.diagnostics)
        }
        p.close()
        assertEquals(0L, f.lease.bytes())
        return world
    }

    @Test fun allFiveFaultsLeaveTheSameQuestionAnswerable() {
        val expected = run(null)
        assertEquals(World(false, 1), expected)
        assertEquals(expected, run(null, small = true))
        for (fault in ClipFault.entries) assertEquals(expected, run(fault))
    }

    @Test fun failedRefundKeepsTheFirstFaultAndTheSameAnswer() {
        val expected = run(null)
        for (fault in ClipFault.entries - ClipFault.SURFACE_LOST) {
            assertEquals(expected, run(fault, small = fault == ClipFault.NO_DECODER, failRefund = true))
        }
    }

    @Test fun failedAcquisitionRetiresDecoderReportsBeforeFreshAdmission() {
        for (available in listOf(true, false)) {
            val images = Pictures()
            val f = ClipFixture(images)
            val p = f.open()
            p.attach(Surface())
            p.seekTo(27)
            images.unreadable = { f.attempts.isNotEmpty() }
            assertFailsWith<IllegalArgumentException> { p.play() }
            val late = p.captureFaults()
            late(ClipFault.DECODER_ERROR)
            assertFailsWith<IllegalArgumentException> { f.lease.pressure() }
            late(ClipFault.NO_DECODER)
            assertEquals(ClipSize.LARGE, p.size)
            assertTrue(!f.voice && !f.screen && f.diagnostics.isEmpty())
            assertEquals(-1, f.releasedAt)

            images.unreadable = { false }
            assertEquals(4608L, f.lease.bytes())
            f.free = available
            f.now += 60_000
            p.play()
            late(ClipFault.DECODER_ERROR)
            assertEquals(2, f.attempts.size)
            assertEquals(27, f.releasedAt)
            assertEquals(available, f.voice)
            assertTrue(f.screen)
            f.now += 500
            assertEquals(ClipPicture(39, if (available) 39 else 48, "key.39"), p.picture())
            assertEquals(if (available) emptyList() else listOf(ClipFault.NO_DECODER), f.diagnostics)
            p.close()
            assertEquals(0L, f.lease.bytes())
        }
    }

    @Test fun failedBackgroundRefundRetiresCallbacksBeforeAndAfterResume() {
        for (available in listOf(true, false)) {
            val images = Pictures()
            val f = ClipFixture(images)
            val p = f.open()
            p.attach(Surface())
            p.play()
            val old = p.captureFaults()
            f.now = 1125
            f.lease.focusLost()
            images.resident = -1
            assertFailsWith<IllegalArgumentException> { f.lease.background() }
            old(ClipFault.DECODER_ERROR)
            f.now += 60_000
            f.lease.foreground()
            assertEquals(PlaybackState.Paused(27), p.state.value)
            assertTrue(!f.voice && !f.screen && f.diagnostics.isEmpty())
            assertFailsWith<IllegalArgumentException> { p.play() }
            assertEquals(1, f.attempts.size)
            images.resident = 0
            f.free = available
            p.play()
            old(ClipFault.NO_DECODER)
            old(ClipFault.DECODER_ERROR)
            assertEquals(27, f.releasedAt)
            assertEquals(2, f.attempts.size)
            assertEquals(available, f.voice)
            assertTrue(f.screen)
            for ((at, still) in listOf(27 to 24, 39 to 48, 119 to 96)) {
                f.now = 60_000L + (at * 1000L + 23) / 24
                assertEquals(ClipPicture(at, if (available) at else still, "key.$at"), p.picture())
            }
            assertEquals(if (available) emptyList() else listOf(ClipFault.NO_DECODER), f.diagnostics)
            p.close()
            assertEquals(0L, f.lease.bytes())
        }
    }

    @Test fun decoderLossBeforeTheEndPollRetiresWithTheCompletedPlayback() {
        for (fault in listOf(ClipFault.DECODER_ERROR, ClipFault.NO_DECODER)) {
            val f = ClipFixture()
            val p = f.open()
            p.attach(Surface())
            p.play()
            val ended = p.captureFaults()
            f.now = 5000
            ended(fault)
            assertEquals(PlaybackState.Ended, p.state.value)
            assertEquals(ClipPicture(119, 119, "key.119"), p.picture())
            assertEquals(512L, f.lease.bytes())
            assertTrue(!f.voice && !f.screen && f.diagnostics.isEmpty())

            f.focusAvailable = false
            p.play()
            assertEquals(PlaybackState.Ended, p.state.value)
            assertEquals(512L, f.lease.bytes())
            assertTrue(!f.voice && !f.screen)
            f.focusAvailable = true
            p.play()
            ended(fault)
            assertEquals(3, f.attempts.size)
            assertEquals(0, p.frame())
            assertEquals(ClipSize.LARGE, p.size)
            assertTrue(f.voice && f.screen && f.diagnostics.isEmpty())
            p.captureFaults()(fault)
            assertEquals(ClipSize.STILLS, p.size)
            assertEquals(listOf(fault), f.diagnostics)
            p.close()
            assertEquals(0L, f.lease.bytes())
        }
    }

    @Test fun decoderErrorSurvivesPressureInsidePause() = interruptedPressure(ClipFault.DECODER_ERROR)

    @Test fun noDecoderSurvivesPressureInsidePause() = interruptedPressure(ClipFault.NO_DECODER)

    @Test fun damagedFileSurvivesPressureInsidePause() = interruptedPressure(ClipFault.DAMAGED_FILE)

    @Test fun modelWithdrawalSurvivesPressureInsidePause() = interruptedPressure(ClipFault.MODEL_DISABLED)

    private fun interruptedPressure(fault: ClipFault) = runBlocking {
        for (persistent in listOf(false, true)) {
            val images = Pictures()
            val f = ClipFixture(images)
            val p = f.open()
            p.attach(Surface())
            p.play()
            val report = p.captureFaults()
            var reads = 0
            val observer = launch(Dispatchers.Unconfined) {
                p.state.collect {
                    if (it == PlaybackState.Paused(27)) {
                        images.unreadable = { ++reads == 1 || persistent }
                        assertFailsWith<IllegalArgumentException> { f.lease.pressure() }
                    }
                }
            }
            f.now = 1125
            try {
                report(fault)
            } finally {
                observer.cancel()
            }
            assertEquals(ClipSize.STILLS, p.size)
            assertEquals(listOf(fault), f.diagnostics)
            report(ClipFault.DAMAGED_FILE)
            report(fault)
            assertEquals(1, reads)
            assertTrue(f.lease.releasePending && !f.voice && !f.screen)
            assertEquals(-1, f.releasedAt)
            if (persistent) {
                assertFailsWith<IllegalArgumentException> { p.frame() }
                assertEquals(2, reads)
            }
            images.unreadable = { false }
            assertEquals(4608L, f.lease.bytes())
            p.play()
            assertEquals(27, f.releasedAt)
            assertTrue(!f.lease.releasePending && !f.voice && f.screen)
            assertEquals(512L, f.lease.bytes())
            f.now += 500
            assertEquals(ClipPicture(39, 48, "key.39"), p.picture())
            assertEquals(1, f.attempts.size)
            assertEquals(listOf(fault), f.diagnostics)
            p.close()
            assertEquals(0L, f.lease.bytes())
        }
    }

    @Test fun liveDecoderFaultSurvivesReplacementInsidePause() = runBlocking {
        for (fault in listOf(ClipFault.DECODER_ERROR, ClipFault.NO_DECODER)) {
            for (failedRefund in listOf(false, true)) {
                val images = Pictures()
                val f = ClipFixture(images)
                val surface = Surface()
                val old = f.open()
                old.attach(surface)
                old.play()
                val report = old.captureFaults()
                lateinit var fresh: StillsPlayback
                fun replace() {
                    fresh = f.open(ref = f.clip.copy(fps = 25))
                    fresh.attach(surface)
                    fresh.seekTo(13)
                    fresh.play()
                }
                val observer = launch(Dispatchers.Unconfined) {
                    old.state.collect {
                        if (it == PlaybackState.Paused(27)) {
                            if (fault == ClipFault.NO_DECODER) {
                                report(ClipFault.DECODER_ERROR)
                                if (!failedRefund) f.lease.pressure()
                            }
                            if (failedRefund) {
                                images.unreadable = { true }
                                assertFailsWith<IllegalArgumentException> { replace() }
                            } else replace()
                        }
                    }
                }
                f.now = 1125
                try {
                    report(fault)
                } finally {
                    observer.cancel()
                }
                assertEquals(listOf(fault), f.diagnostics)
                assertEquals(ClipSize.STILLS, old.size)
                assertEquals(27, old.frame())
                assertNull(old.picture())
                if (failedRefund) {
                    assertTrue(f.lease.releasePending && !f.screen && !f.voice)
                    images.unreadable = { false }
                    assertEquals(4608L, f.lease.bytes())
                    replace()
                }
                for (late in ClipFault.entries) report(late)
                old.close()
                assertEquals(27, f.releasedAt)
                assertTrue(f.lease.active === fresh && f.screen && f.voice)
                assertEquals(4608L, f.lease.bytes())
                assertEquals(ClipPicture(13, 13, "key.13"), fresh.picture())
                fresh.captureFaults()(ClipFault.DECODER_ERROR)
                assertEquals(ClipPicture(13, 25, "key.13"), fresh.picture())
                assertEquals(listOf(fault, ClipFault.DECODER_ERROR), f.diagnostics)
                assertEquals(2, f.attempts.size)
                fresh.close()
                assertEquals(0L, f.lease.bytes())
            }
        }
    }

    @Test fun anImmediateResumeKeepsTheLiveFaultEvenIfPressureReturnedTheDecoder() = runBlocking {
        for (fault in ClipFault.entries - ClipFault.SURFACE_LOST) for (pressure in listOf(false, true)) {
            val f = ClipFixture()
            val p = f.open()
            p.attach(Surface())
            p.play()
            val report = p.captureFaults()
            val observer = launch(Dispatchers.Unconfined) {
                p.state.collect {
                    if (it == PlaybackState.Paused(27)) {
                        if (pressure) f.lease.pressure()
                        p.play()
                    }
                }
            }
            f.now = 1125
            try {
                report(fault)
            } finally {
                observer.cancel()
            }
            assertEquals(PlaybackState.Playing, p.state.value)
            assertEquals(ClipSize.STILLS, p.size)
            assertTrue(f.screen && !f.voice)
            assertEquals(listOf(fault), f.diagnostics)
            assertEquals(1, f.attempts.size)
            assertEquals(27, f.releasedAt)
            assertEquals(512L, f.lease.bytes())
            f.now += 500
            assertEquals(ClipPicture(39, 48, "key.39"), p.picture())
            p.close()
            assertEquals(0L, f.lease.bytes())
        }
    }

    @Test fun fileDamageReplaysOnTheStrip() = visitFaultReplay(ClipFault.DAMAGED_FILE)

    @Test fun modelWithdrawalReplaysOnTheStrip() = visitFaultReplay(ClipFault.MODEL_DISABLED)

    @Test fun secondSurfaceLossReplaysOnTheReattachedStrip() = visitFaultReplay(ClipFault.SURFACE_LOST)

    private fun visitFaultReplay(fault: ClipFault) = runBlocking {
        val f = ClipFixture()
        val p = f.open()
        val surface = Surface()
        p.attach(surface)
        if (fault == ClipFault.SURFACE_LOST) {
            p.captureFaults()(fault)
            p.attach(surface)
        }
        p.play()
        val report = p.captureFaults()
        val observer = launch(Dispatchers.Unconfined) {
            p.state.collect {
                if (it == PlaybackState.Ended) {
                    if (fault == ClipFault.SURFACE_LOST) p.attach(surface)
                    p.play()
                }
            }
        }
        f.now = 5000
        try {
            report(fault)
        } finally {
            observer.cancel()
        }
        report(fault)
        assertEquals(PlaybackState.Playing, p.state.value)
        assertEquals(ClipSize.STILLS, p.size)
        assertEquals(listOf(fault), f.diagnostics)
        assertEquals(1, f.attempts.size)
        assertEquals(119, f.releasedAt)
        assertTrue(!f.voice && f.screen)
        assertEquals(512L, f.lease.bytes())
        f.now += 1125
        assertEquals(ClipPicture(27, 24, "key.27"), p.picture())
        p.close()
        assertTrue(!f.voice && !f.screen)
        assertEquals(0L, f.lease.bytes())
    }

    @Test fun stepCannotStopAnImmediateReplay() = moveDuringReplay(step = true)

    @Test fun seekCannotRedirectAnImmediateReplay() = moveDuringReplay(step = false)

    private fun moveDuringReplay(step: Boolean) = runBlocking {
        for (disabled in listOf(false, true)) {
            val f = ClipFixture()
            val p = f.open(disabled = disabled)
            p.attach(Surface())
            p.play()
            val observer = launch(Dispatchers.Unconfined) {
                p.state.collect { if (it == PlaybackState.Ended) p.play() }
            }
            f.now = 5000
            try {
                if (step) p.step(3) else p.seekTo(17)
            } finally {
                observer.cancel()
            }
            assertEquals(PlaybackState.Playing, p.state.value)
            assertEquals(0, p.frame())
            assertTrue(f.screen && f.voice == !disabled)
            f.now += 1125
            p.pause()
            assertEquals(PlaybackState.Paused(27), p.state.value)
            assertTrue(!f.screen && !f.voice)
            p.close()
            assertEquals(0L, f.lease.bytes())
        }
    }

    @Test fun completedDecoderCannotFaultAnImmediateReplay() = runBlocking {
        for (duringReplay in listOf(false, true)) {
            val f = ClipFixture()
            val p = f.open()
            p.attach(Surface())
            p.play()
            val ended = p.captureFaults()
            val observer = launch(Dispatchers.Unconfined) {
                p.state.collect {
                    if (it == PlaybackState.Ended) {
                        p.play()
                        if (duringReplay) p.captureFaults()(ClipFault.NO_DECODER)
                    }
                }
            }
            f.now = 5000
            try {
                ended(ClipFault.DECODER_ERROR)
            } finally {
                observer.cancel()
            }
            ended(ClipFault.DECODER_ERROR)
            assertEquals(2, f.attempts.size)
            if (!duringReplay) {
                assertEquals(PlaybackState.Playing, p.state.value)
                assertTrue(f.voice && f.screen && f.diagnostics.isEmpty())
                assertEquals(4608L, f.lease.bytes())
                p.captureFaults()(ClipFault.NO_DECODER)
            }
            assertEquals(listOf(ClipFault.NO_DECODER), f.diagnostics)
            assertEquals(PlaybackState.Paused(0), p.state.value)
            assertEquals(ClipSize.STILLS, p.size)
            assertTrue(!f.voice && !f.screen)
            assertEquals(512L, f.lease.bytes())
            p.close()
            assertEquals(0L, f.lease.bytes())
        }
    }

    @Test fun completedDecoderCannotFaultAReturnedReplayOrSeek() = runBlocking {
        for (replay in listOf(false, true)) {
            val f = ClipFixture()
            val p = f.open()
            p.attach(Surface())
            p.play()
            val ended = p.captureFaults()
            val observer = launch(Dispatchers.Unconfined) {
                p.state.collect {
                    if (it == PlaybackState.Ended) {
                        if (replay) {
                            p.play()
                            f.lease.pressure()
                        } else p.seekTo(13)
                    }
                }
            }
            f.now = 5000
            try {
                ended(ClipFault.DECODER_ERROR)
            } finally {
                observer.cancel()
            }
            ended(ClipFault.NO_DECODER)
            assertEquals(PlaybackState.Paused(if (replay) 0 else 13), p.state.value)
            assertEquals(ClipSize.LARGE, p.size)
            assertTrue(!f.voice && !f.screen && f.diagnostics.isEmpty())
            assertEquals(512L, f.lease.bytes())
            assertEquals(if (replay) 2 else 1, f.attempts.size)
            p.play()
            p.captureFaults()(ClipFault.NO_DECODER)
            assertEquals(ClipSize.STILLS, p.size)
            assertEquals(listOf(ClipFault.NO_DECODER), f.diagnostics)
            p.close()
            assertEquals(0L, f.lease.bytes())
        }
    }

    @Test fun endObserverOwnsTheSurfaceUntilItsOwnFault() = runBlocking {
        for (command in 0..6) {
            val f = ClipFixture()
            val surface = Surface()
            val old = f.open()
            old.attach(surface)
            if (command == 4) {
                old.captureFaults()(ClipFault.SURFACE_LOST)
                old.attach(surface)
            }
            old.play()
            val report = old.captureFaults()
            lateinit var fresh: StillsPlayback
            val observer = launch(Dispatchers.Unconfined) {
                old.state.collect {
                    if (it == PlaybackState.Ended) {
                        fresh = f.open(ref = f.clip.copy(fps = 25))
                        fresh.attach(surface)
                        fresh.seekTo(13)
                        fresh.play()
                    }
                }
            }
            f.now = 5000
            when (command) {
                0 -> assertNull(old.picture())
                1 -> old.play()
                2 -> report(ClipFault.DECODER_ERROR)
                3 -> report(ClipFault.DAMAGED_FILE)
                4 -> report(ClipFault.SURFACE_LOST)
                5 -> old.close()
                else -> {
                    val superseded = f.open(disabled = true)
                    superseded.seekTo(9)
                    assertEquals(0, superseded.frame())
                    assertNull(superseded.picture())
                    superseded.close()
                }
            }
            observer.cancel()
            for (fault in ClipFault.entries) report(fault)
            old.close()
            assertNull(old.picture())
            checkReplacement(f, fresh)
        }
    }

    @Test fun replacementAfterInterruptedSeekOrPressureKeepsTheNewWordsAndStill() = runBlocking {
        for (seek in listOf(true, false)) for (decoder in listOf(true, false)) {
            val images = Pictures()
            val f = ClipFixture(images)
            val surface = Surface()
            val old = f.open()
            old.attach(surface)
            old.play()
            val report = old.captureFaults()
            val observer = launch(Dispatchers.Unconfined) {
                old.state.collect {
                    if (it == PlaybackState.Ended) {
                        images.unreadable = { decoder || f.releasedAt == 119 }
                        assertFailsWith<IllegalArgumentException> { f.open(disabled = true) }
                    }
                }
            }
            f.now = 5000
            try {
                if (seek) old.seekTo(3) else f.lease.pressure()
            } finally {
                observer.cancel()
            }
            assertNull(f.lease.active)
            assertNull(old.picture())
            for (fault in ClipFault.entries) report(fault)
            assertTrue(!f.voice && !f.screen && f.diagnostics.isEmpty())
            images.unreadable = { false }
            assertEquals(if (decoder) 4608L else 512L, f.lease.bytes())
            val fresh = f.open(ref = f.clip.copy(fps = 25))
            fresh.attach(surface)
            fresh.seekTo(13)
            fresh.play()
            for (fault in ClipFault.entries) report(fault)
            old.close()
            checkReplacement(f, fresh)
        }
    }

    @Test fun aPausedFaultKeepsItsChargeUntilTheExplicitSeekReplacesTheViewer() = runBlocking {
        for (command in 0..3) {
            val images = Pictures()
            val f = ClipFixture(images)
            val surface = Surface()
            val old = f.open()
            old.attach(surface)
            old.play()
            val report = old.captureFaults()
            lateinit var fresh: StillsPlayback
            val observer = launch(Dispatchers.Unconfined) {
                old.state.collect {
                    if (it == PlaybackState.Paused(27)) {
                        images.unreadable = { true }
                        assertFailsWith<IllegalArgumentException> { report(ClipFault.MODEL_DISABLED) }
                    } else if (it == PlaybackState.Paused(3)) {
                        fresh = f.open(ref = f.clip.copy(fps = 25))
                        fresh.attach(surface)
                        fresh.seekTo(13)
                        fresh.play()
                    }
                }
            }
            f.now = 1125
            try {
                when (command) {
                    0 -> f.lease.pressure()
                    1 -> old.seekTo(3)
                    2 -> old.step(1)
                    else -> report(ClipFault.DAMAGED_FILE)
                }
                assertEquals(PlaybackState.Paused(27), old.state.value)
                assertTrue(f.lease.releasePending && !f.screen && !f.voice)
                images.unreadable = { false }
                assertEquals(4608L, f.lease.bytes())
                old.seekTo(3)
            } finally {
                observer.cancel()
            }
            report(ClipFault.SURFACE_LOST)
            old.close()
            assertEquals(listOf(ClipFault.MODEL_DISABLED), f.diagnostics)
            assertEquals(27, f.releasedAt)
            assertTrue(f.lease.active === fresh && f.screen && f.voice)
            assertEquals(ClipPicture(13, 13, "key.13"), fresh.picture())
            fresh.captureFaults()(ClipFault.DECODER_ERROR)
            assertEquals(ClipPicture(13, 25, "key.13"), fresh.picture())
            assertEquals(listOf(ClipFault.MODEL_DISABLED, ClipFault.DECODER_ERROR), f.diagnostics)
            assertEquals(512L, f.lease.bytes())
            fresh.close()
            assertEquals(0L, f.lease.bytes())
        }
    }

    @Test fun aDiagnosticCannotRefundOrWakeTheReplacementDuringRecovery() {
        for (refused in listOf(false, true)) {
            val images = Pictures()
            val f = ClipFixture(images)
            val surface = Surface()
            lateinit var fresh: StillsPlayback
            val old = f.open { reason ->
                f.diagnostics.add(reason)
                f.free = true
                fresh = f.open(ref = f.clip.copy(fps = 25))
                fresh.attach(surface)
                fresh.seekTo(13)
                if (!refused) fresh.play()
            }
            old.attach(surface)
            old.play()
            val report = old.captureFaults()
            f.now = 5000
            images.unreadable = { true }
            assertFailsWith<IllegalArgumentException> { f.lease.pressure() }
            assertEquals(PlaybackState.Ended, old.state.value)
            images.unreadable = { false }
            if (refused) {
                f.free = false
                old.play()
                assertTrue(!f.screen && !f.voice)
                fresh.play()
            } else {
                report(ClipFault.MODEL_DISABLED)
            }
            old.close()
            assertEquals(listOf(if (refused) ClipFault.NO_DECODER else ClipFault.MODEL_DISABLED), f.diagnostics)
            assertEquals(119, f.releasedAt)
            assertEquals(4608L, f.lease.bytes())
            assertTrue(f.lease.active === fresh && f.screen && f.voice)
            assertEquals(ClipPicture(13, 13, "key.13"), fresh.picture())
            fresh.close()
            assertEquals(0L, f.lease.bytes())
        }
    }

    private fun checkReplacement(f: ClipFixture, fresh: StillsPlayback) {
        assertTrue(f.lease.active === fresh)
        assertEquals(119, f.releasedAt)
        assertEquals(2, f.attempts.size)
        assertEquals(4608L, f.lease.bytes())
        assertTrue(f.screen && f.voice && f.diagnostics.isEmpty())
        assertEquals(ClipPicture(13, 13, "key.13"), fresh.picture())
        fresh.captureFaults()(ClipFault.DECODER_ERROR)
        assertEquals(PlaybackState.Paused(13), fresh.state.value)
        assertEquals(ClipPicture(13, 25, "key.13"), fresh.picture())
        assertEquals(listOf(ClipFault.DECODER_ERROR), f.diagnostics)
        assertEquals(512L, f.lease.bytes())
        fresh.close()
        assertEquals(0L, f.lease.bytes())
    }

    @Test fun failedReplayReturnsItsOwnDecoderBeforeSameSurfaceReplacement() {
        val images = Pictures()
        val f = ClipFixture(images)
        val surface = Surface()
        val old = f.open()
        old.attach(surface)
        old.play()
        f.now = 5000
        assertEquals(119, old.frame())
        images.unreadable = { f.attempts.size == 2 }
        assertFailsWith<IllegalArgumentException> { old.play() }
        val late = old.captureFaults()
        assertEquals(0, f.acquiredAt)
        assertFailsWith<IllegalArgumentException> { f.open() }
        assertNull(old.picture())
        assertTrue(!f.voice && !f.screen)
        images.unreadable = { false }
        val fresh = f.open()
        assertEquals(0, f.releasedAt)
        assertEquals(119, f.replayPicture)
        assertEquals(0L, f.lease.bytes())
        fresh.attach(surface)
        fresh.play()
        for (fault in ClipFault.entries) late(fault)
        f.now += 1125
        assertEquals(ClipPicture(27, 27, "key.27"), fresh.picture())
        assertTrue(f.voice && f.screen && f.diagnostics.isEmpty())
        fresh.close()
        assertEquals(27, f.releasedAt)
        assertEquals(0L, f.lease.bytes())
    }

    @Test fun failedEndRefundRetiresTheFaultBeforeFreshAdmission() {
        for (callbackFirst in listOf(false, true)) {
            val images = Pictures()
            val f = ClipFixture(images)
            val p = f.open()
            p.attach(Surface())
            p.play()
            val completed = p.captureFaults()
            f.now = 5000
            images.resident = -1
            assertFailsWith<IllegalArgumentException> {
                if (callbackFirst) completed(ClipFault.DECODER_ERROR) else p.picture()
            }
            assertEquals(PlaybackState.Ended, p.state.value)
            assertTrue(!f.voice && !f.screen && f.diagnostics.isEmpty())
            assertEquals(-1, f.releasedAt)
            images.resident = 0
            assertEquals(4608L, f.lease.bytes())
            if (!callbackFirst) completed(ClipFault.NO_DECODER)
            f.free = callbackFirst
            p.play()
            completed(ClipFault.NO_DECODER)
            completed(ClipFault.DECODER_ERROR)
            assertEquals(119, f.releasedAt)
            assertEquals(2, f.attempts.size)
            assertEquals(0, p.frame())
            assertEquals(f.free, f.voice)
            assertTrue(f.screen)
            assertEquals(if (f.free) ClipSize.LARGE else ClipSize.STILLS, p.size)
            assertEquals(if (f.free) emptyList() else listOf(ClipFault.NO_DECODER), f.diagnostics)
            p.close()
            assertEquals(0L, f.lease.bytes())
        }
    }

    @Test fun identicalReopenWaitsForRetirementAndIgnoresEveryOldSource() {
        val images = Pictures()
        val f = ClipFixture(images)
        val surface = Surface()
        val old = f.open()
        old.attach(surface)
        old.play()
        val late = old.captureFaults()
        f.now = 5000
        images.resident = -1
        assertFailsWith<IllegalArgumentException> { f.open() }
        assertEquals(PlaybackState.Ended, old.state.value)
        assertTrue(!f.voice && !f.screen)
        images.resident = 0
        val fresh = f.open()
        assertEquals(119, f.releasedAt)
        fresh.attach(surface)
        fresh.play()
        f.now += 1300
        old.frame()
        for (fault in ClipFault.entries) late(fault)
        assertEquals(ClipPicture(31, 31, "key.31"), fresh.picture())
        assertEquals(2, f.attempts.size)
        assertTrue(f.voice && f.screen && f.diagnostics.isEmpty())
        fresh.captureFaults()(ClipFault.DECODER_ERROR)
        assertEquals(ClipPicture(31, 24, "key.31"), fresh.picture())
        assertEquals(listOf(ClipFault.DECODER_ERROR), f.diagnostics)
        fresh.close()
        assertEquals(0L, f.lease.bytes())
    }

    @Test fun interruptedPictureRefundRetiresTheVisitAndItsStripBeforeReopen() {
        for (strip in listOf(false, true)) {
            val images = Pictures()
            val f = ClipFixture(images)
            val surface = Surface()
            val old = f.open()
            old.attach(surface)
            old.play()
            val late = old.captureFaults()
            f.now = 1300
            if (strip) {
                late(ClipFault.DECODER_ERROR)
                old.attachStrip()
                old.play()
            }
            val expected = if (strip) listOf(ClipFault.DECODER_ERROR) else emptyList()
            images.unreadable = { f.releasedAt >= 0 }
            assertFailsWith<IllegalArgumentException> { f.open() }
            assertEquals(31, f.releasedAt)
            assertFailsWith<IllegalArgumentException> { old.close() }
            for (fault in ClipFault.entries) late(fault)
            assertEquals(expected, f.diagnostics)
            assertNull(old.picture())
            images.unreadable = { false }
            assertEquals(512L, f.lease.bytes())
            old.attach(surface)
            old.attachStrip()
            old.play()
            old.seekTo(49)
            old.step(1)
            f.now += 60_000
            assertEquals(31, old.frame())
            assertTrue(!f.voice && !f.screen)
            assertEquals(1, f.attempts.size)
            val fresh = f.open()
            assertEquals(0L, f.lease.bytes())
            fresh.attach(surface)
            fresh.play()
            old.close()
            for (fault in ClipFault.entries) late(fault)
            f.now += 1625
            assertTrue(f.voice && f.screen)
            assertEquals(ClipPicture(39, 39, "key.39"), fresh.picture())
            fresh.captureFaults()(ClipFault.NO_DECODER)
            assertEquals(ClipPicture(39, 48, "key.39"), fresh.picture())
            assertEquals(expected + ClipFault.NO_DECODER, f.diagnostics)
            fresh.close()
            assertEquals(0L, f.lease.bytes())
        }
    }

    @Test fun endRefundFailureCannotEraseEitherSurfaceLoss() {
        for (failedLoss in 1..2) {
            val images = Pictures()
            val f = ClipFixture(images)
            val p = f.open()
            val surface = Surface()
            for (loss in 1..2) {
                p.attach(surface)
                p.play()
                val report = p.captureFaults()
                f.now += 5000
                if (loss == failedLoss) {
                    images.resident = -1
                    assertFailsWith<IllegalArgumentException> { report(ClipFault.SURFACE_LOST) }
                    images.resident = 0
                }
                report(ClipFault.SURFACE_LOST)
                assertEquals(119, p.frame())
                p.play()
                assertEquals(PlaybackState.Ended, p.state.value)
                assertEquals(512L, f.lease.bytes())
                assertTrue(!f.screen && !f.voice)
            }
            assertEquals(listOf(ClipFault.SURFACE_LOST), f.diagnostics)
            p.attachStrip()
            p.play()
            assertEquals(ClipPicture(0, 0, "key.0"), p.picture())
            assertTrue(f.screen && !f.voice)
            p.close()
            assertEquals(0L, f.lease.bytes())
        }
    }

    @Test fun retiredSurfaceWaitsForAnExplicitRefundBeforeResuming() = runBlocking {
        for (command in 0..4) for (loss in 1..2) for (persistent in listOf(false, true)) {
            val images = Pictures()
            val f = ClipFixture(images)
            val p = f.open()
            val surface = Surface()
            p.attach(surface)
            if (loss == 2) {
                p.captureFaults()(ClipFault.SURFACE_LOST)
                p.attach(surface)
            }
            p.play()
            val report = p.captureFaults()
            var reads = 0
            val observer = launch(Dispatchers.Unconfined) {
                p.state.collect {
                    if (it is PlaybackState.Paused || it == PlaybackState.Ended) {
                        images.unreadable = { ++reads == 1 || persistent }
                        assertFailsWith<IllegalArgumentException> {
                            if (command < 2) f.lease.pressure() else report(ClipFault.SURFACE_LOST)
                        }
                    }
                }
            }
            f.now = if (command == 0) 1125 else 5000
            try {
                when (command) {
                    0, 1 -> report(ClipFault.SURFACE_LOST)
                    2 -> p.frame()
                    3 -> p.play()
                    else -> p.speed(0.5f)
                }
            } finally {
                observer.cancel()
            }
            report(ClipFault.SURFACE_LOST)
            report(ClipFault.DECODER_ERROR)
            p.play()
            assertEquals(1, reads)
            assertTrue(f.lease.releasePending && !f.voice && !f.screen)
            assertEquals(-1, f.releasedAt)
            assertEquals(if (loss == 2) ClipSize.STILLS else ClipSize.LARGE, p.size)
            assertEquals(loss - 1, f.diagnostics.size)
            if (persistent) {
                assertFailsWith<IllegalArgumentException> { p.frame() }
                assertEquals(2, reads)
            }
            images.unreadable = { false }
            assertEquals(4608L, f.lease.bytes())
            if (loss == 1) p.attach(surface) else p.attachStrip()
            p.play()
            report(ClipFault.SURFACE_LOST)
            report(ClipFault.DECODER_ERROR)
            assertEquals(if (command == 0) 27 else 119, f.releasedAt)
            assertTrue(f.screen && !f.lease.releasePending)
            assertEquals(loss == 1, f.voice)
            if (loss == 1) {
                p.captureFaults()(ClipFault.SURFACE_LOST)
                p.attachStrip()
                p.play()
            }
            assertEquals(listOf(ClipFault.SURFACE_LOST), f.diagnostics)
            assertEquals(3 - loss, f.attempts.size)
            assertTrue(f.screen && !f.voice)
            assertEquals(512L, f.lease.bytes())
            p.seekTo(39)
            assertEquals(ClipPicture(39, 48, "key.39"), p.picture())
            p.close()
            assertEquals(0L, f.lease.bytes())
        }
    }

    private fun moveBeforeEndPoll(step: Boolean) {
        val f = ClipFixture()
        val p = f.open(lighter = step)
        p.attach(Surface())
        if (step) p.speed(0.5f)
        p.play()
        val old = p.captureFaults()
        f.now = if (step) 10000 else 5000
        if (step) p.step(-1) else p.seekTo(31)
        val target = if (step) 118 else 31
        assertEquals(PlaybackState.Paused(target), p.state.value)
        assertEquals(512L, f.lease.bytes())
        assertEquals(119, f.releasedAt)
        assertTrue(!f.voice && !f.screen)
        old(ClipFault.DECODER_ERROR)
        p.play()
        old(ClipFault.NO_DECODER)
        assertEquals(2, f.attempts.size)
        assertEquals(target, f.acquiredAt)
        assertEquals(ClipPicture(target, target, "key.$target"), p.picture())
        assertTrue(f.voice && f.screen && f.diagnostics.isEmpty())
        p.close()
        assertEquals(0L, f.lease.bytes())
    }

    @Test fun seekBeforeEndPollRetiresDecoderBeforeMoving() = moveBeforeEndPoll(step = false)

    @Test fun stepBeforeEndPollRetiresDecoderBeforeMoving() = moveBeforeEndPoll(step = true)

    @Test fun movingDuringTheLastFrameStillUsesTheCurrentDecoder() {
        val f = ClipFixture()
        val p = f.open()
        p.attach(Surface())
        p.play()
        val current = p.captureFaults()
        f.now = 4999
        p.seekTo(119)
        assertEquals(PlaybackState.Playing, p.state.value)
        assertTrue(f.voice && f.screen)
        p.step(-1)
        assertEquals(PlaybackState.Paused(118), p.state.value)
        assertEquals(4608L, f.lease.bytes())
        assertTrue(!f.voice && !f.screen)
        current(ClipFault.NO_DECODER)
        assertEquals(ClipSize.STILLS, p.size)
        assertEquals(listOf(ClipFault.NO_DECODER), f.diagnostics)
        p.close()
    }

    @Test fun aClockTickDuringTheMoveCannotEndTheOldPlaybackTwice() {
        for (step in listOf(false, true)) {
            val f = ClipFixture()
            val p = f.open()
            p.attach(Surface())
            p.play()
            val decoder = p.captureFaults()
            f.now = 4999
            f.tickPerRead = 1
            if (step) p.step(-1) else p.seekTo(31)
            assertEquals(if (step) 5000L else 5001L, f.now)
            assertEquals(if (step) PlaybackState.Paused(118) else PlaybackState.Playing, p.state.value)
            assertEquals(!step, f.voice)
            assertEquals(!step, f.screen)
            assertEquals(-1, f.releasedAt)
            decoder(ClipFault.DECODER_ERROR)
            assertEquals(if (step) 118 else 31, f.releasedAt)
            assertEquals(listOf(ClipFault.DECODER_ERROR), f.diagnostics)
            p.close()
        }
    }

    @Test fun finalFrameStillNeedsADecoderUntilItsDurationElapses() {
        val f = ClipFixture()
        val p = f.open(lighter = true)
        p.attach(Surface())
        p.speed(0.5f)
        p.play()
        val report = p.captureFaults()
        f.now = 9999
        report(ClipFault.DECODER_ERROR)
        assertEquals(PlaybackState.Paused(119), p.state.value)
        assertEquals(ClipPicture(119, 96, "key.119"), p.picture())
        assertEquals(listOf(ClipFault.DECODER_ERROR), f.diagnostics)
        assertTrue(!f.voice && !f.screen)
        p.close()
    }

    @Test fun replayAdmissionFailureStillUsesTheStripFromFrameZero() {
        val f = ClipFixture()
        val p = f.open()
        p.attach(Surface())
        p.play()
        f.now = 5000
        f.free = false
        p.play()
        assertEquals(ClipSize.STILLS, p.size)
        assertEquals(ClipPicture(0, 0, "key.0"), p.picture())
        assertEquals(listOf(ClipFault.NO_DECODER), f.diagnostics)
        assertTrue(!f.voice && f.screen)
        p.close()
    }

    @Test fun retiredDecoderCannotBreakItsReplacementOnTheSameAttachment() {
        val f = ClipFixture()
        val p = f.open()
        p.attach(Surface())
        p.play()
        val first = p.captureFaults()
        f.now = 1300
        f.lease.trim(0)
        assertEquals(PlaybackState.Paused(31), p.state.value)
        assertEquals(512L, f.lease.bytes())
        p.play()
        first(ClipFault.DECODER_ERROR)
        first(ClipFault.NO_DECODER)
        assertEquals(ClipSize.LARGE, p.size)
        assertEquals(PlaybackState.Playing, p.state.value)
        assertEquals(2, f.attempts.size)
        assertTrue(f.voice && f.screen && f.diagnostics.isEmpty())

        val current = p.captureFaults()
        f.lease.focusLost()
        p.play()
        assertEquals(2, f.attempts.size)
        current(ClipFault.DECODER_ERROR)
        current(ClipFault.NO_DECODER)
        assertEquals(ClipSize.STILLS, p.size)
        assertEquals(ClipPicture(31, 24, "key.31"), p.picture())
        assertEquals(listOf(ClipFault.DECODER_ERROR), f.diagnostics)
        assertTrue(!f.voice && !f.screen)
        p.close()
        assertEquals(0L, f.lease.bytes())
    }

    @Test fun surfaceAndVisitOutliveTheDecoderThroughBackgroundAndReplay() {
        val f = ClipFixture()
        val p = f.open(lighter = true)
        p.attach(Surface())
        val surface = p.captureFaults()
        p.play()
        val first = p.captureFaults()
        f.lease.background()
        first(ClipFault.NO_DECODER)
        assertEquals(ClipSize.SMALL, p.size)
        f.lease.foreground()
        p.play()
        val second = p.captureFaults()
        f.now = 5000
        assertEquals(119, p.frame())
        assertEquals(PlaybackState.Ended, p.state.value)
        p.play()
        second(ClipFault.NO_DECODER)
        surface(ClipFault.DECODER_ERROR)
        assertEquals(3, f.attempts.size)
        assertEquals(ClipSize.SMALL, p.size)
        assertEquals(0, p.frame())
        assertTrue(f.voice && f.screen && f.diagnostics.isEmpty())
        surface(ClipFault.SURFACE_LOST)
        assertEquals(PlaybackState.Paused(0), p.state.value)
        assertEquals(512L, f.lease.bytes())
        first(ClipFault.DAMAGED_FILE)
        assertEquals(ClipSize.STILLS, p.size)
        assertEquals(listOf(ClipFault.DAMAGED_FILE), f.diagnostics)
        p.close()
    }

    @Test fun retiredVisitCannotFaultAReopenedClipOnTheSameSurface() {
        val f = ClipFixture()
        val surface = Surface()
        val old = f.open()
        old.attach(surface)
        old.play()
        val late = old.captureFaults()
        val current = f.open()
        current.attach(surface)
        current.play()
        for (fault in ClipFault.entries) late(fault)
        assertEquals(ClipSize.LARGE, current.size)
        assertEquals(PlaybackState.Playing, current.state.value)
        assertTrue(f.voice && f.screen && f.diagnostics.isEmpty())
        assertEquals(4608L, f.lease.bytes())
        current.close()
        assertEquals(0L, f.lease.bytes())
    }

    @Test fun lateLossCannotConsumeTheReplacementEvenWithTheSameSurface() {
        val f = ClipFixture()
        val p = f.open()
        val surface = Surface()
        p.attach(surface)
        val retired = p.captureFaults()
        p.detach()
        p.attach(surface)
        val first = p.captureFaults()
        p.play()
        retired(ClipFault.SURFACE_LOST)
        assertEquals(PlaybackState.Playing, p.state.value)
        first(ClipFault.SURFACE_LOST)
        p.attach(surface)
        p.play()
        first(ClipFault.SURFACE_LOST)
        first(ClipFault.DECODER_ERROR)
        assertEquals(ClipSize.LARGE, p.size)
        assertTrue(f.screen && f.voice && f.diagnostics.isEmpty())
        first(ClipFault.MODEL_DISABLED)
        assertEquals(listOf(ClipFault.MODEL_DISABLED), f.diagnostics)
        p.close()
    }

    @Test fun secondLossCanContinueOnTheVisibleStripWithoutAnotherSurface() {
        val f = ClipFixture()
        val p = f.open()
        repeat(2) {
            p.attach(Surface())
            val report = p.captureFaults()
            p.play()
            f.now += 500
            report(ClipFault.SURFACE_LOST)
            p.play()
            assertEquals(PlaybackState.Paused(12 * (it + 1)), p.state.value)
            assertTrue(!f.screen && !f.voice)
        }
        assertEquals(ClipSize.STILLS, p.size)
        p.attachStrip()
        p.play()
        f.now += 500
        assertEquals(ClipPicture(36, 24, "key.36"), p.picture())
        assertTrue(f.screen && !f.voice)
        f.lease.background()
        p.play()
        f.now += 500
        assertEquals(36, p.frame())
        f.lease.foreground()
        p.play()
        f.now += 500
        p.detach()
        p.play()
        assertEquals(PlaybackState.Paused(48), p.state.value)
        assertTrue(!f.screen && !f.voice)
        assertEquals(2, f.attempts.size)
        assertEquals(listOf(ClipFault.SURFACE_LOST), f.diagnostics)
        p.close()
        assertEquals(0L, f.lease.bytes())
    }

    @Test fun secondSurfaceLossNeedsAVisibleStripInEitherFaultOrder() {
        for (decoderFirst in listOf(false, true)) {
            val f = ClipFixture()
            val p = f.open()
            val surface = Surface()
            p.attach(surface)
            p.play()
            val old = p.captureFaults()
            f.now = 500
            old(ClipFault.SURFACE_LOST)
            p.attach(surface)
            val loss = p.captureFaults()
            p.play()
            val decoder = p.captureFaults()
            f.now = 1300
            if (decoderFirst) decoder(ClipFault.DECODER_ERROR)
            loss(ClipFault.SURFACE_LOST)
            decoder(ClipFault.DECODER_ERROR)
            p.play()
            assertEquals(PlaybackState.Paused(31), p.state.value)
            assertEquals(ClipPicture(31, 24, "key.31"), p.picture())
            assertTrue(!f.voice && !f.screen)
            assertEquals(512L, f.lease.bytes())
            p.attachStrip()
            p.play()
            old(ClipFault.SURFACE_LOST)
            loss(ClipFault.SURFACE_LOST)
            f.now = 5000
            assertEquals(119, p.frame())
            assertEquals(PlaybackState.Ended, p.state.value)
            p.play()
            assertEquals(0, p.frame())
            assertTrue(!f.voice && f.screen)
            assertEquals(2, f.attempts.size)
            val first = if (decoderFirst) ClipFault.DECODER_ERROR else ClipFault.SURFACE_LOST
            assertEquals(listOf(first), f.diagnostics)
            p.close()
            assertEquals(0L, f.lease.bytes())
        }
    }

    @Test fun stillsUseEarlierTiesAndNeverCrossTheEnd() {
        val f = ClipFixture()
        val p = f.open(disabled = true)
        p.attach(Surface())
        p.seekTo(36)
        assertEquals(24, p.picture()?.picture)
        p.step(1)
        assertEquals(48, p.picture()?.picture)
        p.speed(0.5f)
        p.play()
        f.now = 7000
        assertEquals(ClipPicture(119, 96, "key.119"), p.picture())
        assertEquals(PlaybackState.Ended, p.state.value)
        p.play()
        assertEquals(0, p.frame())
        assertEquals(0, f.attempts.size)
        assertEquals(listOf(ClipFault.MODEL_DISABLED), f.diagnostics)
        p.close()
    }

    @Test fun modelWithdrawalOutlivesTheDecoderWhileDeniedReplayAwaitsRefund() {
        val images = Pictures()
        val f = ClipFixture(images)
        val p = f.open()
        p.attach(Surface())
        p.play()
        val visit = p.captureFaults()
        f.now = 5000
        assertEquals(119, p.frame())
        f.focusAvailable = false
        var reads = 0
        images.unreadable = { f.attempts.size == 2 && ++reads >= 3 }
        assertFailsWith<IllegalArgumentException> { p.play() }
        val denied = p.captureFaults()
        denied(ClipFault.DECODER_ERROR)
        assertFailsWith<IllegalArgumentException> { visit(ClipFault.MODEL_DISABLED) }
        denied(ClipFault.NO_DECODER)
        visit(ClipFault.MODEL_DISABLED)
        assertEquals(ClipSize.STILLS, p.size)
        assertEquals(PlaybackState.Ended, p.state.value)
        assertTrue(!f.voice && !f.screen && f.lease.releasePending)
        assertNull(f.replayPicture)
        assertFailsWith<IllegalArgumentException> { p.play() }

        images.unreadable = { false }
        assertEquals(4608L, f.lease.bytes())
        assertEquals(ClipPicture(119, 96, "key.119"), p.picture())
        assertEquals(0, f.releasedAt)
        assertEquals(119, f.replayPicture)
        assertEquals(512L, f.lease.bytes())
        f.focusAvailable = true
        p.play()
        denied(ClipFault.DECODER_ERROR)
        f.now += 1125
        assertEquals(ClipPicture(27, 24, "key.27"), p.picture())
        assertEquals(2, f.attempts.size)
        assertTrue(f.screen && !f.voice)
        assertEquals(listOf(ClipFault.MODEL_DISABLED), f.diagnostics)
        p.close()
        assertEquals(0L, f.lease.bytes())
    }

    @Test fun deniedFocusAndFailedRefusalKeepTheReplayOnStills() {
        for (failAt in 1..2) {
            val images = Pictures()
            val f = ClipFixture(images)
            val p = f.open()
            p.attach(Surface())
            p.play()
            f.now = 5000
            assertEquals(119, p.frame())
            f.focusAvailable = false
            var reads = 0
            images.unreadable = { f.attempts.size == 2 && ++reads == 3 }
            assertFailsWith<IllegalArgumentException> { p.play() }
            val denied = p.captureFaults()
            denied(ClipFault.DECODER_ERROR)
            assertTrue(!f.voice && !f.screen && f.diagnostics.isEmpty())
            assertEquals(PlaybackState.Ended, p.state.value)
            f.focusAvailable = true
            f.free = false
            reads = 0
            images.unreadable = { f.attempts.size == 3 && ++reads == failAt }
            assertFailsWith<IllegalArgumentException> { p.play() }
            assertEquals(0, f.releasedAt)
            assertEquals(119, f.replayPicture)
            assertEquals(ClipSize.STILLS, p.size)
            assertEquals(ClipPicture(119, 96, "key.119"), p.picture())
            assertEquals(512L, f.lease.bytes())
            assertTrue(!f.voice && !f.screen)
            images.unreadable = { false }
            f.free = true
            p.play()
            denied(ClipFault.NO_DECODER)
            denied(ClipFault.DECODER_ERROR)
            f.now += 1125
            assertEquals(ClipPicture(27, 24, "key.27"), p.picture())
            assertTrue(f.screen && !f.voice)
            assertEquals(3, f.attempts.size)
            assertEquals(listOf(ClipFault.NO_DECODER), f.diagnostics)
            p.close()
            assertEquals(0L, f.lease.bytes())
        }
    }
}
