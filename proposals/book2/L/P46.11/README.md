# P46.11 · Choice shares

Offline JVM draft. Run from the archive root with KC set to the local Kotlin distribution.

```sh
set -e
p=proposals/book2/L
mkdir -p build/l3
"$KC/bin/kotlinc" -Werror "$p"/P46.04/fixtures "$p"/P46.{02,04}/services/core/src/main \
  "$p"/P46.11/services/core/src -d build/l3/shares.jar
java -cp "build/l3/shares.jar:$KC/lib/kotlin-stdlib.jar" studio.services.core.ChoiceSharesTest
```

One instance on the app writer reserves one attempt per title and episode per day,
including a missing reply. Only a finished episode on the title page with usage granted,
title enabled, network present and deletion clear can request a slot. The fake receives
only a proposed statistics path. It returns the compact P46.10 fixture. The port must map
all transport failures, including I/O exceptions, to null before returning.
Only the percentage for the supplied decision is returned. The caller must supply the
player's actual ordinal pair from the same pack version. A hidden slot must stay empty.

P46.07, P46.10, P35.13, P25.25, the approved P26.01 start and P42.25 GO remain open.
So do durable attempt reservation across restarts, trusted day, transport and outbound
admission, profile and consent change handling during real I/O, integration with the
sheet, owner approval and independent evidence of 50 distinct players. No HTTP,
publication, production title or UI work is enabled.
