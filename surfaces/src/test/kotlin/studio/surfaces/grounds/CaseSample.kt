package studio.surfaces.grounds

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.IntSize
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import studio.engine.query.Cases
import studio.engine.query.OptionView
import studio.kernel.AssetId
import studio.kernel.ContactId
import studio.kernel.PinId
import studio.kernel.ThreadId
import studio.kernel.TitleId
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.TitleManifest
import studio.script.model.Words
import studio.script.model.ir.AssetRef
import studio.script.model.ir.ClaimId
import studio.script.model.ir.Target
import studio.script.model.pack.TitlePack
import studio.surfaces.cross.EvidenceRow
import studio.ui.kit.LocalStudioLexicon
import studio.ui.phone.plugin.PhoneImage
import studio.ui.phone.plugin.PhotoSlot
import studio.ui.phone.plugin.TitlePictures
import studio.ui.testkit.Shot
import studio.ui.testkit.ShotConfig
import studio.ui.testkit.matrix

/** The case of the small title of this phase, with papers that a phone really holds. */
internal object CaseSample {
    private const val ONE = 1
    private const val NORMAL = 1f
    const val THREE = 3
    private val listener = Contact(ContactId("olm"), "Olm")
    private val photo = AssetRef("corridor", "image", false)
    private val exhibits =
        listOf(
            "A key tag" to "Tag of the cupboard.",
            "Sign-in sheet" to "Wick out at 18.40.",
            "Corridor photo" to "One lamp still on.",
            "A bus ticket" to "Stamped 18.12.",
            "List of keys" to "Who had which key.",
        ).mapIndexed { index, (name, words) ->
            val id = "P${index.inc()}"
            val row = EvidenceRow("pin:$id", Target.Pin(PinId(id)), name)
            PaperSight(row, words, index.inc(), photo.takeIf { "photo" in name })
        }
    private val messages =
        listOf("The bus was late, so I stood there.", "It is in my drawer.", "Somebody left the lamp on.").map {
            PaperSight(EvidenceRow("message:$it", Target.Message(ThreadId("tarn"), it), "Tarn · $it"))
        }
    val papers = exhibits.take(THREE) + messages + exhibits.drop(THREE)
    val sentences =
        persistentListOf(
            Cases.Sentence(ClaimId("wick"), "Wick opened it with the second key."),
            Cases.Sentence(ClaimId("tarn"), "Tarn never went home that evening."),
            Cases.Sentence(ClaimId("lock"), "Nobody broke the lock."),
        )

    /** The photograph of a contact. */
    val FACE = AssetId("face")
    val pictures = TitlePictures(title(), Swatch)

    fun table(
        papers: Int = 0,
        sentences: PersistentList<Cases.Sentence> = persistentListOf(),
        chosen: ClaimId? = null,
        stage: Stage = Stage.Open,
        offers: List<String> = emptyList(),
    ): CaseSight {
        val shown = this.papers.take(papers).toPersistentList()
        val words = "Wick opened it with the second key."
        val asked = if (sentences.isEmpty()) words else "So who could open it after six?"
        val ways = offers.mapIndexed { index, label -> OptionView(index, label, false) }.toPersistentList()
        val strange = ((stage as? Stage.Refused)?.weak as? Cases.Weak.Foreign)?.paper
        val laid = Laid(chosen, shown.map { it.target }.toPersistentList(), stage, strange)
        return CaseSight(listener, Cases.Board(listener.name, asked, sentences, persistentListOf()), laid, shown, ways)
    }

    @Composable
    fun Words(
        language: String,
        content: @Composable () -> Unit,
    ) {
        val lexicon = remember(language) { Words.of(language) }
        CompositionLocalProvider(LocalStudioLexicon provides lexicon, content = content)
    }

    /** On a small phone, in both lights, once with ordinary and once with large Hindi letters. */
    fun look(
        name: String,
        content: @Composable () -> Unit,
    ) {
        for ((language, scale) in listOf("en" to NORMAL, "hi" to ShotConfig.ACCESSIBLE_FONT)) {
            Shot.matrix("$name-$language", scales = listOf(scale), devices = listOf(ShotConfig.PhoneSmall)) {
                Words(language, content)
            }
        }
    }

    private fun title(): TitlePack {
        val manifest = TitleManifest(TitleId("sample"), "A", ONE, ONE, seasons = emptyList())
        val cast = Cast(listOf(listener), emptyList())
        return TitlePack(
            manifest,
            cast,
            emptyMap(),
            CatalogEntry.from(manifest),
            emptyMap(),
            mapOf(FACE.value to "face"),
            false,
        )
    }

    /** A picture without a file: a dark corridor with a lamp at its end. */
    private object Swatch : PhotoSlot {
        private val lamp = Brush.radialGradient(listOf(Color.LightGray, Color.DarkGray))

        override fun thumbnailSize(bounds: IntSize) = bounds

        override fun viewerSize(
            window: IntSize,
            source: IntSize,
        ) = window

        override suspend fun prefetchViewer(
            asset: AssetRef,
            sizePx: IntSize,
        ) = Unit

        override fun prefetch(
            asset: AssetRef,
            sizePx: IntSize,
        ) = Unit

        @Composable
        override fun Image(
            asset: PhoneImage,
            sizePx: IntSize,
            modifier: Modifier,
            contentDescription: String?,
        ) = Box(modifier.background(lamp))
    }
}
