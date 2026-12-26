package studio.render.scene3d

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.render.scene3d.filament.Accounting
import studio.render.scene3d.filament.NativeHandles
import studio.render.scene3d.filament.Resource
import studio.render.scene3d.filament.Resources
import studio.render.scene3d.filament.RigTexture

internal class RigAccountingTest {
    private val counts = Accounting()
    private val handles = NativeHandles()
    private val calls = mutableListOf<String>()
    private val rig = Resources(textures = ONE, textureBytes = BYTES)
    private val model = Resources(assets = ONE)

    @Test
    fun activeRigSurvivesTrimAndClosesInReverseOrder() {
        load()
        counts.trimLow()
        assertFalse(counts.releaseIdle { calls += ENGINE })
        assertEquals(rig + model, counts.live)
        assertTrue(calls.isEmpty())
        handles.close()
        handles.close()
        assertEquals(Resources(), counts.live)
        assertTrue(counts.releaseIdle { calls += ENGINE })
        assertEquals(listOf(INDIRECT, TEXTURE, MODEL, ENGINE), calls)
    }

    @Test
    fun failedLoadDroppingTheModelDoesNotFreeTheAttachedRig() {
        light().track(ID, BYTES)
        trackModel().close()
        counts.trimLow()
        assertFalse(counts.releaseIdle { calls += ENGINE })
        assertEquals(listOf(MODEL), calls)
        assertEquals(rig, counts.live)
        handles.close()
        handles.close()
        assertEquals(Resources(), counts.live)
        assertTrue(counts.releaseIdle { calls += ENGINE })
        assertEquals(listOf(MODEL, INDIRECT, TEXTURE, ENGINE), calls)
    }

    @Test
    fun failedTextureDestroyRetainsItsBytesAfterModelCleanup() {
        load(TEXTURE)
        assertRetained(listOf(INDIRECT, TEXTURE, MODEL))
    }

    @Test
    fun failedIndirectDestroyKeepsItsTextureAlive() {
        load(INDIRECT)
        assertRetained(listOf(INDIRECT, MODEL))
    }

    @Test
    fun missingIndirectLightStillAccountsForAFailedCubemapDestroy() {
        val texture =
            RigTexture(handles, counts) {
                calls += TEXTURE
                throw UnsatisfiedLinkError(TEXTURE)
            }
        texture.track(ID, BYTES)
        assertEquals(rig, counts.live)
        assertRetained(listOf(TEXTURE))
    }

    @Test
    fun rejectedRegistrationDestroysOnlyTheNewHandles() {
        counts.cacheRig(ID, rig) { calls += "original" }
        val duplicate = light()
        assertThrows(IllegalStateException::class.java) { duplicate.track(ID, BYTES) }
        handles.close()
        handles.close()
        assertEquals(listOf(INDIRECT, TEXTURE), calls)
        assertEquals(rig, counts.live)
        assertTrue(counts.releaseIdle { calls += ENGINE })
        assertEquals(listOf(INDIRECT, TEXTURE, "original", ENGINE), calls)
        assertEquals(Resources(), counts.live)
    }

    private fun assertRetained(expected: List<String>) {
        assertThrows(IllegalStateException::class.java) { handles.close() }
        handles.close()
        counts.trimLow()
        assertFalse(counts.releaseIdle { calls += ENGINE })
        assertEquals(expected, calls)
        assertEquals(rig, counts.live)
    }

    private fun load(failure: String? = null) {
        lateinit var viewer: Accounting.Viewer
        handles.keep(Unit, Resource.ASSETS) {
            viewer.close()
            counts.trimLow()
        }
        light(failure).track(ID, BYTES)
        viewer = trackModel()
    }

    private fun trackModel(): Accounting.Viewer =
        counts.track(ID, model) {
            assertEquals(rig + model, counts.live)
            calls += MODEL
        }

    private fun light(failure: String? = null): RigTexture {
        fun destroy(handle: String) {
            assertEquals(BYTES, counts.live.textureBytes)
            assertEquals(ONE, counts.live.textures)
            calls += handle
            if (handle == failure) throw UnsatisfiedLinkError(handle)
        }
        val texture = RigTexture(handles, counts) { destroy(TEXTURE) }
        texture.indirect { destroy(INDIRECT) }
        return texture
    }

    private companion object {
        const val ONE = 1
        const val BYTES = 64_000L
        const val ID = "desk"
        const val ENGINE = "engine"
        const val MODEL = "model"
        const val INDIRECT = "indirect"
        const val TEXTURE = "texture"
    }
}
