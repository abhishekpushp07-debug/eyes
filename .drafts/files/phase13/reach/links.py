from pathlib import Path
for variant, target, accessor in (('17', '18', 'it.id'), ('staged/17', 'sessionA18', 'it.entry.id')):
    path = Path('app/src/main/kotlin/studio/app/RootHost.kt')
    source = (Path('boundary') / variant / path).read_text()
    assert 'current.value !== selection' in source
    if variant == 'staged/17':
        source = source.replace('            preferences.value = preferences.value.restricted()\n','')
    start = source.index('            when {\n                exiting || current.value !== selection')
    end = source.index('            loaded.value = data', start)
    source = source[:start] + '''            if (!exiting && current.value === selection && previous == null) {
                routeStartup(link, data, restore)
            }
''' + source[end:]
    start = source.index('    private suspend fun selectPage')
    end = source.index('    fun open(', start)
    source = source[:start] + '''    private fun routeStartup(
        link: TitleLink?,
        data: StartupData,
        restore: TitleId?,
    ) {
        when {
            data.catalog.getOrNull() == null -> current.value = RootState.Hub()
            link != null && soloTitle == null -> selectPage(link, data)
            restore != null && data.restored == null -> current.value = RootState.Hub("Title not installed")
            restore != null -> boot(restore)
        }
    }

    private fun selectPage(
        link: TitleLink,
        startup: StartupData,
    ) {
        val installed = startup.catalog.getOrNull()?.map { ACCESSOR }
        val destination = installed?.let { link.resolve(it) }
        detail.value = (destination as? LinkDestination.TitleScreen)?.link?.id
        current.value = RootState.Hub((destination as? LinkDestination.Hub)?.message)
    }

'''.replace("ACCESSOR", accessor) + source[end:]
    dest = Path('reach') / target / path
    dest.parent.mkdir(parents=True, exist_ok=True)
    dest.write_text(source)
    solo = source.replace('RootState.restore(soloTitle?.value ?: savedId)','initialRoot(soloTitle, savedId)').replace('data.catalog.getOrNull() == null -> current.value = RootState.Hub()', 'data.catalog.getOrNull() == null -> current.value = unavailableLibrary(soloTitle)')
    (Path('reach')/target.replace('18','20')/path).write_text(solo)
