# Engine notes for builders, critics and finishers

Read `BRIEF.md` §5 first. This file is what the code really does. Do not edit `engine/` or `tools/`: write what you need in `review/cNN/engine-wishes.md` and the editor will add it.

## Where your work goes
`chapters/cNN/story.js`, `chapters/cNN/play.js` (custom plays, drawings), `chapters/cNN/style.css` (every selector starts `[data-ch="NN"]`), `chapters/cNN/art/*.webp` (extra pictures made by you, e.g. crops; ids must be unique: `c04_…`).
Picture, film and sound ids must appear in your files as plain quoted words (`'view04_1'`), never glued together from parts, or the build leaves them out.

## Test
- `node tools/check.cjs 04`: rules, words, languages, every road.
- `python3 tools/play.py 04 --lang hi --size 390x844 --shots`: every screen before and after solving, then two random full plays. Exit code 1 if anything is wrong. Look at the pictures: `python3 tools/sheet.py 04 390x844-hi` then Read `review/c04/sheet-390x844-hi-1.jpg` and so on.
- `--only idA,idB` for a few screens. `--slow` runs in real time (typing, stamps, films): use it for your signature moment. `--walks 6` for more random plays.
- Sizes that must work: 390x844, 360x640, 844x390, 1280x800. Both languages.
- Two browsers at a time for the whole team: the tool waits for its turn. Test in batches, not after every line. Never start Chrome yourself, never `pkill`.

## The page
Phone upright: picture on top (16:9 for anything placed on a photograph; taller, about 42% of the screen, for `confront line redact tear order match pick link sort lock listen hold beat`, or your own play with `tall:true` in the play object). Then place and time, title, lines, the goal with a flag, controls, choices, hint. Scenes without a play or spots fill the screen with the picture ("cinema"). The part card and the end card are special. A phone lying flat puts the picture left and the words right, so controls must also work in a column 300 px wide and 300 px high.

## api, for a custom play
`frame` picture box (sizes in `cqw`), `controls` box under it, `choices` (buttons of the scene, for chat and call), `data` your play object, `scene`, `flags`, `part` what you saved.
`el(tag,cls,text)`, `button(cls,label,fn)` (use `'t-choice main'` for the big one, `'t-choice'` for others), `icon(name)`, `t(pair)`, `u(word)`, `copy(pairs)` speaker lines, `photo(id,cls)`, `face(person)`, `visual(spec)` any art spec as a node, `paper(spec)`, `person(id)`, `evidence(id)`.
`say(pair)` message under the play · `miss(pair)` wrong try (counts, shakes, buzzes) · `win({set:'FLAG'})` · `save({…})` keeps state after a reload · `secret(key)` hidden find reward · `note(ids)` adds clues.
`sound(name)`, `buzz(ms)`, `shake()`, `slam(pair)` stamp, `pulse(true|false)` heartbeat, `raf(fn)` animation that stops by itself, `later(fn,ms)` a timeout that stops by itself (30 ms in fast test runs), `fast` true in test runs, `calm` player wants no motion, `lang`.
Return `{solve(){…}, stop(){…}}`. `solve()` goes through the same handlers as a thumb and must end in `win()`.
Use pointer events, `touch-action:none` on things you drag, targets of 44 px or more, and give a second way without precise dragging.
Drawings: `TAREEKH.art('c04_map', (box,c) => stop?)` and then `art:{draw:'c04_map'}`; draw with elements, SVG or a canvas inside `box`.

## Sounds
`click tick type note win error shutter paper whoosh slam sting heart buzz door latch thunder glass siren train bell ring clap water step engine voice breath`. Moods for a scene: `quiet crowd train still tense night rain`.

## Ready-made pieces to build with
Classes: `t-choice`, `t-choice main`, `t-tool`, `k-two` two buttons side by side, `k-line` a line to tap (`aria-pressed`), `k-count`, `k-tip`, `k-cap` small text, `k-chip`, `k-strip` sideways list, `k-pad` full-size touch layer, `k-ring` found circle, `k-slip` paper card, `t-paper <style>`, `t-screen` phone.
Colours: brass `#efbd72`, paper `#f3e8cf`, ink `#2a1f16`, red `#ff5a42`, green `#7fc7a0`, night `#0b0c0e`. Fonts: `Title` (serif, headings and handwriting in italic), `Reader`, `Mono`.

## Added after the designers asked (29 Dec, 11:00)
- `win:A(…,{quiet:true})`: the "found out" card without chime, vibration or star, for wins that hurt.
- `confront` with `quiet:true`: no stamp, no shake, no sting. `api.miss(pair,{quiet:true})` counts without noise.
- `call` with `ring:false` and `kind:['Voice note','Voice note']`. `hold` shows the scene's `actions` as a way out.
- `order` has an eye button to look at the picture behind it.
- `reveal` prints the chosen option of a `bet` with `options`. `secrets:1` on a play object counts hidden things a custom play gives through `api.secret()`.
- The name "Abhi" no longer links to Abhishek: write "Abhi" (now) freely. Hours 00 to 03 say "raat". Part cards may use any art.
- `python3 tools/play.py NN --flags DIYA,DOCTOR,LEFT12` starts with those season flags. The tour now also reaches scenes that need them.
- Daksh has one face now: `vanity`, `ritual1`, `ritual2`, `shows`. Do not use `offer`; use `bottle`, `distant`, `guest` only where his face cannot be seen.
- `review/continuity.md` holds the facts all chapters share.
- Custom plays with their own clock: set `ownTimer:true` in the play object, read `api.timerOn` (false when the player switched timed choices off), and call `api.timeout()` at zero: it takes the scene's `timer` road.
- Clue cards whose picture is a paper, a phone screen or a drawing now show it small in `link`, `confront` and the diary.
- `check.cjs` also tries every road without the single flags in `defaults` (DOCTOR, DIYA …).
- `again:'sceneId'` or `again:{goto:'sceneId',label:[..]}` on an end scene: a button that goes back to that scene (for chapters with several endings).

## The look (editor, 11:30)
Everything must look photographic: real light, texture, depth of field, grain. No flat vector drawings, no outlined figures, no clip-art objects next to photographs; the owner refuses anything cartoon-like. Best source: a dark, tight, relit crop of a real picture. Next: composites of real pictures. Next: a small rendered scene with proper light. People only as sleeves, hands, shadows or soft dark shapes. Papers, phones, maps, CCTV and waveforms are drawn by code and are fine.
Two processor cores serve every team: a render may take about 3 minutes of processor time, not more (small size, few samples, denoise, grain). Relit crops of real pictures cost nothing.
- `desk:<art spec>` on `line`, `redact`: the paper lies on that photograph. Papers are larger on upright phones now. The clock badge no longer stretches on a flat phone. Remove your own workarounds for these.
- `api.choose(i)` takes the scene's i-th open action from inside a drawing; `api.set('c05_x')` sets a flag without winning; `TAREEKH.fx.add('c05_steel',({tone,hiss}) => …)` adds a sound of your own.
- Shinde and Tambe have faces for the whole season: `face-shinde`, `face-tambe`. If your chapter overrides them in `people`, add `face:'face-shinde'` or `face:'face-tambe'`.

## Touch (29 Dec, 13:10): important
A rule in `ui.css` used to cancel every dragging finger on `button` elements; it is repaired. Test each play that is dragged, held or rubbed with a real finger: `python3 tools/touch.py 08 --scene kamra --on .t-frame --path "20,60 45,60 70,40" --ms 1200` (browser touch events; `pointercancel` in the answer means the gesture broke). Elements you drag on still need `touch-action:none` in your css.

## Engine news (30 Dec, 01:00)
- A thumb lifted over a choice that has just appeared no longer presses it (all chapters).
- The button after a green card shows the label of your `win` action (it used to say "Aage badho" always).
- A clock on a `chat` or `call` starts when the choices are there. `timer:{quiet:true}`: no heartbeat, no sting.
- So every `win` label is now a real button: write it as what the thumb does next ("Khidki se jhaanko" / "Look through the window"), never as a report ("Message khola"), and never as a spoiler of the next screen.

## Shared with Kotlin
- `model.js` (conditions, view, step, start, carry) and `score.js` (points) are the rules. The same rules are in `kotlin/core`. After a change to either, change both and run `kotlin/check.sh`.
- No functions in `story.js`: conditions are data. `tools/export.cjs` refuses code.
- New pictures drop in by name: `art/shot-NN-scene.webp`, `movies/clip-NN-scene.mp4`, `art/face-id.webp`. The list is `assets-wanted/WANTED.csv`.

## Version 1.1 (30 Dec)
`chapters/cNN/plus.js` loads after `story.js` and changes it: `TAREEKH.plus(n, ({c,at,act,addSet,quiet,turn,every,before,after,first,keep,drop,echo,papa,part}) => {…})`. Text for new scenes' context goes into `context.txt` as usual.
- `echo(scene, condition, hi, en, {at,swap,also})` one line that only appears when the player did something. A line may hold `{n_flag}` or `{lies}`.
- `keep('flag')` carries a flag to later chapters. Flags starting `bond_ bet_ led_ papa_ pin_ n_` are always carried.
- `book:{name:'led'|'papa',from,to,at,max,lie,days,by}` prints pages of the Ledger or of Papa's diary. The lines are in `ledger.js`.
- `reveals:[…]` opens several envelopes. `hush:true` no points on this page. `threat:null` no countdown.
- New plays in `kit2.js`: `pen build still join cover glimpse`. New options: `hold` breath, marks, burst; `chat` waits, quick; `confront` tap.
- `more.js` holds what surrounds the story: opening cards, tea hosts, rules, doors, wall, margin notes, calendar. `plus.js` in `engine/` draws them.
- Tests: `tools/season.py` whole season fast, `tools/gated.py` whole season with opening cards and breaks, `tools/fingers.py` real touches at normal speed.
