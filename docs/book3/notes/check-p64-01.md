# Check of P64.01, by W3

Ran: `CountdownTest` 3 of 3, `CallScriptTest` 4 of 4, as built. Then eleven edge tests of my own; six failed on the published code.
Fixed in two commits with their tests: `CallScriptEdgesTest` 7 of 7, `CountdownEdgesTest` 4 of 4. All of `:script:model` and `:engine` pass.

## Fixed, and it changes what you build on
1. **A message in the middle of a call began the call again.** `@ CALL · Jay`, a line, `@ Mia`, a line, `@ CALL · Jay` gave two calls with one end. Now one.
2. **A line that never closed took the end and the length of the next call.** Now it is no call.
3. **Who calls back at once has no `Enter`.** The compiler writes one only when the heading changes, so `ended`, `Calling`, `@ CALL · Jay` was
   invisible. Such a call now begins at the instruction after its ring. W2: do not look for `Enter` in `CallTrack` or in the bindings; ask `CallScript.of`.
4. `"still": null` was the picture called "null". A length of eleven digits crashed (the lead had closed that one meanwhile).
5. Two roads inside one call, each with its own `Voice call ended`: `until` reached the first end only. Now the last.
6. **`Countdown`** below zero was never spent, and a very long wait filled it up again. Reachable from a damaged save in P64.04.

## Shapes that will hurt, for the lead to decide
A. **An end inside an answer is not seen.** `CallScript.of` walks `pack.ops`; "say this and she hangs up" puts `call.ended` into `OptionDef.outcome`, and a call that
   ends only there is no `CallScript`. With two roads `writtenDurationSec` is the length of the first. Advice: the compiler asks for one end in the script itself, and
   everybody takes the length from the end the player saw (`CallState.Ended`), never from the pack. W2 needs this in P64.08 and P64.18.
B. **The clock between two lines cannot be drawn.** `Connected.elapsedMs` says where it is, not where it is going: a call of 6:40 with eight lines has to move fifty
   seconds in five. A lapse has the same hole. Advice, two fields with defaults: `Connected(..., reachesMs: Long = elapsedMs, overMs: Long = 0)`.
C. **The screen cannot reach the `CallScript` of the call it shows.** `view.pack` and `view.raw` are internal, `CallState` holds only a person. Advice: one public selector beside
   `call`: `val SessionState.callScript: CallScript?`, null when the call has no words. It carries `kept`, the film and the thread to focus.
D. **Voice or video** has to be said before anybody answers. W2 already writes `kind` into the fields of `call.incoming`; `CallState.Ringing` does not carry it.
E. **`RealtimeSpan.untilStoryMinute` is a minute of the day**, so a stretch from 23:50 to 00:10 ends before it begins and is refused. If that is meant, say so in
   `docs/bindings.md`; if not, read an earlier minute as the next day (W1, P64.03 and P64.05).
F. `RealtimeSpan.capMs == 0` means "the player's pace". A crew that reads it as "no time" ends the stretch at once. `Long?` with null is the honest form while
   nobody uses it yet. The type says `@Serializable` and is never written: take that out.

## Names
`Ringing.from` is a person and `CallScript.from` is an instruction. Both come up in the same file of the screen. `CallScript.opensAt` and `endsAt` would not be misread, and
only our crew uses them today. The names of `CallState` are Book 2's sealed ones and stay.

## Looked at and right
Old packs and the hash (`callPrefix` is not written when it is the default); `ThreadKind` is written by name; a call in the first instruction; two calls with one person;
a thread with nobody or with two people is no call; exact thirds, rounding up, a change of policy; Untimed at rest.
