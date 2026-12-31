package studio.script.compiler.report

import org.junit.Test

class FileFieldsTest {
    private val path = "demo/e02.pack"
    private val roster = episodeRoster(listOf("demo" to 2))
    private val files = mapOf(path to byteArrayOf(1), "title.pack" to byteArrayOf(2))
    private val header = mapOf(
        "title" to "demo", "season" to "demo", "episode" to 2,
        "name" to "sample", "date" to "29 Feb 2024", "logline" to "",
    )
    private val origin = mapOf("season" to "demo", "episode" to 2)
    private val document = mapOf("type" to "document", "id" to "d", "origin" to origin, "lineCount" to 3)
    private val details = mapOf("name" to "Paper", "folder" to "a", "date" to "29 Feb 2024")
    private val paper = mapOf(
        "id" to "paper", "details" to details, "source" to document, "visibleFrom" to mapOf("type" to "always"),
    )
    private val sheet = paper + mapOf(
        "id" to "sheet", "source" to mapOf("type" to "log", "id" to "l", "origin" to origin),
        "visibleFrom" to mapOf("type" to "pin", "season" to "demo", "pin" to "p"),
    )
    private val pin = mapOf("id" to "p", "source" to "file(paper)", "grant" to "manual")
    private val expected = mapOf(path to mapOf(0 to FileGrant("paper", "p", "MANUAL")))

    private fun scan(
        row: Map<String, *> = paper,
        record: Map<String, *> = pin,
        bindings: Map<String, Map<Int, FileGrant>> = expected,
    ) = AssetsLedger.scanPackFields(files, roster, bindings) { name, _ ->
        if (name == path) {
            val grant = mapOf("type" to "grant", "pin" to "p", "mode" to "MANUAL")
            mapOf("header" to header, "ops" to listOf(grant), "direction" to mapOf("pin.0" to record))
        } else {
            val folders = listOf(mapOf("id" to "a", "name" to "Folder"))
            mapOf("files" to mapOf("folders" to folders, "files" to listOf(row, sheet)))
        }
    }

    @Test fun twoFileDirectoryAndBoundPinSurviveWithoutMutation() {
        check(scan().isEmpty())
        check(pin["source"] == "file(paper)" && paper["source"] == document && "date" in details)
    }

    @Test fun onlyTypedDirectoryFieldsQualify() {
        for (bad in listOf(
            paper - "source", paper + ("source" to "file(paper)"),
            paper + ("details" to details + ("date" to "29 Feb 2023")),
            paper + ("source" to document + ("origin" to origin + ("episode" to 3))),
            paper + ("source" to document + ("maker" to "private")),
            paper + ("other" to listOf(mapOf("source" to document))),
        )) check(scan(bad).isNotEmpty())
    }

    @Test fun onlyTheIndependentlyBoundPinQualifies() {
        check(scan(bindings = emptyMap()).isNotEmpty())
        check(scan(bindings = mapOf(path to mapOf(1 to FileGrant("paper", "p", "MANUAL")))).isNotEmpty())
        check(scan(record = pin + ("source" to "file(sheet)")).isNotEmpty())
        check(scan(record = pin + ("other" to listOf(mapOf("source" to "file(paper)")))).isNotEmpty())
        check(scan(record = pin + ("maker" to "private")).single().message == "Private asset field in episode pack")
    }

    @Test fun compareAllPathsBeforeDecoding() {
        check(roster == setOf(path))
        check(runCatching { episodeRoster(listOf("demo" to 2, "demo" to 2)) }.isFailure)
        var calls = 0
        for (bad in listOf(files - path, files + ("demo/e03.pack" to byteArrayOf()))) {
            check(AssetsLedger.scanPackFields(bad, roster) { _, _ -> calls++; null }.isNotEmpty())
        }
        check(calls == 0)
    }
}
