package studio.engine.query

import studio.engine.phone.ExamSample
import studio.engine.vm.Input
import studio.engine.vm.Vm
import studio.engine.world.World
import studio.kernel.AssetId
import studio.kernel.PhoneId
import studio.script.model.ir.DetailTarget
import studio.script.model.ir.Target
import studio.script.model.story.LockDef
import studio.script.model.story.Photo
import studio.script.model.story.PhotoTable
import kotlin.test.Test
import kotlin.test.assertEquals

/** The robot stands at a question with a strange phone in its hand. */
internal class InHandPicturesTest {
    private val gate = AssetId("gate")

    /** Whether the robot has the picture of this phone in its hand at the first question. */
    private fun holds(lock: LockDef?): Boolean {
        val photos = PhotoTable(emptyList(), listOf(Photo(gate, ExamSample.spare)))
        val pack = ExamSample.episode(lock = lock, photos = photos)
        val start = World.start(ExamSample.title, pack)
        return InHand(ExamSample.title, pack, start).after(Vm.run(pack, start)).holds(DetailTarget(gate, "made"))
    }

    /** Behind the glass that asks for a code nobody opens a gallery. */
    @Test
    fun aLockedPhoneShowsNoPicture() {
        assertEquals(listOf(true, false), listOf(null, ExamSample.lock()).map(::holds))
    }

    /** At the first question he holds the spare phone, at the second one his own again. Each has its own gallery and chats. */
    @Test
    fun eachQuestionSeesOnlyThePhoneInHisHand() {
        val made = DetailTarget(gate, "made")
        assertEquals(listOf(true, false), atBoth(made, ExamSample.spare), "in the gallery of the spare one")
        assertEquals(listOf(false, true), atBoth(made, ExamSample.own), "in his own gallery")
        assertEquals(
            listOf(true, false),
            atBoth(DetailTarget(ExamSample.picture.id, "made")),
            "in a chat of the spare one",
        )
    }

    /** Whether he has it at each of the two questions, while the picture lies on [phone]. */
    private fun atBoth(
        target: Target,
        phone: PhoneId = ExamSample.spare,
    ): List<Boolean> {
        val pack = ExamSample.episode(photos = PhotoTable(emptyList(), listOf(Photo(gate, phone))))
        val start = World.start(ExamSample.title, pack)
        val first = Vm.run(pack, start)
        val there = InHand(ExamSample.title, pack, start).after(first)
        val opens = Vm.apply(pack, first.world, Input.Submit(FIRST, Target.Text(ExamSample.RIGHT)))
        return listOf(there, there.after(checkNotNull(opens.getOrNull()))).map { it.holds(target) }
    }

    private companion object {
        const val FIRST = 0
    }
}
