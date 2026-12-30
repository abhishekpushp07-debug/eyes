# s09-b: where the second reader stopped (base 3b57ec25d)

## P63.38 and P63.39, second check: nothing has been broken yet
21 breaks are planned in `s09-b-p6338a.json` (13) and `s09-b-p6338b.json` (8). The run was stopped before its first, unbroken build had ended.
Copy `s09-b-droid.sh` to `build/droid.sh`, then `python3 docs/book3/wip/s09-b-muta.py docs/book3/wip/s09-b-p6338a.json`, then b.
From reading only, these may stay green: leaving forgets what was found (the empty field clears it too), the back key, the page works away from the screen.

Pictures looked at: `social-search-*` and `social-story-comment-*`, four of the eight sizes. Nothing cut, marks right in both scripts. Seen:
- The empty search page has a hint that looks like a title, and nothing that says "write here" but the keyboard.
- No way to empty the field with one touch.
- A row that leads nowhere looks like one that does.
- 360 by 640 at 1.5: under a story only the minute of the first comment is in sight, the name is cut by the lower edge.

## P63.24, the walk: not begun, no file. What is known
- Packs: `build/titles/p63/{title.pack,s1/e01.pack,s1/e02.pack}`; `:apps:social` tests depend on `:compileTitles`. Read them as `ProofPacks` in
  `apps/chat/src/test/kotlin/studio/apps/chat/FirstProofSession.kt` does.
- `played(..)` in `RunningPhone.kt` is fixed to `sampleTitle`. The walk needs a host with the title of p63: `SessionPhoneHost(session, title, Nowhere, Unit) {}`,
  `socialApp(title, session, video)`, `streamApp(title, session)`.
- Sleep: `Intent.StartEpisode(2)` after `EPISODE_ENDED`, with `episodes` and `storage` as `EarlierEpisodesTest` in `:apps:chat` has them.
- Hash: `TitleSession.world` is internal. See how `ExchangePlan.kt` and `E1ProofUiTest.kt` in `:apps:chat` compare with `WorldHash.of(step.world)`.
- **p63 has no film row and no sheet for the clip `counter`.** On the phone the reel is a poster with words, so nobody can keep frame 288; only the robot can.
  The test must add a `FilmTable` row and an `AssetRef`, as `evening(films = ..)` does, or P63.36 gives the fixture a film.
- Two roads: keep nothing, sleep, look for the story, find the empty ring, and the search page says that the word stands nowhere; keep it, sleep, use it.
  In both: the edited comment, a frame of the clip, the live room to its end. Once as somebody who hears and does not see.
- Then `docs/book3/phase-63-walk.md`, at most 60 lines.

## P63.12, the signature: not given
All eight sections of `docs/book3/social-look.md` were read, but only the pictures of search, story comment, one feed and one post were looked at.
Still to be seen before anybody signs: reel, live room, a person's page, the strip, the rest of the feed.

## P63.36 and the fair play over p63
The fixture compiles with fair play and the picture rule. `s09-b-fair.sh` changes it and puts it back: question 3 without P04 is refused, question 2 without P03 passes,
because the clip is still up in the morning. The next step of P63.36 is the film row above, then the evening of the four forms.

## Also open
`docs/book3/phase-63-forms.md`, "Open, for the lead to decide": the two lines should say "not built, and what it would take" (`Target.Found(file, words)` in the model,
a head `found` in `TargetHeads.kt`, a strip that hands it in, P63.35).
