from pathlib import Path
base='app/src/hubTest/kotlin/studio/app/HubCatalogDatesTest.kt'
helper='''
    /** Install only catalog data. The hub must display dates even without an episode file. */
    private fun installCatalog(id: TitleId) {
        val directory = File(RuntimeEnvironment.getApplication().filesDir, "titles/${id.value}")
        directory.mkdirs()
        for (file in listOf("index.json", "title.pack", "catalog.days")) {
            File(directory, file).writeBytes(Fixtures.bytes("build/titles/${id.value}/$file"))
        }
    }
'''
for version in ('date','date-integrated'):
    target=Path('reach')/version/base
    source=target if version=='date' else Path('reach/date-extra')/base
    s=source.read_text().replace('import studio.kernel.Outcome','import studio.kernel.Outcome\nimport studio.kernel.TitleId').replace('import studio.testkit.TestDispatchers','import studio.testkit.Fixtures\nimport studio.testkit.TestDispatchers').replace('import kotlin.test.assertEquals','import java.io.File\nimport kotlin.test.assertEquals')
    s=s.replace('    private companion object {',helper.strip('\n')+'\n\n    private companion object {')
    if version=='date':
        s=s.replace('            val catalog = assertNotNull(packs.catalog().getOrNull())','            installCatalog(MINI_ID)\n            val catalog = assertNotNull(packs.catalog().getOrNull())')
    else:
        s=s.replace('            val bridge = host.hubSource(Startup(graph).load(null))\n            val id = referenceId()', '            val id = referenceId()\n            installCatalog(id)\n            val bridge = host.hubSource(Startup(graph).load(null))')
        s=s.replace('val pack = assertNotNull(packs.episode(key).getOrNull())','val pack = assertNotNull(TestPacks(listOf(id)).episode(key).getOrNull())')
        s=s.replace('            val position = CurrentEpisode(', '            val position =\n                CurrentEpisode(')
    target.write_text(s)
