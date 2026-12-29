# The form of a pocket

One file per phase, `docs/book3/phase-NN.md`: a head with **Goal**, **After this phase** (what the player or the writer can do,
in the plan's words), **Exit gate** (the plan's PROOF, each line measurable), **Reads**, **Stands on** (the exact Book 1 and
Book 2 types with file or pocket), **Gives** (the types other crews may use, frozen once published), then 25 pockets.

    ## P52.07 [U] :engine: Hand-over keeps what arrived while a phone lay away

    Depends on: P52.03, P52.05

    Files:
    - `engine/src/main/kotlin/studio/engine/phone/HandOver.kt`
    - `engine/src/test/kotlin/studio/engine/HandOverTest.kt`

    What it must do, in plain sentences, with every number that matters. What it must not do.

    Contract:
    ```kotlin
    fun handOver(from: PhoneId, to: PhoneId, at: StoryInstant): Outcome<HandOver>
    ```

    Done when:
    - [JVM] HandOverTest: three messages that came while the phone lay away are unread, in their order, at their minutes

- `[U]` needs your best thinking, `[S]` is straightforward. At most four files a pocket.
- Check kinds: `JVM`, `SHOT`, `SIM`, `BUILD`, `TOOL` (a Python test, `test_*.py`), `DOC`, `DEV` (a phone), `LIVE` (an account or server), `STORY` (the final story).
- At least one check of every pocket can fail for a real reason. "It compiles" is not a check.
- Pocket 24 is the player's walk: somebody who did not build it uses the phase from end to end through the real interface.
  Pocket 25 is the gate and `docs/book3/phase-NN-report.md`, one page: what is there, measured numbers, what is open.

A ledger row: `id,status,commit,date,checks,notes`, the same columns as `docs/ledger.csv`.
