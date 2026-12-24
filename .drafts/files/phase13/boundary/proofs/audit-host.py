#!/usr/bin/env python3
"""Read only already-prepared private inputs. Never start a compiler or execute build logic."""
from pathlib import Path
import sys
import re
import xml.etree.ElementTree as ET
import trial

def audit(path):
    data = trial.validate(path)
    root = path / 'original'
    def read(name):
        return (root/name).read_text()
    def checks(label, predicate):
        trial.require(predicate, "Review required for "+label)
        print("- "+label)
    def contains(text,*tokens):
        return all(token in text for token in tokens)
    def logic(name):
        return read('build-logic/convention/src/main/kotlin/'+name+'.kt')
    source = data['source']
    print(f"# Source review for {source}\n")
    print(f"Committed base `{data['head']}`. The private manifest pins all {len(data['files'])} selected working files.")
    checks('Both release identities change only the five approved brand files. All twelve build and policy inputs retain their original hashes.',
           len(data['example'])==5 and len(data['gates'])==12)
    app=read('app/build.gradle.kts')
    packs=logic('StudioTitlePackPlugin')
    checks('A solo property selects the solo source set, replaces the title list and excludes the hub project edge.',
           contains(app,'val library = if (solo == null) "hub" else "solo"', 'if (solo == null) implementation(project(":ui:hub"))',
                    'buildConfigField("String", "SOLO_TITLE"', 'src/$library/kotlin') and
           contains(packs,'val selected = solo ?: providers.gradleProperty("studio.titles")',
                    'if (ids == null && release) return emptyMap()','args("--release", "--strict")'))
    scripts=[name for name in data['files'] if name.endswith('build.gradle.kts') and name!='app/build.gradle.kts']
    checks('Other build scripts declare no direct hub dependency.',
           not any('project(":ui:hub")' in read(name) for name in scripts))
    sources=[name for name in data['files'] if name.endswith('.kt') and
             name.startswith(('app/','apps/','ui/kit/','ui/phone/','engine/','platform/','kernel/','media/','surfaces/','render/','script/model/')) and
             re.search('/src/(?:main|debug|solo|benchmark|release)/',name)]
    checks('Selected solo and common Kotlin sources have no import from the hub.',all('import studio.ui.hub' not in read(f) for f in sources))
    initial=read('app/src/main/kotlin/studio/app/SoloRoot.kt')
    launch=read('app/src/main/kotlin/studio/app/Launch.kt')
    screen=read('app/src/main/kotlin/studio/app/RootScreen.kt')
    checks('The root opens the selected title and sends system back through the completion callback.',
           'RootState.Booting(solo)' in initial and 'BuildConfig.SOLO_TITLE' in launch and 'if (soloTitle != null) finish()' in screen)
    seeds=[s.split('#')[0].strip().casefold() for s in read('config/genericity/seed.txt').splitlines()]
    seeds=[s for s in seeds if s]
    scanned=[f for f in sources if '/src/debug/' not in f] + [f for f in data['files'] if
             f.startswith(('app/src/hub/','ui/hub/src/main/')) and f.endswith('.kt')]
    checks(f'No genericity seed substring occurs in the {len(scanned)} scanned production Kotlin sources across the solo and hub variants.',
           len(seeds)>0 and not any(any(s in code for s in seeds) for code in (read(name).casefold() for name in scanned)))
    plugin=logic('StudioAndroidAppPlugin')
    checks('The release config selects the external signing key, optimized R8 defaults and resource shrinking.',
           contains(plugin,'signingConfig = releaseKey','isMinifyEnabled = true','isShrinkResources = true',
                    'proguard-android-optimize.txt','proguardFiles(optimize, "proguard-rules.pro")','"packageRelease"','"signReleaseBundle"')
           and 'android.enableR8.fullMode=false' not in read('gradle.properties'))
    rules=read('app/proguard-rules.pro')
    checks('ProGuard rules target only diagnostic logs and read-only invariants. No broad keep or warning suppressions.',
           contains(rules,'-assumenosideeffects class android.util.Log','int v(...);','int d(...);',
                    '-assumenosideeffects class studio.engine.vm.Invariants','*** check(...);')
           and not re.search(r'^\s*-(keep|dontwarn|ignorewarnings)',rules,re.M))
    guard=logic('CheckReleaseContentsTask')
    checks('Release inspection consumes APK and R8 mapping artifacts. Fixture and development-pack checks are active.',
           contains(guard,'SingleArtifact.APK','SingleArtifact.OBFUSCATION_MAPPING_FILE','unrequested fixture','development pack',
                    'authoring directory','debug or gallery class','title vocabulary outside a pack', 'dependsOn(validation)'))
    size=logic('SizeReportTask')
    checks('The release bundle and SDK AAPT2 provider feed the report. Both ABI profiles have total and stripped measurements.',
           contains(app,'SingleArtifact.BUNDLE','reports/size.md','dependsOn("bundleRelease")','aapt2.set(executable)') and
           contains(size,'arm64-v8a','armeabi-v7a','GetSizeCommand','base/assets/titles/', 'MAX','LARGEST = 10',
                    'device.download(full)','device.download(device.build(base, "base"))'))
    for variant in ('positive','negative','solo'):
        for f in (path/variant/'app/src/main').rglob('*.xml'):
            ET.parse(f)
    checks('All application main manifest and resource XML files parse for all three variants.',True)
    print('\nThese checks cover code and trial settings only. The final APK contents, shrinking, signing, unit test results and device download sizes require their own build evidence.')

if __name__=='__main__':audit(Path(sys.argv[1]).resolve())
