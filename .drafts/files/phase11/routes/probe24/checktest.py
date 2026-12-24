from pathlib import Path
import re
probe=Path(__file__).resolve().parent
for tree in ['canonical','combined']:
 root=probe/tree
 base=probe.parents[2]/tree
 test=Path('engine/src/test/kotlin/studio/engine/EngineApiTest.kt')
 body=(base/test).read_text()
 start=body.index('    @Test')
 body=body[:start]+'''    @Test
    fun playbackAndExecutionTypesStayInternal() {
        val dump = Fixtures.read("engine/api/engine.api")
        val symbols =
            Regex("""(?m)^public [^\\n]*?class studio/engine/([^ ]+) """)
                .findAll(dump)
                .map { it.groupValues.last() }
                .toSet()
        val hidden =
            setOf(
                "director/ClockSleeper",
                "director/Director",
                "director/RevealLoop",
                "session/PackCache",
                "vm/CloseReason",
                "vm/ResolveActKt",
                "world/CarryKt",
                "world/EngineFault",
                "world/OutcomeFrame",
                "world/PageResult",
                "world/PinUse",
                "world/ProofAnchor",
                "world/ThreadState",
            )
        assertEquals(emptySet(), symbols.intersect(hidden))
        val events = symbols.filter { it.startsWith("vm/Emit\\$") }
        assertEquals(listOf("vm/Emit\\$ItemAdded"), events)
    }

'''+body[start:]
 (root/test).write_text(body)
 api=root/'engine/api/engine.api'
 if not api.is_file(): continue
 names=set(s.replace('/','.') for s in re.findall(r'^public [^\n]*?class (studio/engine/[^ ]+) ',api.read_text(),re.M))
 if not names: continue
 guide=Path('docs/engine-api.md')
 lines=(base/guide).read_text().splitlines(True)
 head='''Android code sends intents to `TitleSession` and observes `SessionState`, selectors and cues. Read items through `RevealedWorld` to respect the current reveal boundary. Playback scheduling, execution frames and the unrevealed timeline belong to the engine.

The simulator and writer tools still use the VM directly for coverage, diagnostics and replay. Those entry points remain in this provisional inventory while the version 1 boundary is under review. See ADR 0010 for the versioning decision.
'''
 lines[2]=head
 (root/guide).write_text(''.join(s for s in lines if not s.startswith('| `studio.engine.') or s.split('`')[1] in names))
 print(tree,len(names))
