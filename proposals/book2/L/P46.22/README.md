# P46.22 · Privacy checks on synthetic episodes

From the L proposals directory use JDK 21, Bash and JARS set to the absolute directory of
the existing Kotlin 2.5.0, coroutines 1.11.0, JUnit 4.13.2 and Hamcrest 1.3 jars.

```bash
bash P46.22/check.sh
```

The test repeats seeds 0 through 999 under adult grants, adult refusal and the minor
answer. Each run visits four simulated episode ends and another app start. A fixture
writer connects the first question, consent store, mapper, queue, senders, crash scrub,
shares and explicit deletion. After refusal the test also inserts stale queue bytes
to challenge final admission. The minor card starts with both options selected.

For both grants the expected totals are 4,000 usage bodies, 4,000 share paths,
1,000 scrubbed crashes and 1,000 explicit deletion bodies. Both refusing groups must
produce zero requests. No group may see the question twice. The separate purpose and
zero sampling controls are outside those totals. Configuration supplies a local
sampling value only. No configuration fetch or other service runs.

The capture compares each route and exact UTF-8 bytes against a second construction
from the fixture decisions, ordinals, known buckets and allocated references. Only
the planned 32-digit hexadecimal references are accepted in ID positions. It also
rejects a synthetic player reference, any 12-code-point window from mock tables
including a cast name, and anything above 32,768 bytes. Mutation controls exercise
unknown and duplicate fields, free text, references, fragments and the byte boundary.

The standalone Kotlin scanner checks the P46 service, UI and platform source trees
and synthetic type fixtures. Five scratch files must fail for the expected reason.
It matches API spellings including imports, strings and comments, so incidental
mentions can fail. It cannot resolve symbols or detect every dynamic lookup.

Unverified. The synthetic records and fixture usage and crash encoders do not prove
P35.16 campaign coverage, real title or cast tables, player binding or production
bytes. The final test host must supply the adapter dependencies without adding a
runtime edge from core. Keep the actual module graph, Gradle registration and both
BUILD controls, authentic configuration, all outbound adapters, P46.07, P44.21,
device, owner, chapter and integration checks open. No socket or live data is used.
