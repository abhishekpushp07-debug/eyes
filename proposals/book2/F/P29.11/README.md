# Story deadlines

From the repository root, run `LIB=/absolute/path/to/jars bash proposals/book2/F/P29.11/check.sh` with JDK 21, the Kotlin 2.5.0 embeddable compiler and runtime, JUnit 4.13.2 and Hamcrest Core 1.3. This compiles kernel story time and the VM's timeout declaration extracted without serialization annotations. InteractionId aliases the VM's Int. The clock and profile curve in the tests are synthetic.

Keep one serial owner per occurrence. Register all current pause reasons together on start and restore. Capture run when scheduling each tick and reschedule after lifecycle resumes. Persist the remaining snapshot after every tick and lifecycle update. Use the current occurrence and revision to reject stale saves. A restored timer waits for lifecycle clearance.

The expiry sink must atomically set the optional story clock, issue Input.Timeout and erase the saved wait. Return true for an accepted or already committed occurrence. On failure retry through lifecycle with the current blockers. The timer retains zero until acceptance. Choosing an option, including option zero, stays in the VM.

The tests cover virtual time and an in-memory owner. Persistence, occurrence checks across multiple owners, actual VM dispatch, profile loading and Android lifecycle integration remain open.
