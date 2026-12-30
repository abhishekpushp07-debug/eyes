package studio.apps.files.calls

import studio.kernel.AppId
import studio.kernel.ContactId
import studio.kernel.SeasonId
import studio.kernel.StoryDate
import studio.kernel.TitleId
import studio.script.model.AppDef
import studio.script.model.Cast
import studio.script.model.CatalogEntry
import studio.script.model.Contact
import studio.script.model.ContactKind
import studio.script.model.TitleManifest
import studio.script.model.ir.EpisodePack
import studio.script.model.ir.FileContent
import studio.script.model.ir.FileDef
import studio.script.model.ir.FileDetails
import studio.script.model.ir.FileDirectory
import studio.script.model.ir.FileFolder
import studio.script.model.ir.FileOrigin
import studio.script.model.ir.FileVisibility
import studio.script.model.ir.InteractionDef
import studio.script.model.ir.Op
import studio.script.model.ir.OpContext
import studio.script.model.ir.OptionDef
import studio.script.model.ir.PackHeader
import studio.script.model.ir.Presentation
import studio.script.model.ir.Resolution
import studio.script.model.pack.TitlePack

private val FILES = AppDef(AppId("files"), "files", "Files")
internal val inFiles = OpContext.InApp(FILES.id)
private const val QUESTION = 0
private val DATE = checkNotNull(StoryDate.parse("1 Jan 2030").getOrNull())
private val manifest = TitleManifest(TitleId("sample"), "A", ONE, ONE, seasons = emptyList(), apps = listOf(FILES))
private val season = SeasonId("s")
private val log = FileContent.Log("shop", FileOrigin(season, ONE))
internal val callLog = json(sixtyCalls.rows.map { "out ${it.cells[NUMBER_CELL]} 0:41 ${it.cells[TOWER]}" })

/** A phone with one paper in it: the sixty calls. */
internal val callTitle =
    TitlePack(
        manifest,
        Cast(listOf(Contact(ContactId("self"), "Me", kind = ContactKind.ME)), emptyList()),
        emptyMap(),
        CatalogEntry.from(manifest),
        emptyMap(),
        emptyMap(),
        false,
        files =
            FileDirectory(
                listOf(FileFolder("box", "Box")),
                listOf(FileDef(FILE, FileDetails("box", "Calls", DATE), log, FileVisibility.Always)),
            ),
    )
internal val callPack =
    EpisodePack(
        PackHeader(manifest.id, season, ONE, "", DATE, ""),
        listOf(Op.Enter(inFiles), Op.Ask(QUESTION)),
        listOf(InteractionDef(Presentation.CARD, null, Resolution.COMMIT, "?", null, listOf(OptionDef("Go on")))),
        direction = mapOf("log.shop" to callLog),
    )
