package studio.app.audit

import org.junit.Assert.*
import org.junit.Test
import studio.app.audit.GoldenCensus.Audit
import studio.app.audit.GoldenCensus.AuditKind
import studio.app.audit.GoldenCensus.Change
import studio.app.audit.GoldenCensus.Golden
import studio.app.audit.GoldenCensus.Inventory
import studio.app.audit.GoldenCensus.Problem
import studio.app.audit.GoldenCensus.Profile
import studio.app.audit.GoldenCensus.Registration
import studio.app.audit.GoldenCensus.Screen
import studio.app.audit.GoldenCensus.Snapshot
import studio.app.audit.GoldenCensus.Source
import studio.app.audit.GoldenCensus.Theme.*
import studio.app.audit.GoldenCensus.inspect

private val alpha = Screen("alpha", "shared")
private val legacy = Screen("alpha", "archive")
private val beta = Screen("beta", "shared")
private val revision = Snapshot(30)
private val matrix = listOf(
    Registration(beta, setOf("base", "button"), true),
    Registration(legacy, setOf("base"), false),
    Registration(alpha, setOf("base", "panel"), true)
)
private val history = listOf(Change("base", 20), Change("button", 11), Change("panel", 24))
private val pictures = listOf(
    Golden("a", Profile(alpha, "rest", LIGHT, 100, "en"), 24),
    Golden("b", Profile(alpha, "rest", DARK, 180, "hi"), 25),
    Golden("c", Profile(alpha, "busy", LIGHT, 180, "hi"), 26),
    Golden("d", Profile(legacy, "rest", LIGHT, 100, "en"), 21),
    Golden("e", Profile(legacy, "rest", DARK, 100, "en"), 21),
    Golden("f", Profile(beta, "rest", LIGHT, 100, "en"), 23),
    Golden("g", Profile(beta, "rest", DARK, 100, "en"), 23)
)
private fun fixture(
    registry: List<Registration> = matrix,
    changed: List<Change> = history,
    captures: List<Golden> = pictures,
    largeText: Set<Screen> = setOf(alpha, beta),
    script: Set<Screen> = setOf(alpha, beta)
) = Inventory(
    Source(revision, registry),
    Source(revision, changed),
    Source(revision, captures),
    Audit(revision, AuditKind.LARGE_TEXT, largeText),
    Audit(revision, AuditKind.SCRIPT, script)
)

private val example = fixture()

private fun reject(input: Inventory, vararg expected: Problem) {
    val result = inspect(revision, input)
    assertNull("An invalid inventory must not produce a passing table", result.table)
    assertEquals(expected.toList(), result.problems)
}

class GoldenCensusTest {
    @Test fun moduleCountsUseDistinctScreenScenesAndAllCaptureProfiles() {
        val result = inspect(revision, example)
        assertTrue(result.problems.isEmpty())
        val expected = """
            | Module | Screens | Scenes | Goldens | Themes | Font scales | Languages | Large text | Script |
            | --- | ---: | ---: | ---: | --- | --- | --- | ---: | ---: |
            | alpha | 2 | 3 | 5 | DARK=2, LIGHT=3 | 100%=3, 180%=2 | en=3, hi=2 | 1/1 | 1/1 |
            | beta | 1 | 1 | 2 | DARK=1, LIGHT=1 | 100%=2 | en=2 | 1/1 | 1/1 |
        """.trimIndent() + "\n"
        assertEquals(expected, result.table)
        println("synthetic valid table")
        print(result.table)
    }

    @Test fun newerLightVariantCannotHideStaleCaptureOfChangedDependency() {
        reject(fixture(changed = history.dropLast(1) + Change("panel", 25)),
            Problem("stale", alpha, "a/panel"))
    }

    @Test fun sharedComponentChangeInvalidatesEveryOlderDependentCapture() {
        reject(fixture(changed = history.drop(1) + Change("base", 24)),
            Problem("stale", legacy, "d/base"), Problem("stale", legacy, "e/base"),
            Problem("stale", beta, "f/base"), Problem("stale", beta, "g/base"))
    }

    @Test fun unknownChangeAndFutureRecordingCannotProveFreshness() {
        val captures = pictures.map { if (it.id == "a") it.copy(recorded = 31) else it }
        reject(fixture(changed = history.filterNot { it.component == "button" }, captures = captures),
            Problem("unknown revision", beta, "button"),
            Problem("invalid recording revision", alpha, "a"))
    }

    @Test fun twoLegitimateLightProfilesStillLeaveDarkMissing() {
        reject(fixture(captures = pictures.filterNot { it.id == "b" }),
            Problem("missing theme", alpha, "DARK"))
    }

    @Test fun duplicateLightProfileWithFreshIdCannotReplaceDark() {
        val replacement = pictures.first().copy(id = "replacement", recorded = 30)
        val captures = pictures.map { if (it.id == "b") replacement else it }
        reject(fixture(captures = captures),
            Problem("duplicate profile", alpha, "replacement"),
            Problem("missing theme", alpha, "DARK"))
    }

    @Test fun oneCaptureIdentifierCannotBeCountedUnderBothThemes() {
        val captures = pictures.map { if (it.id == "g") it.copy(id = "f") else it }
        reject(fixture(captures = captures), Problem("reused capture", beta, "f"))
    }

    @Test fun registeredScreenWithNoCapturesCannotBorrowOtherModulesScreen() {
        reject(fixture(captures = pictures.filterNot { it.profile.screen == beta }),
            Problem("missing theme", beta, "LIGHT"), Problem("missing theme", beta, "DARK"))
    }

    @Test fun unregisteredCapturesAndDuplicateRegistrationsCannotInflateTable() {
        reject(fixture(registry = matrix.drop(1) + matrix.last()),
            Problem("duplicate registration", alpha, "shared"),
            Problem("unregistered screen", beta, "f"), Problem("unregistered screen", beta, "g"),
            Problem("unregistered audit", beta, "shared"))
    }

    @Test fun largeScaleAndLanguageVariantsAreNotAuditMembership() {
        reject(fixture(largeText = setOf(beta, legacy), script = setOf(beta, legacy)),
            Problem("missing audit", alpha, "large text"), Problem("missing audit", alpha, "script"))
    }

    @Test fun missingAuditKindsAreTrackedSeparatelyPerModule() {
        reject(fixture(largeText = setOf(alpha), script = setOf(beta)),
            Problem("missing audit", beta, "large text"), Problem("missing audit", alpha, "script"))
    }

    @Test fun emptyRegistryCannotPassByVacuousCoverage() {
        assertThrows(IllegalArgumentException::class.java) {
            inspect(revision, fixture(registry = emptyList(), captures = emptyList()))
        }
    }

    @Test fun everySourceMustBelongToTheIndependentlyExpectedSnapshot() {
        val older = Snapshot(revision.revision)
        val mixed = listOf(
            example.copy(registry = example.registry.copy(snapshot = older)),
            example.copy(changes = example.changes.copy(snapshot = older)),
            example.copy(captures = example.captures.copy(snapshot = older)),
            example.copy(largeText = example.largeText.copy(snapshot = older)),
            example.copy(script = example.script.copy(snapshot = older))
        )
        for (candidate in mixed) assertThrows(IllegalArgumentException::class.java) { inspect(revision, candidate) }
        assertThrows(IllegalArgumentException::class.java) { inspect(older, example) }
    }

    @Test fun duplicatedAuditCannotStandInForTheOtherEvenWhenBothAreEmpty() {
        val legacyRows = matrix.map { it.copy(added = false) }
        val input = fixture(registry = legacyRows, largeText = emptySet(), script = emptySet())
        assertTrue(inspect(revision, input).table!!.contains("| n/a | n/a |"))
        assertThrows(IllegalArgumentException::class.java) { inspect(revision, input.copy(script = input.largeText)) }
        val stale = input.script.copy(snapshot = Snapshot(30))
        assertThrows(IllegalArgumentException::class.java) { inspect(revision, input.copy(script = stale)) }
    }

    @Test fun conflictingChangesCannotBeResolvedByLastWriterWins() {
        val stale = Change("panel", 30)
        for (rows in listOf(history + stale, listOf(stale) + history)) {
            assertThrows(IllegalArgumentException::class.java) { inspect(revision, fixture(changed = rows)) }
        }
    }

    @Test fun malformedMetadataCannotReachTheMarkdownTable() {
        val first = pictures.first().profile
        for (profile in listOf(first.copy(language = "en|hi"), first.copy(fontPercent = 0), first.copy(scene = ""))) {
            val input = fixture(captures = pictures.drop(1) + pictures.first().copy(profile = profile))
            assertThrows(IllegalArgumentException::class.java) { inspect(revision, input) }
        }
        for (bad in listOf(-1L, 31L)) {
            val input = fixture(changed = history.drop(1) + Change("base", bad))
            assertThrows(IllegalArgumentException::class.java) { inspect(revision, input) }
        }
    }

    @Test fun rowOrderCannotAlterTheTable() {
        val permuted = fixture(matrix.reversed(), history.reversed(), pictures.reversed())
        assertEquals(inspect(revision, example).table, inspect(revision, permuted).table)
    }

    @Test fun reportsRetainEvidenceAcrossMutations() {
        val captures = pictures.toMutableList()
        val input = fixture(captures = captures)
        val good = inspect(revision, input)
        captures.clear()
        val bad = inspect(revision, input)
        assertThrows(UnsupportedOperationException::class.java) { (bad.problems as MutableList).clear() }
        captures.addAll(pictures)
        assertEquals(6, bad.problems.size)
        assertNull(bad.table)
        assertTrue(good.problems.isEmpty())
        assertEquals(inspect(revision, example).table, good.table)
    }

    @Test fun callerComparatorCannotImplyAnAuditOfTheSameNameInAnotherModule() {
        val byName = sortedSetOf(compareBy<Screen> { it.name }, alpha)
        assertTrue(beta in byName)
        reject(fixture(largeText = byName, script = byName),
            Problem("missing audit", beta, "large text"), Problem("missing audit", beta, "script"))
    }
}
