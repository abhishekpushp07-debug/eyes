# Check of P64.19 and P64.16, by W1

Ran: `FilmTrackTest` 6 of 6, `CallReelTest` 4 of 4, `CallFilmTest` and `CallToneTest` as built. `CallSoundTest` failed 2 of 3: the test had no frame clock, the code was right. Then 21 edge tests.
Now 10 film and 7 reel tests on the JVM and 27 of 27 in `:apps:calls` on Android pass. 16 mutations: 15 caught, one (`piece != last` for a queued face) changes nothing anybody can see.
Fell, `FilmTrack`, 4 of 4: words nobody measured moved every wait; without a waiting face his line was cut short; a face already there began again; a mood in the middle of a pass was counted from the wrong end.
Fell, `CallFilm`, 8 of 10: **a new mood cut her off in the middle of a word**; whoever hurried while she waited saw a whole pass of the face first; a face slid between two pieces of hers; after a missing clip, a fault or a closed camera the same face never came back; a clip without a length took the one before it along; a restored call, and one that ends on a choice, froze on her last picture.
Fell, call sound: the click came on a silent phone and behind another app. The next caller in the middle of a round joined the old ring. A jump back in broken content held `CallReel` for ever.
Held: the app that comes back between two rings, a restored call without a click, a place reached twice, his quick answer just before her last frame.
New for the screen (P64.13, P64.18): `CallReel.face(pc)` is the face that waits in a restored call, `CallReel.behind(piece)` is what follows her words before his turn. Reach the place of `face(pc)` first, then go on.
Open: `FilmTrack` is used nowhere yet, so nothing proves that its times and the queue of `CallFilm` agree on a phone. A face with a pass of twenty seconds makes a short line of his wait that long: the clips should stay under four seconds, or the compiler should say so.
Not run: real decoders, real rings, a real call that takes the sound away (pending-device).
