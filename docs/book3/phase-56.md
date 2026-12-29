# Phase 56 · The gold episode, its machinery

**Goal.** A stranger opens the game for the first time. A film, or no film if he does not want one. Then a phone in his hand, and before he has
put his tea down somebody asks him something. Whatever stands between him and that question is known in seconds, and cannot grow back.

**After this phase** the writer sees on one page what Episode 1 still lacks, down to the last file; the opening film plays or is skipped from its first
picture and becomes the phone; a test holds the first choice under 45 seconds; a translation is laid beside its source and read by a second person, line
by line; and the owner reads what one finished episode costs before he pays for fifteen more. The real pictures, voices, readers and strangers
come with the final story: those pockets stand here, marked STORY, with everything they need already built.

**Exit gate**
1. With the film skipped, the first choice of the fixture and of every title that asks for it comes inside 45 seconds of story time, on every road and
   at the slowest pace; one line too many turns the test red and names the line. [JVM, SIM] From a cold start on the middle tier. [DEV]
2. Skip works from the first picture: before the film has a decoder, before it has a sound, with a screen reader, with one finger. [JVM, SHOT]
3. The count of placeholders equals a count by hand on the fixture, and is zero when nothing is missing. [JVM]
4. Each of twelve planted faults in a translation is found, and a good one raises none. [JVM]
5. The price page adds up to its sidecars to the last rupee and names what nobody has written down. [JVM]
6. Zero placeholders in Episode 1; four of five strangers finish it and ask for the next. [STORY]

**Reads** `survey/media-render.md`, `docs/assets.md`, `docs/sound-brief.md`, Book 2 phases 36, 38, 40, 42.

**Stands on** `VideoEngine`, `FilmDef`, `ClipSurface` (P54); `LiveSession` and the virtual clock of `:sim`; `AssetManifest`, `Doctor`; the picture
sheets of S06 and S01's needs table for what an episode asks for; S05's counts over players for the strangers.

**Gives** `Opening`, `OpeningClock`, `FirstChoice`, `EpisodeStandard`, `Missing`; `studioc missing`, `studioc first`, `studioc twins`, `tools/gold/price.py`.

## Decisions of this phase

- **The film ends in the phone.** Its last picture is the first picture of the phone, so skipping and watching arrive at the same place. A skip
  is one tap, dissolves in 300 ms and asks nothing.
- **Seen once is enough.** The film plays by itself the first time only. After that the episode starts in the phone and the film can be opened from the
  episode's page. This is remembered for the device, never in the save.
- **The poster is the first picture**, drawn before any decoder is asked for. A phone that cannot play the film shows its stills with the words and the sound.
- **45 seconds are story time, measured by the engine's own clock**, so the test takes a second, runs in the gate and gives the same number
  everywhere. The start of the app is measured apart, on a phone.
- **The report names the lines.** "46.2 s; these five waits cost most" is something a writer can act on. "Too slow" is not.
- **A count is a list.** Every number on the page opens into the files behind it, each with its reason: placeholder, stand-in, no licence, no second reader.
- **Read means read as it stands.** A second reader's yes carries the fingerprint of both texts. Change one word and that one line is open again, no other.
- **Money is typed by whoever spent it**, in the file beside the asset. The page adds and never guesses: unknown is written as unknown.
- **The standard is numbers of Episode 1**, not taste: seconds to the first choice, longest quiet stretch, sounds and pictures per hour, megabytes.
  A later episode that leaves the band is named with both numbers. It is a warning; the writer decides.

Order: 01 · then side by side 02 to 05 (B), 06 to 11 (C), 12 to 17 (A) · 18 to 20 · STORY 21 to 23 · 24, 25. Ring and rules as in Phase 54.

---

## P56.01 [S] :script:model: The opening and the standard as data

Files: `script/model/.../story/{Opening,EpisodeStandard}.kt`, tests. Tables `opening` (film, last picture) of an episode and `standard` (bands) of a title.
`firstChoiceMs = 45_000` is a value of the title. A title without them behaves as today.

Done when: [JVM] both come back the same; a film over 120 seconds or without words is refused by name

## P56.02 [U] :media:video: The clock of the opening

Files: `media/video/.../opening/OpeningClock.kt`, tests. Pure states: `Still`, `Playing`, `Leaving(from)`, `Phone`. Events: skip, end, back, a real call, the screen going
off, no decoder, failure, less motion. Away and back within ten minutes goes on where it was, later begins in the phone. `Phone` is always reached, whatever happens, at most
300 ms after a skip and one second after a failure.

Done when: [JVM] 20,000 random orders of events all end in `Phone`; skip at 0 ms; two skips are one

## P56.03 [U] :ui:phone or :app: The film before the phone

Files: `OpeningFilm.kt`, pictures. Full height, the picture never stretched, words at the bottom when the sound is off or the player wants them, one button "Skip", 48 dp,
at the same place from the first picture to the last. Sound only if the phone is not silent. No name of a studio, no loading ring.

Done when: [SHOT] first picture, middle, words, stills only, 360 dp and tall, font 2.0 · [JVM] skip is the first thing a screen reader meets

## P56.04 [U] The film becomes the phone

Files: the seam between `OpeningFilm` and the lock screen, pictures. The last picture and the lock screen lie exactly over each other; the film's sound goes out over 400 ms while the
phone's first sound comes. With less motion it is a cut.

Done when: [SHOT] ten pictures of the change from a skip and from the end

## P56.05 [S] Seen once

Files: one device setting (S11), the entry on the episode's page. Done when: [JVM] second start, story reset, new device, "watch again"

## P56.06 [U] :sim: How long until somebody asks

Files: `sim/.../FirstChoice.kt`, tests. Plays from `Resume` with the real director on a virtual clock until the first question can be answered, on every road that leads there, at each
pace. Gives the time and what it was made of: which line, how long typed, how long waited, how long the banner stood. A player who taps to go on is not assumed.

Done when: [SIM] the fixture's time equals the sum by hand to 50 ms; the same number twice

## P56.07 [U] The guard

Files: a test over every title that sets `firstChoiceMs`, `studioc first`. Red over the limit, with the five waits that cost most and the line of each.

Done when: [JVM] one long line added to the fixture turns it red and is named first

## P56.08 [S] :script:compiler: What is still missing

Files: `emit/Missing.kt`, `studioc missing`. Every asset an episode names, by kind: real, stand-in, placeholder, over its limit, without licence, without sidecar. Also what has no asset and wants
one: a voice without a transcript, a film without words, a picture without a description. Sorted by what the player meets first.

Done when: [JVM] fixture with one of each; a release build stops on the first with its place in the script

## P56.09 [S] The page of what is missing

Files: `tools/book3/gold/missing.py` or the CLI's own HTML. One page an episode, no names of the story in the repository. Done when: [DOC] read by somebody who did not build it, who then finds the last missing file in under a minute

## P56.10 [U] What it cost

Files: `tools/gold/price.py`, tests: it reads files beside the assets and never a pack, so it needs no compiler. From the sidecars: hours by hand, generated seconds, tries for each one kept, money and currency, bytes. Whole paise, no floating sums. Unknown stays unknown and is counted.

Done when: [JVM] 200 made sidecars against a sum by hand; one unknown is named and the total says "at least"

## P56.11 [S] The price page and the season's budget

Files: the same tool's page, written to `build/`. One episode by kind, the dearest ten things, what was thrown away, and the season: this episode times what the needs table says of the others, as a span and never one number.

Done when: [DOC] the page of the fixture on one sheet · [STORY] the real one

## P56.12 [U] :script:compiler: Twins

Files: `text/Twins.kt`, tests, after P42.06's rules. A language is a table beside the script. For every line: numbers, times, dates and sums kept; names as the cast has them in that language; fixed words of the glossary; marks and
emoji; a quoted line is the translation of the line it quotes; an answer that is a word can be typed in that language.

Done when: [JVM] twelve planted faults, twelve finds, each with key, rule and both texts; the good table none

## P56.13 [U] Papers, captions and what is spoken

Files: `text/TwinSources.kt`, tests. The same for papers, words of films and sounds, descriptions for the screen reader and names of things in pictures. Voices stay as they are; their captions are checked against their length: at most 17 letters a second.

Done when: [JVM] one hole in each kind is found; nothing a player can see is outside the list, proven against the delivered words of `:sim`

## P56.14 [U] The second reader

Files: `text/SecondReader.kt`, tests, `studioc twins`. A sheet for reading on a phone: the source, the translation, who says it to whom, a tap for yes, a line for a doubt. The yes is a row: key, fingerprint of both texts, reader's mark (two letters, never a name). `Read`, `Open`, `Changed`.

Done when: [JVM] one changed word opens one line; the translator's own mark does not count as a second reader

## P56.15 [S] Does it fit

Files: a pseudo-language a third longer, and Devanagari with its tall marks, over the fixture. Done when: [SHOT] bubbles, buttons, papers and captions at font 1.5: nothing cut

## P56.16 [U] tools: The feel, in numbers

Files: `tools/feel/measure.py`, tests. Reads a recording of a screen and gives the times: how long typing shows, how long a bubble takes to come and with which curve, how a list runs out, the gap between buzz and picture. Two recordings give one table of differences.

Done when: [JVM] on made recordings with known times it is right to one frame

## P56.17 [U] :sim: The standard

Files: `sim/.../Standard.kt`, tests. The numbers of an episode against the bands. Done when: [SIM] the fixture inside; a copy with a quiet stretch of three minutes named with both numbers

## P56.18 [S] titles/_fixtures/p56

A short episode with an opening film of six seconds made by `make_film.py`, three languages, sidecars with money, one of each thing missing in a second episode. Done when: [SIM] the robot plays both in three languages with one hash

## P56.19 [S] The strangers' sheet

Files: `docs/book3/gold/strangers.md`. Five players, their own phones, nobody explains. What to say at the door and nothing after, what to write down (stopped, frowned, laughed, with the minute), the one question at the end, when to cut and
when to stop: two rounds. No name, no recording without a yes, nothing in the repository. Done when: [DOC] a dry run with the fixture by somebody of the crew

## P56.20 [S] :app: Wired

`P56Wiring.kt`, the commands in `studioc`, ADR-3056. Done when: [BUILD] `mountCheck`, release build

## P56.21 [STORY] Every asset real

Zero in `studioc missing` for Episode 1. Waits for the story, its look and its voices.

## P56.22 [STORY] Three languages read on a phone

Every line `Read` in three languages. Waits for the text and two readers.

## P56.23 [STORY] Five strangers, then the standard

Two rounds at most; then the numbers of Episode 1 become the bands. Waits for five people and phones.

## P56.24 [U] The walk

By somebody who built none of it: from the icon to the first choice, once watching, once skipping, once blind, once deaf, in three languages. Done when: [SIM, SHOT] the walk in the report

## P56.25 [S] Gate and report

`phase-56-report.md` on one page: what is there, the numbers, what waits for whom.
