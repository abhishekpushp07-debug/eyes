package studio.engine

import kotlinx.coroutines.launch
import studio.engine.director.Pace
import studio.engine.query.NotebookReader
import studio.engine.save.AtomicStore
import studio.engine.session.Intent
import studio.engine.session.TitleSession
import studio.engine.vm.Input
import studio.engine.world.PLAYER_PIN_LIMIT
import studio.script.model.ContactKind
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.PagePart
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

internal class NotebookPinLimitTest {
    private val fixture = sample(referenceId)
    private val title = fixture.first
    private val page = fixture.second.pages.first()
    private val thread = title.cast.threads.first()
    private val chat = OpContext.InThread(thread.id)
    private val book =
        OpContext.InApp(
            title.manifest.apps
                .single { it.kind == "ledger" }
                .id,
        )

    private fun rig(): SaveRig {
        val me =
            title.cast.contacts
                .single { it.kind == ContactKind.ME }
                .id
        val peer = thread.members.first { it != me }
        val ops =
            buildList {
                add(Op.Enter(chat))
                repeat(PLAYER_PIN_LIMIT) { add(Op.Say(peer, Body.Text("Row $it"))) }
                add(Op.Enter(book))
                add(Op.Page(FIRST))
                add(Op.Ask(FIRST))
                add(Op.Lock("End", true))
            }
        val source = EpisodePack(fixture.second.header, ops, fixture.second.interactions, listOf(page)).withHashes()
        return SaveRig(AtomicStore(MemoryFileSpace()), title.manifest.id, SamplePacks { _, _ -> title to source })
    }

    private fun SaveRig.sign(): TitleSession {
        val owner = open()
        owner.intent(Intent.SetPace(Pace.INSTANT))
        time.advance(NOW)
        owner.intent(
            Intent.Unlock(
                owner.state.value.director.notices
                    .single(),
            ),
        )
        time.advanceUntilIdle()
        owner.intent(Intent.Focus(book))
        time.advanceUntilIdle()
        val count = page.lines.flatten().count { it is PagePart.Blank }
        owner.playFrom(owner.state.value, Input.Fill(FIRST, List(count) { FIRST })) { ok, _ -> assertTrue(ok) }
        time.advanceUntilIdle()
        return owner
    }

    @Test
    fun theLastSpaceIsSharedAndRemovingEitherKindFreesIt() {
        rig().use { rig ->
            val owner = rig.sign()
            val reader = NotebookReader(owner, title.manifest)
            val signed = reader.signed(owner.state.value).single()
            val rows =
                owner.state.value.view
                    .items(chat)
                    .takeLast(PLAYER_PIN_LIMIT)
            assertEquals(PLAYER_PIN_LIMIT, rows.size)
            rows.dropLast(ONE).forEach { owner.intent(Intent.Play(Input.SavePin(thread.id, it.seq))) }
            rig.time.advanceUntilIdle()

            fun bookmark(
                saved: Boolean,
                expected: Boolean,
            ) {
                val task =
                    rig.time.scope.launch {
                        assertEquals(expected, reader.setBookmark(owner.state.value, signed, saved))
                    }
                rig.time.advanceUntilIdle()
                assertTrue(task.isCompleted && !task.isCancelled)
            }
            bookmark(saved = true, expected = true)
            val last = Intent.Play(Input.SavePin(thread.id, rows.last().seq))
            val before = owner.journal.inputs
            assertEquals(PLAYER_PIN_LIMIT, before.size)
            owner.intent(last)
            rig.time.advanceUntilIdle()
            assertNotNull(owner.state.value.lastRejection)
            assertEquals(before, owner.journal.inputs)
            bookmark(saved = false, expected = true)
            owner.intent(last)
            rig.time.advanceUntilIdle()
            assertNull(owner.state.value.lastRejection)
            assertEquals(before.size.inc(), owner.journal.inputs.size)
            bookmark(saved = true, expected = false)
            owner.intent(Intent.Play(Input.DropPin(thread.id, rows.first().seq)))
            rig.time.advanceUntilIdle()
            bookmark(saved = true, expected = true)
            rig.close(owner)
        }
    }

    private companion object {
        const val NOW = 0L
        const val FIRST = 0
        const val ONE = 1
    }
}
