# P44.16 · Reporting locally earned achievements

Run `JARS=/absolute/path/to/jars bash check.sh` beside P44.02 using its existing JDK 21 and jars.
Set IDENTITY_SOURCES to the absolute P44.02 services/core/src/main/kotlin path if needed.
Six JVM methods use the real identity proposal and a synthetic platform.

Use a single serialized host, one owner per immutable title, catalogue revision and client.
Call enter on every transition. Pass Other on departure, before changing owner or version,
and permanently discard the old owner. A visit gets one report of the complete, verified
local set mapped to platform ids from that exact catalogue. Do not call enter on recomposition.
Keep local progress unchanged. Only successful confirmations suppress later attempts within
this session. Failures wait for the next eligible visit. Repeated unlocks must be idempotent.

The session source must be a synchronous, side-effect-free reference that changes on every
profile or client transition, even when the same player returns. A current player alone
cannot detect a missed sign-out. Run unlock outside the input path. Map platform failures to
false, preserve cancellation and check allowed on the writer immediately before dispatch,
without another suspension. No save permission, player name or profile id enters the payload.

This proposal follows P44.16 and the P44.01 outbound draft for title page and hub.
Resolve the narrower title-page-only entry in architecture section 4.5 before activation.
P44.15 verified local persistence and mapping, host transitions, P44.21 outbound enforcement,
the Play adapter, its actual banner timing and formal checks remain open. No platform call.
