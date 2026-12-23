# The story compiler

The compiler owns file access. It loads only scripts selected by the title walker.
A stage accepts data and returns an Outcome with diagnostics. Each episode has its
own result, so a bad episode cannot prevent the next one from being checked.

| Stage | Input | Output | Implementation |
| --- | --- | --- | --- |
| Read | ScriptBytes | ScriptLines | P03.22 and P04.01 |
| Lex | ScriptLines | RawLine list | P04.02 |
| Parse | RawLine list | RawEpisode | P04.03–09 |
| Resolve | RawEpisode and title data | SeasonTree | P04.12–23 |
| Lower | SeasonTree | Instruction list | Phase 05 |
| Check | Instruction list | Checked instructions | Phase 05 |
| Emit | Checked instructions | Pack bytes | Phase 06 |

Strict mode treats undeclared speakers and threads as errors. Release mode requires
assets to exist. The compilation returns packs, problems and reports separately.
SeasonAssembler reads the manifest entries, resolves each season independently and keeps
failed scripts as diagnostic stubs. Voice pairing precedes branch indexing. The compiler
emits no packs until the lower, check and emit stages are implemented. An optional
render callback exposes code frames to authoring tools during assembly.
Source text for diagnostics is discarded before lowering.
