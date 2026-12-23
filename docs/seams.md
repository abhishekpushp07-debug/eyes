# Compatibility review

Only compare reviewed baselines to independent output from the same revision.
Generate an API dump in a separate build directory. Report the seam and first
changed line. Do not print private data in diagnostics. Record the reason for
each intended change before accepting a new baseline.

| Boundary | Guard input | Extension example |
| --- | --- | --- |
| Engine version and kernel types | Kernel API dump | Add a version with an explicit compatibility range |
| Session inputs and selectors | Engine API dump | Add an optional selector for a call log |
| Phone host and app or surface plugins | Host signature dump | Register a recorder plugin by kind |
| Body renderers and effects | Registry and effect signature dumps | Add a voice body renderer |
| Pack version | Pack schema and reader compatibility cases | Read a new optional audio table |
| Saved progress | Save schema and migration fixtures | Load an earlier journal before adding a new input |
| Title, cast and script | Model API dump, source schemas and compiler fixtures | Add a contact role and test the old default |
| Binding, sound and file data | Validated schema snapshots | Add a new ringtone key |
| Answer targets | Target vocabulary snapshot | Register a location selection |
| Cue and haptic ids | Registry id lists | Introduce a short call pulse |
| Lexicon keys | Model API dump and key list | Add a missed-call label with a neutral default |

The upstream registry and format dumps have yet to land. The comparison logic
is separate from the Gradle registration so missing snapshots cannot create a
passing release check.
