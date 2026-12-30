# P35.23 · A warning and its Continue action

A confirmed start refusal can strand the phone on a paused warning. Queue the
warning behind a busy request, let that request finish and drain, then refuse
the warning with no output. No further signal is due. Without an explicit
`view.finish(speech, false)` the next `takeSpeech()` on that phone returns null.
A successful retry must use fresh speech and a fresh ticket. Late callbacks
from the refusal cannot complete that retry.

For one synthetic warning, take the presenter's exact speech and submit it with
`surface.warning`. Bind the speaker with `queue.attachChecked` on the serial owner.

- Return false only for a definite refusal with no output to drain. Release just
  that phone reading as unsuccessful. Never invent a successful end or silence.
- For an accepted or uncertain start, return true and wait for both the actual
  outcome and confirmed silence on the issued ticket. Report success as
  `finished`, interruption or ambiguous completion as `terminal`, and silence as
  `drained`. Keep the first outcome. Buffer inline results until the speaker's
  start decision is known before reporting them to the presenter.
- On Continue, check the displayed button by identity before consuming the
  queue's one-use grant and advancing the presenter. A stale gesture must leave
  the new grant untouched. Pausing the surface revokes a grant even if its phone
  button is still displayed. On permanent departure use `nextVisit`. Cancel the
  displaced presenter and read a fresh warning before resuming play.

## Run

Use Bash and JDK 21. Set the following environment variables to absolute paths.

- BASE holds proposals/book2/A at bf9d72bd7d76010b77851b4cef67569921a1a759 and
  proposals/book2/C at 392d7308d1a2ace3dbd0bc3158778517b5ae0f1d.
- TECH is the upstream technical checkout at 5318a2bce38e7d2a08aaed51390d89613e977155.
- LIB contains the cached Kotlin 2.5.0 embeddable compiler, stdlib, test, test-junit,
  Kotlin reflect 1.6.10, coroutines-core-jvm 1.11.0, annotations 13.0, JUnit 4.13.2
  and Hamcrest core 1.3 jars.
- RUN is an existing writable directory for temporary compiler outputs.

From this proposal directory run `bash speaker-check.sh`. It builds phone and stream
separately. Only the test has friend access to both. Expect four JUnit cases covering
a refused queued start with inline retry, conflicting outcomes after interruption,
replacement during an identical warning, and withdrawal between reading and press.
Each requires zero clock samples before a valid press, one attachment, the original
1 ms remaining and one timeout receipt.

This is a synthetic JVM binding for a single warning with a fake speaker and an
in-memory paused stream. Bound mini day two, Android semantics, TalkBack, durable
restoration, device and formal acceptance checks remain open.
