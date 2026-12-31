package studio.script.compiler

import studio.script.compiler.bind.Binder
import studio.script.compiler.lower.Lowering
import studio.script.compiler.read.ManifestReader
import studio.script.compiler.resolve.SeasonAssembler
import studio.script.model.ir.Body
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.Op
import studio.script.model.ir.Presentation
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.deleteRecursively
import kotlin.io.path.writeText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** One small title that writes speech in quotes, from its files to its pack. */
@OptIn(kotlin.io.path.ExperimentalPathApi::class)
@Suppress("MagicNumber")
internal class QuotedSpeechTest {
    @Test
    fun aTitleThatWritesSpeechInQuotesSaysThoseAnswersOnly() {
        val pack = compile("quotedSpeech = true")
        val said = pack.interactions.map { question -> question.options.map { it.say } }
        assertEquals(listOf(listOf("Hello."), listOf("Hello.", null), listOf("Good day.", null)), said)
        assertEquals(
            listOf(Presentation.REPLY, Presentation.CARD, Presentation.CARD),
            pack.interactions.map { it.present },
        )
        assertEquals(
            "\"Hello.\"",
            pack.interactions
                .first()
                .options
                .single()
                .label,
        )
    }

    @Test
    fun quotesThatAKeyboardHasBentAreQuotesToo() {
        for ((open, close) in listOf("“" to "”", "„" to "“", "”" to "”")) {
            val bent = STORY.replace(Regex("\"([^\"]+)\""), "$open$1$close")
            val pack = compile("quotedSpeech = true", bent)
            assertEquals(said(compile("quotedSpeech = true")), said(pack))
            assertEquals(compile("quotedSpeech = true").ops, pack.ops)
        }
    }

    /** In a title without the switch a quote behind a colon is what he says, however the keyboard bends it. */
    @Test
    fun aBentQuoteBehindAColonIsSaidToo() {
        for (quote in listOf("\"Good day.\"", "“Good day.”", "„Good day.“", "‟Good day.”")) {
            val story = STORY.replace("Put the phone away", "Answer: $quote")
            assertEquals(listOf(null, "Good day."), compile("", story).interactions[1].options.map { it.say }, quote)
        }
    }

    /** One quote is lost in typing, and nobody knows where the speech ends. */
    @Test
    fun aQuoteThatNeverEndsIsNobodysSpeech() {
        for (half in listOf("\"Good day.", "Good day.\"", "\"")) {
            val said = compile("quotedSpeech = true", STORY.replace("\"Good day.\"", half)).interactions.last()
            assertEquals(listOf(null, null), said.options.map { it.say }, half)
        }
    }

    /** Two quotes with a blank between them would send an empty bubble. */
    @Test
    fun blankWordsInQuotesAreNobodysSpeech() {
        val said = compile("quotedSpeech = true", STORY.replace("\"Good day.\"", "\"  \"")).interactions.last()
        assertEquals(listOf(null, null), said.options.map { it.say })
    }

    private fun said(pack: EpisodePack) =
        pack.interactions.map { question ->
            question.present to question.options.map { it.say }
        }

    @Test
    fun quotesUnderAToolOrAProofAreNobodysSpeech() {
        val pack = compile("quotedSpeech = true\ntools = { CLOCK = \"clock\" }", SHOWN)
        assertEquals(listOf(Presentation.TOOL, Presentation.PROOF), pack.interactions.map { it.present })
        assertEquals(setOf<String?>(null), pack.interactions.flatMap { it.options }.mapTo(mutableSetOf()) { it.say })
        assertEquals(
            setOf("\"Ten.\"", "\"The note.\""),
            pack.interactions.mapTo(mutableSetOf()) { it.options.first().label },
        )
    }

    @Test
    fun theOlderRuleStaysForATitleThatSaysNothing() {
        assertEquals(compile("").encode().toList(), compile("quotedSpeech = false").encode().toList())
        val said = compile("").interactions.map { question -> question.options.map { it.say } }
        assertEquals(listOf(listOf(null), listOf(null, null), listOf(null, null)), said)
    }

    @Test
    fun aFilmReachesThePackWithItsSeconds() {
        val media =
            compile("")
                .ops
                .filterIsInstance<Op.Say>()
                .map { it.body }
                .filterIsInstance<Body.Media>()
        assertEquals(listOf(Body.Media("video", seconds = FILM_SECONDS, caption = "the gate")), media)
    }

    private fun compile(
        vocab: String,
        story: String = STORY,
    ): EpisodePack {
        val folder = Files.createTempDirectory("quoted")
        try {
            write(folder, vocab, story)
            val source = assertNotNull(ManifestReader.read(folder).getOrNull())
            val tree = Binder.bind(source, SeasonAssembler.assemble(source, source.manifest.seasons.single()))
            assertEquals(emptyList(), tree.problems)
            return assertNotNull(Lowering.lower(source, tree, tree.episodes.single()).getOrNull()).pack
        } finally {
            folder.deleteRecursively()
        }
    }

    private fun write(
        folder: Path,
        vocab: String,
        story: String,
    ) {
        val season = folder.resolve("seasons/s1").createDirectories()
        folder.resolve("title.toml").writeText("$TITLE[vocab]\n$vocab\n$APPS")
        folder.resolve("cast.toml").writeText(CAST)
        season.resolve("e1.story").writeText(story)
    }

    private companion object {
        const val FILM_SECONDS = 84
        const val TITLE = """id = "quoted"
name = "Quoted"
version = 1
engineApi = 1
[[seasons]]
id = "s1"
name = "One"
episodes = [{ id = "e1", number = 1, file = "e1.story" }]
"""
        const val APPS = """[[apps]]
id = "chat"
kind = "chat"
label = "Chat"
"""
        const val CAST = """[[contacts]]
id = "me"
name = "ME"
kind = "ME"
[[contacts]]
id = "guest"
name = "Guest"
kind = "PERSON"
[[threads]]
id = "guest"
written = "Guest"
title = "Guest"
kind = "CHAT"
host = "chat"
members = ["me", "guest"]
"""
        const val SHOWN = """= EP 1 | Quoted | 1 Jan 2030 | A short day at the front desk, made up.
@ Guest
10:00 Guest: When was it, and how do you know?
+ P01 | A note | It says ten.
? CLOCK · When was it?
- [ok] "Ten." => That fits.
- [x] "Nine." => Too early.
? Show how you know.
- [pin P01] "The note." => Guest: "Fine."
! 23:00 · Guest · See you tomorrow
"""
        const val STORY = """= EP 1 | Quoted | 1 Jan 2030 | A short day at the front desk, made up.
@ Guest
10:00 Guest: [video, 1.24] the gate
? What now?
- [ok] "Hello." => Guest: "Hello."
? And then?
- [ok] "Hello." => Guest: "Hello."
- [ok] Put the phone away => It lies on the desk.
* Face to face at the desk
? What do you say?
- [ok] "Good day." => They nod.
- [ok] Wait => Nobody moves.
! 23:00 · Guest · See you tomorrow
"""
    }
}
