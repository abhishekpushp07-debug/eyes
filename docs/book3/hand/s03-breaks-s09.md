# S03 breaks S09's hands for a post and a comment (decision 138, P63.21)

Stopped in the middle on 30 December, 12:21 UTC. The tests lie in `docs/book3/wip/s03-breaks-s09.patch` (base 4092d04be, applies on `joined` 5a3d0f29a too). What S15 has covered: `docs/book3/hand/s15.md` on its branch.

| What | How a player meets it | Test | State |
|---|---|---|---|
| A comment of this morning under a post of last night is seen and not taken | The question asks for a comment. It stands on the page under yesterday's post, he hands it in, and nothing happens, for good | `NextMorningAnswerTest.aCommentOfThisMorningUnderAPostOfLastNight` (:engine), red: expected (seen, taken), was (seen, not taken) | A fault as the code reads, S09 or whoever holds `Attend.kt`: `standsOnPage(id)` looks for the comment in the feed of this evening alone, without the past (`joined`: `Social.Past.None`), while the page is drawn with the past. The question can only be answered elsewhere |
| A post of last night; a comment of this morning under a post of this morning | | the two others in the same class | green |
| The app dies or the phone turns while "is this your answer?" stands there | He comes back to the app's page, the question still waits (pill "Your turn, Tove") | `PostInBetweenWalkTest`, first test (:app), red: "Not found: the way to go on after RECREATE" | Not decided. The picture shows a phone on which he can go on, so our hand in the test is probably at fault |
| The search of the question leads to the post and to the comment; large letters in Hindi hand both in | | the two others in the same class | green |
| Twelve and more moments in between: a new post, another app, a story that ends, a question taken back, words changed, a post taken down, no words, no motion, the reader | | `HandInMomentTest` (:apps:social) | Never compiled: line 372, wrap `invoke` in `assertTrue(checkNotNull(...))` as the lines above it do |
