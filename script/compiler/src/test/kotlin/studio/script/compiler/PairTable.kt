package studio.script.compiler

import org.junit.rules.TemporaryFolder
import studio.kernel.Problem
import kotlin.test.assertEquals

/** One question that takes any two of some proofs, after whatever stood in the [chats] before. */
internal class PairTable(
    private val temp: TemporaryFolder,
) {
    fun room(
        chats: String,
        proofs: List<String>,
        binding: String = "",
        earlier: Pair<String, String>? = null,
    ): Room {
        val number = if (earlier == null) FIRST else SECOND
        val story = STORY.replace("NUMBER", "$number").replace("CHATS", chats.trimIndent())
        val chain = BINDING.replace("PROOFS", proofs.joinToString()) + "\n" + binding.trimIndent()
        val folder = temp.newFolder().toPath()
        return if (earlier == null) {
            Room.of(folder, story, chain)
        } else {
            Room.of(folder, earlier.first, earlier.second, story to chain)
        }
    }

    /** Whether the two make a pair that carries the claim. */
    fun twoVoices(
        chats: String,
        one: String,
        other: String,
        binding: String = "",
    ): Boolean {
        val room = room(chats, listOf(one, other), binding)
        if (room.problems.any { ONE_VOICE in it.message }) return false
        assertEquals(emptyList(), room.problems.map(Problem::message))
        assertEquals(FIRST, pairs(room))
        return true
    }

    fun pairs(room: Room): Int =
        room.pack.interactions
            .last()
            .options
            .first()
            .targets.size

    companion object {
        private const val FIRST = 1
        private const val SECOND = 2
        const val ONE_VOICE = "no 2 of these have different voices"

        fun hearing(voices: String): String = SITTING.replace("VOICES", voices)

        private val STORY =
            """
            = EP NUMBER | One | 29 Feb 2028 | A dull loan and a sentence that goes from hand to hand.
            @ Nell
            09:58 Nell: Good morning.
            CHATS
            * 11:00 · You are at Room One · two chairs
            ? What carries it?
            - [ok] Two of these => A clock ticks.
            - [x] Nothing => A clock ticks.
            * The bench rises
            ! 11:09 · Chats · One new message.
            """.trimIndent()
        private val BINDING =
            """
            [[choice]]
            at = "What carries it?"
            present = "tool"
            tool = "chain"
            resolve = "commit"
            [[choice.claim]]
            id = "shut"
            from = 'message(nell, "Good")'
            [[choice.option]]
            at = "Two of these"
            targets = ['chain(shut, 2, PROOFS)']
            """.trimIndent()
        private val SITTING =
            """
            [sittings.first]
            name = "First sitting"
            kind = "hearing"
            from = 'event("All rise")'
            until = 'event("The bench rises")'
            voices = { VOICES }
            seats = [{ who = "ash", role = "For the clerk", side = "ours" }]
            moves = [{ at = "What carries it?", kind = "chain", voices = 2 }]
            degrees = [{ id = "open", words = "Put off." }]
            """.trimIndent()
    }
}
