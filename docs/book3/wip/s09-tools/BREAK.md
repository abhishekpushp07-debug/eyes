# S09: how a pocket is broken, 31 December, 01:20 UTC (decision 174)
Read `BRIEF.md` beside this first; it holds, with two changes: every Gradle run goes through `bash build/one.sh p|g <tasks>` (p pure, g Android; one at a time for all of us, it waits), and `build/droid.sh`, `build/mq.sh plan.json`
are there already. `build/msg.sh "<title>"` commits what is staged with the right lines. A long run goes to the background, and you go on reading meanwhile.
You built nothing here, so you are the stranger the rule asks for. A pocket at a time, in the order given:
1. Its order in `phase-63.md` or `phase-63-forms.md`: every check of `Done when` by name. Is there a test for each, does it ask what the order says, where the player touches it? A check without a test, or one that only looks like it, is a finding.
2. Its row in `ledger/s09.csv` and older breaks (`wip/s09-*`, grep the number): do not repeat one that was noticed.
3. New breaks: at least three, six where it touches saved games, answers, the text of the writer or a release. Break what the player would feel: a wrong word, a lost thing, a way out that is gone, a thing told too early. Also read for the three
   faults of decision 171 and for 161 (something remembered with a key left out). A break counts as noticed only when a test is red for that very reason.
4. An unnoticed break: write the test that notices it, prove it (red under the break, green without). If the code is wrong already, write the red test and hand it to the mender: do not mend it yourself.
5. The answers of 171: who calls it in the real app (file:line, `app/` or a mounted plugin, not a test) · what it says when it finds nothing · how it looks at 360 x 568 with letters of 2.0 and words twice as long as ours (a test or a picture you looked at).
6. Commit your tests, plans and results (`docs/book3/wip/s09-r18/<id>.json`, `<id>.txt`) on your branch, then write one block at the end of `docs/book3/wip/s09-r18/<your letter>.md`, in this form, and tell the lead with SendMessage to "main", two lines:
   `P63.xx | holds / does not hold | each check: test, number of tests, run on <commit> | breaks: n, noticed n, after new tests n: what was changed > which test | called by | finds nothing: | at 360 x 568, 2.0: | did not run:`
Do not wait for an answer, go on with the next pocket. A finding for the mender: one message to "main" with file:line and the red test's name.
