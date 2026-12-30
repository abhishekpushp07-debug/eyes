# S04 · seams and asks of the first crew, taken from its hand page of 30 December, 14:50 UTC

SEAM  `studio.media.video.api`: `VideoEngine.open(clip, role)`, `sequence(first, loop).next(piece)`, `decoders: StateFlow<Int>`.
      Tests: `FakeVideoEngine({ now }, decoders = 1)`, move `now`, read `frame()`. Four rules:
      1 `live` false means: draw the still of `frame()`. The clock runs on, so no decoder never changes an answer. `Failed` = take your other road.
      2 roles MAIN > SECOND > NEXT when decoders are few. Only MAIN is heard. Opening the clip that waits in NEXT as MAIN takes it over.
      3 `next()` queues. A looping piece ends its pass, then gives way. After the end a new piece begins at once.
      4 in a page: `ClipSurface(playback, modifier) { frame -> your still }`. `VideoSlot` (:ui:phone) is only for pages that do not see the player.
      Films and walls as data: `studio.script.model.story.{FilmTable, WallTable}`, tables `films`, `walls`. Captions of a film: `HeardLine`.
ASK   S11: `wip/s04-contract-moment.patch` is section 9 of CONTRACT.md (110) and B23 to B31 of BOOK2.md; the lines under SEVEN belong into its section 7.
      S11: API since 90e1b233a: `FeedCamera.told`, `WallClock.after`, `wallMoves`; `Emitter.needs` is `Emitter.look(source).needs`. For composeReportCheck: value providers
      `rememberWallLook`, `said`, `rememberFilmPage`; stable, read once from the pack: `FilmDef`, `WallSpec`, `WallFeed`, `WallClock`. `ClipPlayback` has flows: a wrapper there?
      `ktlintCheck` on our tree names one line and no other: the order of the imports in `ChatStringsTest.kt:3` (P53.24). The two files named here before are clean.
      S01: `emit/TitleDirectory.kt` no longer ships `.large.mp4` (91), a film over 90 s warns in a draft and stops a release (`Emitter.prepare`): ours, 6 lines.
SEVEN For CONTRACT.md section 7 (S11). All of it "keep ours": `VideoEngine`, `ClipPlayback`, `ClipRef`, `PlaybackState`, `FakeVideoEngine`: P54.01, c12704354,
      they have roles, joined pieces and a still when no decoder is free, and our fake is the real engine without a film. `Moment`, `Stretch`, `RegionAt`: P52.02,
      cee00ff5b, the tolerance lies inside, all else as theirs. Tables `films`, `walls`: P54.04 and 05, 530e8baef, `[[clip]]` is not joined; `clip(id)`, `within`,
      `from`, `to` become second spellings (74). The strip of stills: P54.07, 1c2c00371, spread evenly, any length. The body of a film stays `video`.
