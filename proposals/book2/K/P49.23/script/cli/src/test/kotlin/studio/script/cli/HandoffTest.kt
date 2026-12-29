package studio.script.cli

import java.util.concurrent.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import studio.script.cli.Handoff.Audience
import studio.script.cli.Handoff.Diff
import studio.script.cli.Handoff.Ids
import studio.script.cli.Handoff.Kind
import studio.script.cli.Handoff.Revision

class HandoffTest {
    private val writer = listOf("--to", "writer")
    private val builder = listOf("--to", "builder")

    private class Fixture : Handoff.Inputs {
        override var revision = Revision()
        val expected = mapOf(
            Kind.WRITING to listOf("w2", "w1"),
            Kind.ART to listOf("a2", "a1"),
            Kind.VOICE_AND_SOUND to listOf("v1"),
            Kind.TRANSLATION to listOf("t1"),
            Kind.MODELS to emptyList(),
            Kind.STORE_TEXTS to listOf("s1"),
            Kind.PACE to listOf("e2", "e1"),
            Kind.STORYBOARDS to listOf("e1", "e2"),
            Kind.CHANGED_SCRIPTS to listOf("c1"),
            Kind.ANSWERS to listOf("r1"),
            Kind.DIFF to listOf("tag1"),
        ).mapValues { (kind, ids) -> Ids(revision, kind, ids) }.toMutableMap()
        val listed = expected.mapValues { (_, batch) ->
            Ids(revision, batch.kind, batch.values.reversed())
        }.toMutableMap()
        var scans: Ids? = Ids(revision, Kind.ART, listOf("a1"))
        var writing: Ids? = Ids(revision, Kind.WRITING, listOf("w2"))
        var diff: Diff? = Diff(revision, "tag1", true)
        var current: () -> Boolean = { true }
        val reads = mutableListOf<Audience>()
        val handoff = Handoff { this }

        override fun expected(kind: Kind) = expected[kind].also { reads += kind.audience }
        override fun listed(kind: Kind) = listed[kind].also { reads += kind.audience }
        override fun paperWriting() = writing.also { reads += Audience.WRITER }
        override fun paperScans() = scans.also { reads += Audience.WRITER }
        override fun diff() = diff.also { reads += Audience.BUILDER }
        override fun current() = current.invoke()
    }

    @Test fun writerCountsMatchEveryListIncludingZeroAndSharedScansCountOnce() {
        val f = Fixture()
        val index = assertNotNull(f.handoff.index(writer))
        assertEquals(Audience.WRITER, index.audience)
        assertEquals(setOf(Audience.WRITER), f.reads.toSet())
        assertNull(index.seasonBreak)
        assertEquals(
            mapOf(
                Kind.WRITING to 2, Kind.ART to 2, Kind.VOICE_AND_SOUND to 1, Kind.TRANSLATION to 1,
                Kind.MODELS to 0, Kind.STORE_TEXTS to 1, Kind.PACE to 2, Kind.STORYBOARDS to 2,
            ),
            index.counts,
        )
        assertEquals(index.counts, index.lists.mapValues { it.value.size })
        for ((kind, ids) in index.lists) assertEquals(f.expected.getValue(kind).values.sorted(), ids)
    }

    @Test fun builderKeepsExplicitBreakAndRequiresLastTagEvidence() {
        val f = Fixture()
        val index = assertNotNull(f.handoff.index(builder))
        assertEquals(Audience.BUILDER, index.audience)
        assertEquals(setOf(Audience.BUILDER), f.reads.toSet())
        assertEquals(setOf(Kind.DIFF, Kind.CHANGED_SCRIPTS, Kind.ANSWERS), index.lists.keys)
        assertEquals(true, index.seasonBreak)
        f.diff = Diff(f.revision, "tag1", false)
        assertEquals(false, assertNotNull(f.handoff.index(builder)).seasonBreak)
        for (diff in listOf(null, Diff(Revision(), "tag1", false), Diff(f.revision, "tag2", true))) {
            f.diff = diff
            assertNull(f.handoff.index(builder))
        }
    }

    @Test fun missingOrDuplicateEvidenceFailsEvenForAnExplicitlyEmptyKind() {
        for (kind in Kind.entries) {
            val args = if (kind.audience == Audience.WRITER) writer else builder
            val f = Fixture()
            for (source in listOf(f.expected, f.listed)) {
                val original = source.remove(kind)!!
                assertNull(f.handoff.index(args))
                source[kind] = Ids(f.revision, kind, listOf("repeat", "repeat"))
                assertNull(f.handoff.index(args))
                source[kind] = original
            }
        }
    }

    @Test fun missingExtraOrSubstitutedArtFailsAndPaperSourcesMustReconcile() {
        val f = Fixture()
        val original = f.listed.getValue(Kind.ART)
        for (ids in listOf(listOf("a1"), listOf("a1", "a2", "a3"), listOf("a1", "a3"), listOf("a1", "a2", "a2"))) {
            f.listed[Kind.ART] = Ids(f.revision, Kind.ART, ids)
            assertNull(f.handoff.index(writer))
        }
        f.listed[Kind.ART] = original
        for (ids in listOf(null, listOf("a3"), listOf("a1", "a1"))) {
            f.scans = ids?.let { Ids(f.revision, Kind.ART, it) }
            assertNull(f.handoff.index(writer))
        }
        f.scans = Ids(f.revision, Kind.ART, emptyList())
        f.writing = Ids(f.revision, Kind.WRITING, listOf("w3"))
        assertNull(f.handoff.index(writer))
    }

    @Test fun oneOccurrenceOneKindAndCurrentAtEnd() {
        val f = Fixture()
        val kind = Kind.MODELS
        f.listed[kind] = Ids(Revision(), kind, emptyList())
        assertNull(f.handoff.index(writer))
        f.listed[kind] = Ids(f.revision, Kind.ANSWERS, emptyList())
        assertNull(f.handoff.index(writer))
        f.listed[kind] = f.expected.getValue(kind)
        f.current = { false }
        assertNull(f.handoff.index(writer))
        f.current = {
            f.revision = Revision()
            true
        }
        assertNull(f.handoff.index(builder))
    }

    @Test fun paceAndStoryboardsNeedSameNonemptyEpisodes() {
        val f = Fixture()
        for (kind in listOf(Kind.PACE, Kind.STORYBOARDS)) {
            f.listed[kind] = Ids(f.revision, kind, emptyList())
            f.expected[kind] = f.listed.getValue(kind)
            assertNull(f.handoff.index(writer))
        }
    }

    @Test fun noPathsAndNoUnknownAudience() {
        val unopened = Handoff { throw AssertionError() }
        for (args in listOf(emptyList(), listOf("writer"), listOf("--to", "other"), writer + "docs/file")) {
            assertNull(unopened.index(args))
        }
        val f = Fixture()
        val kind = Kind.MODELS
        for (id in listOf("", "../x", "x/y", "x\ny", "x".repeat(49))) {
            f.listed[kind] = Ids(f.revision, kind, listOf(id))
            f.expected[kind] = f.listed.getValue(kind)
            assertNull(f.handoff.index(writer))
        }
    }

    @Test fun unavailableOrThrowingSourcesYieldNothingAndCancellationPropagates() {
        assertNull(Handoff { null }.index(writer))
        val f = Fixture()
        f.current = { error("unavailable") }
        assertNull(f.handoff.index(writer))
        f.current = { throw CancellationException() }
        assertFailsWith<CancellationException> { f.handoff.index(writer) }
    }
}
