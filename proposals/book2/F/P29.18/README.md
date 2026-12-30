# Background arrival cues

P29.18 is an isolated JVM proposal for the simulated phone. Pass only verified title cue asset IDs to
`AppTones.create`. It checks decoded contact, app and stranger mappings against those IDs and `Sounds.all`
before installation. An explicit `none` suppresses sound. Use the fresh flag from the thread's first
reveal only. A defined stranger cue wins there. Other messages use contact, then app, then studio defaults.

| Background arrival | Default cue | Unlocked / locked haptic |
| --- | --- | --- |
| Chat direct | `ui.notify` | Soft / long soft |
| Chat group | `ui.receive.other` | Soft / long soft |
| Messages | `ui.receive` | Pair / pair |
| External | System app cell | System app cell |

Retain one owner per session on the UI thread, shared across apps and playback restarts. On return,
take `playback`, `view.revealed` and `restoredThrough` from one current SessionState. Pass those values
to `resumePlayback`, followed by the sound and haptic callbacks. Ignore a null result from an older
playback. Capture the returned listener in the live subscription and call its `interrupt()` on pause.

Pass the originating frame's playback to `live.arrive(playback, arrival, nowMs)` and resolve the
background `NotifyCues` cell with ringer policy applied. Use the actual packed notice order, stable
on retry. The cutoff covers every part of the last revealed or restored sequence. A smaller prefix
on the same playback keeps the earlier cutoff. A later playback starts its own history while sharing
the rolling sound budget. Delayed frames from a different playback are ignored before resolution.

The three-argument `resume` and untagged `arrive` pair remains for single streams with a caller-supplied
inclusive order. Use one mode per owner. Focused ticks, calls and the single combined return cue
stay on their existing paths. Subscribe only to live background arrivals after the recap.

An interruption may lose a cue. If a newer arrival runs inside a resolver or sound callback,
it cancels any remaining output for the older arrival, even on the same listener. This includes
silent arrivals. A skipped sound costs no slot. An attempted sound still counts in the shared
rolling second. Retired listeners cannot vibrate after resume. The host must supply one consistent snapshot
and elapsed milliseconds. Profile wiring, mounted return, durable recovery and physical playback remain open.

## Proposed compiler binding

The optional `[app]` table maps app IDs to cue IDs. The optional top-level `stranger` field names the
first-reveal cue. Both are draft fields. For example, using only studio sounds,

```toml
stranger = "ui.call"
[contact]
friend = "ui.pin"
muted = "none"
[app]
inbox = "ui.right"
```

The draft `compiler/SoundsBinding.patch` adds these fields to the pinned sound reader. It keeps
the original override tree and validates the new fields and existing contacts before returning a
`SoundMap`. Missing fields inherit defaults. Malformed types, invalid IDs and unknown cues reject
the whole result with diagnostics at line 1 of `sounds.toml`. Stage aliases remain valid in stage
references. Only actual cue IDs and `none` are valid for arrival mappings. This tightens the old
contact rule, so compiler owner review is needed before adoption.

The joint test calls `soundMap.arrivalTones()` on a successful read. It passes only the checked
cue keys and typed values to `AppTones.create`. The phone has no compiler dependency. The draft
does not modify the reference checkout, pack format or production playback.

## JVM check

From the reference checkout at `5318a2bce38e7d2a08aaed51390d89613e977155`, run
`LIB=/path/to/jars bash proposals/book2/F/P29.18/check.sh` with GNU patch, Python 3.11+,
JDK 21, Kotlin 2.5.0 compiler, runtime
and test jars, JUnit 4.13.2 and Hamcrest Core 1.3. Set `ROOT` for a separate kernel and compiler checkout, `PIN`
for the UI checkout and `BIRTH` for a separate P29.06 proposal directory. By default the check reads
kernel and UI from this checkout and P29.06 from the adjacent proposal.

The check compiles the real studio catalog, notification defaults, ringer policy and sound token adapter.
It omits Compose and the directed profile reader. A separate test under `check/` compiles the two drafts
together. It restores revealed history after an interrupted stranger cue, retries the same arrival and
checks the two-sound cap over five arrivals. The next message at the rolling window boundary uses the
normal Messages tone. All outputs use recording callbacks.

The script applies the patch to a temporary copy of `SoundsBinding.kt` and compiles that file in
full alongside the extracted `BindingBlock` declaration. `SoundReaderTest` calls `SoundsBinding.read`
with an absent file and temporary synthetic TOML files. It checks default cues, the example above,
unknown references, malformed types and IDs, and the resulting phone callbacks.

Only the isolated harness uses `check/isolated`. Its small JSON tree and Python standard library
`tomllib` adapter stand in for kotlinx.serialization and the Tomlj front end. Supply only the jars
listed above and their compiler prerequisites. Do not include the adapters in a production module.
This check covers syntactically valid TOML. Production parser diagnostics, real assets, pack handoff,
app lifecycle and device playback remain unverified.
