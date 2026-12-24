"""Dry-run staging layers from phase13, without mutating a checkout or starting a compiler."""
from pathlib import Path
def source_map(staged, end, solo):
    files={}
    for n in range(1,end+1):
        name=f'{n:02d}'
        for who in ('rules','boundary','lead','reach'):
            for variant in (['','staged'] if staged and who in {'rules','boundary'} else ['']):
                def load(base):
                    path=Path(base)/'app/src'
                    for file in path.glob('**/*.kt'):
                        files[str(file.relative_to(path))]=file
                load(Path(who)/variant/name)
            if who=='reach':
                if n==12: load(Path('reach')/('sessionA' if staged else 'standalone'))
                if staged and n in (18,20): load(Path('reach')/('sessionA'+name))
        if n==20:
            for filename in ['Library.kt','HubBridge.kt','SettingsSessionTest.kt']:
                srcset='main' if 'Test' not in filename else 'test'
                old=srcset+'/kotlin/studio/app/'+filename
                new=old.replace(srcset+'/','hub/' if srcset=='main' else 'hubTest/')
                files[new]=files.pop(old)
    use={'main','debug','test','testDebug'}
    if end>=20:
        use.update({'solo'} if solo else {'hub','hubTest'})
    return {key:path.read_text() for key,path in files.items() if key.split('/')[0] in use}
for staged in (False,True):
    for end in (12,14,17,18,20,24):
        for solo in ((False,True) if end>=20 else (False,)):
            sources=source_map(staged,end,solo)
            def code(file):
                matches=[t for p,t in sources.items() if p.endswith('/'+file+'.kt')]
                assert len(matches)==1, (file,len(matches))
                return matches[0]
            host=code('RootHost')
            screen=code('RootScreen')
            lib=code('Library')
            assert ('suspend fun reset(' in host)==staged
            assert ('val settings: SettingsStore' in code('AppGraph'))==staged
            assert 'loadWallpaper(' in code('PhonePreview') and 'loadWallpaper(' in screen
            if solo:
                assert all('studio.ui.hub' not in v for v in sources.values())
                assert 'host.open(target)' in lib
            else:
                assert ('graph.settings' in code('HubBridge'))==staged
                if not staged:
                    assert 'host.updatePreferences(' in code('HubBridge') and 'fun updatePreferences(' in host
                    if end>=17:
                        assert 'choices.value = next.restricted()' in host
                    assert 'host.preferences.value =' not in code('HubBridge')
                assert 'applyReadingSettings' in lib and 'applyReadingSettings' in code('SettingsSessionTest')
                if end>=14:
                    assert 'host.open(failed)' in lib and 'BootProblemCard(' in lib
            if end>=14:
                assert 'RootState.Hub(event.message, event.title)' in code('RootState')
                assert 'RootEvent.Failed(id, result.message)' in host
                assert 'fun Context.showUpdate()' in code('TitleUpdate')
            if end>=17: assert 'systemReducedMotion' in host and 'RecoveryHost(' in code('StudioActivity')
            if end>=18:
                assert 'current.value === selection' in host and 'link.resolve(' in host
                assert ('it.entry.id' in host)==staged
                assert 'data.catalog.getOrNull() == null' in host
            if end>=20: assert 'initialRoot(soloTitle, savedId)' in host and 'unavailableLibrary(soloTitle)' in host
            if end>=24:
                assert 'VariantTools(host)' in screen and 'PhoneMotion {' in screen and 'HostMotion {' in screen
                assert ('HubPhoneLayer' in code('HostMotion'))!=solo
            print('Session A' if staged else 'standalone',end,'solo' if solo else 'library','source checks passed')
