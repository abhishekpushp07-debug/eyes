# TAREEKH · the season · brief for every team

You are on one of 15 chapter teams. The owner's words: "isko highly engaging aur fun to play banao. Bore dom door karke." He gave Chapter 1 61/100 and wants 95+. The last version of Chapters 2 to 15 was a chat log you scroll: a wall of messages and an "Aage" button. **That is the thing we are killing.** We are building a picture-and-touch detective thriller for a phone, one language switch, Hinglish and English.

A stranger must (1) know what is going on, (2) want to know what comes next, and (3) do something with a thumb about every 20 seconds that is not "continue".

Work only inside `chapters/cNN/` and `review/cNN/`. Never edit `engine/`, `tools/` or another chapter. If the engine lacks something, write it in `review/cNN/engine-requests.md` and work round it with a custom play. No network, no installs, no image generator, no further agents.

## 1 · What makes it fun (the benchmark)

| Take from | What it does right | What you do |
|---|---|---|
| Ace Attorney | You catch a liar yourself: press a line, slam the paper that breaks it. Every success is followed by a new problem. | A `confront` is the peak of your chapter, not a quiz. The liar has a plausible story, gets rattled when pressed, and breaks in a line people will quote. Then something gets worse. |
| Duskwood | It happens on your phone, now, to people who write back. | `chat` and `call` scenes: short bubbles, typing dots, someone waiting for your answer. |
| The Case of the Golden Idol | You assemble the answer from things you saw. | The proof is in a picture or paper the player has touched. Nobody explains it before the player has it. |
| Telltale | A choice you dread, a clock, and somebody who remembers. | Two or more choices where both options cost something. Use `timer`, `bond`, and pay it back later in the chapter. |
| Papers, Please | Tiny physical jobs carry huge meaning. | Hands: rub, hold, drag, tear, turn a cap, hold your breath. The job IS the story moment. |
| Kao et al. 2024, 1,699 players | Curiosity was the strongest driver of enjoyment and the only predictor of free playing time. It came from not being sure you will succeed. Feedback helps when it is tied to your success. | Leave room to be wrong. Wrong answers are believable and get a fresh, in-character reaction. Save the big slam for a real win. |

**The rhythm of a chapter** (15 to 20 minutes): hook with danger in the first 30 seconds → a small win → the day's threat gets a clock → investigation with 3 different verbs → a warm or funny breather between people we like → a trap or a confrontation → the timed peak → the cost → a last image that turns something earlier upside down, and a cliffhanger.

**Boredom list. Any of these fails review:** two "continue" scenes in a row that could be one · a puzzle whose answer is already printed in the text · a puzzle that proves nothing new · the same verb twice running · a scene that only reports what we just saw · more than three speakers in a scene · a name we do not need · narration that tells the player what to feel · a choice where both roads give the same sentence.

## 2 · How people talk

Normal people. If a line sounds written, cut it. Hinglish as friends in Mumbai text it (Roman script, "nahi", "hai", "kya", no Sanskrit-heavy or court Urdu words: not "mulzim", "taameel", "gawah" but "accused", "ho gaya", "witness"). English is natural spoken English, not a translation of the Hinglish. Both carry the same facts and the same joke strength. Lines of 5 to 18 words. The player is always Mysa and is "tum" / "you"; her own lines are `Mysa|…`. Never show another character's point of view as the player's choice: if the source is on Abhishek's or Vikrant's phone, retell it as something Mysa sees, hears on a call, or asks them to do. 24-hour times ("21:15").

Voices: **Mysa** short, dry, exact. **Abhishek** warm, film talk, rates things in stars, "Tumne khaya, Vakeel sahiba?", never says her name before Chapter 14. **Inspector Kadam** (first name Vikrant; always call him Kadam) time first, three short facts, no adjectives, "Thamba." **Ira** "Ma'am", then one exact fact. **Philo** full polite sentences, says "madam". **~Khata** a cold register: "Darj." "Naam kata." Never a question mark. **Kunal** jokes when frightened, lower case, 😂. **Sai** (Kadam's daughter) ALL CAPITALS. **Maa** food instead of feelings. **Mrs Raizada** calls you "beta". Some humour in every chapter; it comes from character, not from commentary.

Handle with care: the 2016 case is "2016 ka case". Never describe what happened to the witness, never give her age, never joke near it. No method, substance or dose for any killing; no scene where anyone chooses to end their own life; deaths happen off the page. No real people, films, songs or brands.

## 3 · The season (SPOILERS, for you only)

**Premise.** ~Khata's list: six names, six dates. Daksh 22 Feb, Kunal 25 Feb 21:15, Lata 29 Feb, Narmada Salunke (Revaa) 4 March, Ratan 9 March, Mysa 9 March 21:00. Everyone on it is free because Mysa, a brilliant defence lawyer, won by burying a truth. Rules (Ch 2): the date does not move; a written confession to the police, or proof of innocence, strikes a name; if you lie to protect an accused, your name goes on.

**The truth.** Four people run the "court": **Datta** (stage lights; his baby died at a Matunga nursing home, bed 4), **V. S. Rege** (the judge of Court Room 6, also the "Judge Sahab" who sends Mysa a flower every morning), **Nandini Bhave** (the prosecutor who lost to Mysa three times) and **Philo = Philomena = Anjali**, widow of typist Ashok Sawant, killed by Kunal's car at Mahim, 3 June 2011, 21:15. Philo writes the names. **Mugdha Kamble**, who does captions, types as ~Khata; she is Ira's younger sister. **Ira Deshmukh = Godavari**, first witness of the 2016 case, younger sister of Revaa (Narmada Salunke). Ira, not the court, killed Daksh (swapped the bottle in slot four at 20:56) and Revaa (4 March, on the Live). **••417** is Ira's second number. Datta's traps (switch, panel, Papa's lamp) are the court's.

**Never reveal early.** Philo, Rege, Mugdha and Ira must look helpful and ordinary until their chapter. Fair clues are allowed; a character saying "suspicious" is not.

| Ch | Date | What the player lives | Must be true at the end |
|---|---|---|---|
| 1 Shaadi mein qatl | 22 Feb | Daksh dies at a wedding; the list; the swapped bottle; a deleted message comes back | Mysa's unsent words reach ~Khata and Kadam |
| 2 Teen niyam | 23 Feb | Who sent Kadam the words? Ratan. A bottle came in through the tent window at 18:03. The three rules. ~Khata asks the name of the Mahim widow; Mysa can't remember | The rules; the unanswered name |
| 3 Kinaara | 24 Feb | Somebody read Mysa's phone. The Kale company worked at all three places. Raju was paid to put a bottle in the crate. Abhishek's 2016 report | Kunal sends his location from the bridge at Mahim |
| 4 Sawa nau | 25 Feb | Save Kunal by 21:15: make him write it, or find the trap (a brass switch, a gift box) on his stage | Kunal struck off, alive, or hurt at 21:38 |
| 5 Chautha | 26 Feb | Daksh's memorial; Lata called the doctor six times; Mysa buried that in 2014. Daksh's film for his mother | Lata cleared; the player may have given ~Khata Dr Wadhwa's name |
| 6 Saatvin ghanti | 27 Feb | Hira the copy woman, the rice grain with the name Anjali, who reads Mysa's messages; the dance rehearsal; Abhishek's mother | ••417 sends three pages of Mysa's own cross-examination |
| 7 Untees February | 28–29 Feb | The office computer mirrors Mysa's chats. A night at the Matunga nursing home. Datta slips away | Mysa asked the witness 131 questions and never her name |
| 8 Jaal | 1 March | A trap for Datta at the court, with two different false stories to see which one leaks. Caught at the small gate; a constable told him | Four people; a fifth chair is kept for Mysa; Datta gets, or does not get, a minute at his child's grave |
| 9 Doosra haath | 2 March | Revaa will talk on Saturday at 19:00. The crate photos: the fatal bottle came from outside. Mysa lies to Kadam: "I asked Ira" | Mysa's lie is on paper |
| 10 Live | 3–4 March | Guarding Revaa; the live broadcast; 31 seconds; she dies in hospital | Abhishek arrested; Mysa takes back her lie and loses the office |
| 11 Saatvan naam | 5 March | Prove Abhishek's hands were on the light, using a wardrobe mirror. Application 7: Ira, 6 March. The judge and the flower man are one | Abhishek free; "I'll give you water in two minutes. Watch this time." |
| 12 Chhe March | 6 March | Ira is Godavari. A night at home. "I killed Daksh." | Ira goes with the police or walks out |
| 13 Rahi | 7–8 March | A midnight hearing by phone. Mugdha is ~Khata. Two of the four are Rege and Bhave. The player may admit both lies | One name missing |
| 14 Meri beti | 9 March, day | Papa's lamp. Two cups of water: Philo is Anjali. Papa's diary | Three roads for nine o'clock |
| 15 Nau baje | 9 March, evening | The last minute in Court Room 6. The endings | Everything pays |

**Season flags** (exact names; set them in that chapter, read them freely later): Ch 1 `RIG`/`GATE`, `went`/`far`, `sleep`/`awake`, `stay`/`late`, `yes`/`delay`/`no`. Ch 4 `KUNAL_WROTE`, `KUNAL_SAFE`, `KUNAL_HURT` (exactly one). Ch 5 `DOCTOR`. Ch 7 `WADHWA_DEAD`. Ch 8 `DIYA`. Ch 9 `LIED9` (always). Ch 11 `EARLY11`. Ch 12 `STAY12`/`LEFT12`. Ch 13 `HUM13`. Ch 14 `LAMP_GONE`. Other flags are your own: prefix them with your chapter, e.g. `c4_mirror`. If you read an earlier flag give `defaults` for a player who starts here.

## 4 · Your material

- `source/cNN.txt`: the full script of your chapter, Hinglish || English, with papers and pictures. It is far too long. Take the 20 to 25 per cent that is drama, puzzle or heart, and rebuild it as play. Facts of record (who, when, what is on a paper) stay true. Papers become something to touch.
- `source/cNN-grip-review.md`: what a reviewer found gripping and what sagged.
- `art/`: pictures. For your chapter `viewNN_1`, `viewNN_2`, often `objP….`, and clips `docP…` in `movies/`. Shared pictures you may reuse where they are true: `mysa screen callMysa grief album` (Mysa), `abhicall abEdit wait` (Abhishek), `vikrant` (Kadam), `offer near vanity` (Daksh, alive or in flashback only), `chai chair dadar morning fort edit desk cooper tiffin cuttings tent gate safe stage1 stage2 lawn guest twinphones evidence envelopes phoneMysa phoneVikrant phoneAbhishek phoneIra`. Look at them (Read the .webp) before you use one. Never show a face as somebody else. People without a picture get an initial badge.
- Two location pictures are not enough for 35 scenes, so **make pictures out of code**: papers, phone screens, CCTV frames, maps, chat threads, receipts, registers (`paper`, `screen`, `cctv`, `route`, custom plays), and use crops: `{art:'view04_2', x:70, y:40, zoom:2.2, tint:'red', fx:'flicker'}` gives a new shot. Do not use the same framing twice.

## 5 · The format

One file, `chapters/cNN/story.js`. Every string the player sees is a pair `[hinglish, english]`.

```js
TAREEKH.chapter(4, ({S,A,H}) => ({
  title:['Sawa nau','Quarter past nine'], date:['Shukravaar, 25 February','Friday, 25 February'],
  cover:{art:'view04_1'}, hook:['Aaj 21:15 par Kunal ka naam hai.','Tonight at 21:15 it is Kunal’s turn.'],
  threat:{label:['Kunal','Kunal'], time:'21:15'},            // a clock in the header counts down to it in story time
  recap:[[..],[..],[..]],                                    // 3 lines for someone who starts here
  line:[['06:35',[..]], ...],                                // 4 to 6 moments of the day, short labels
  sets:['KUNAL_WROTE','KUNAL_SAFE','KUNAL_HURT'], defaults:{RIG:true,went:true,sleep:true},
  people:[{id:'seema',names:['Seema'],name:'Seema',say:['Kunal ki dost','Kunal’s friend'],about:[..]}],   // only new or changed people
  evidence:{ mirror:{title:[..],text:[..],art:'view04_2'} , ...},   // cards for the diary and for confront/link
  questions:[{q:[..],from:'sceneId',to:'sceneId',a:[..]}],          // omit "to" while it stays open
  scenes:[ S('p1',{...}), ... ]
}))
```

**Scene** `S(id,{…})`: `time:'21:03'`, `place`, `art`, `title`, `text:[[hi,en],[hi,en]]` (one pair per line; `Speaker|words` or narration), `goal`, `hints:[pair,pair]`, `actions:[A(…)]`, `spots:[H(…)]`, `play:{…}`, `win:A(…)`, `variants:[{if:…, …fields to replace}]`, `mood:'quiet|crowd|train|still|tense|night|rain'`, `sfx:'sting|heart|buzz|door|thunder|whoosh|glass|siren|train|bell|click|paper'`, `slam:pair` (a word stamped across the picture on entry), `shake:true`, `timer:{sec:25, say:pair, goto, set}`.
**Part card**: `S('p2',{part:2, at:1, jump:pair, title, ask:pair, text:[3 pairs], actions:[A(pair,'next')]})`. 4 to 6 parts per chapter.
**End**: `S('end',{end:true, title, text, next:pair})`; `next` is the teaser for tomorrow. Several end scenes are fine.
**Action** `A(label, goto, {set:'FLAG'|['A','B'], if, unless, note:'evidenceId'|[…], bond:{kadam:1}, toast:pair, learn:pair, head:pair})`. `goto:null` stays in the scene. `toast` is one short line such as `['Kadam ko ye yaad rahega.','Kadam will remember this.']`: use it only if something later reads it. `learn` is the green card after a puzzle: what it proved.
**Spot** `H(x, y, label, goto, {say:pair, once:true, secret:true, …})`, x and y in per cent. `secret:true` hides the marker: the player finds it by curiosity and gets a "Chhupi cheez" reward.
**Conditions** `if`: `'A'`, `['A','B']` (all), `{any:['A','B']}`, `{not:'A'}`, or `f=>…` on the flags (`f.bond_kadam` is a number).

**Art** for a scene: an id; a shot `{art,x,y,zoom,tint:'night|dawn|red|sepia|cold|tv',fx:'rain|dust|flicker|grain|embers|lightning'}`; `{paper:{style:'court|news|note|receipt|register|notice|form|diary|card',head,lines:[pair],foot,stamp,strike:[i],mark:[i],hand:true}}`; `{screen:{head,sub,lines:[…]}}` (a phone); `{cctv:{cam:'CAM 4',at:'20:53:12',art,note}}`; `{film:'V0105'}` (a clip in `movies/`); `{face:'kunal'}`.

**Plays.** Mix at least eight kinds.

| type | data | the player |
|---|---|---|
| `confront` | `who, lines:[{t,press}], lie:i, cards:[evidenceIds], proof:'id', wrong:{id:pair}, miss:pair, win:[pairs]` | presses lines, then slams a card on the lie |
| `chat` | `with:'kunal', head, lines:[pairs], wait:ms` then `actions` as quick replies | reads a live thread, answers |
| `call` | `with:'maa', lines:[pairs]` then `actions` | a phone call with a live wave |
| `search` | `art, dark:true, finds:[{x,y,r,name,say,must,note,secret}]` | sweeps a torch, finds things |
| `spot` | `a:{art,label}, b:{art,label}, spots:[{x,y,r,ok}|{x,y,r,why}], need, miss` | flips two pictures, taps what changed |
| `scrub` | `frames:[{at,art,t}], ok:[i], button, why:{i:pair}, miss` | runs footage back and forth, stops on the frame |
| `line` | `paper, ok:[i], need, why:{i:pair}, miss` | finds the line that matters in a document |
| `redact` | `paper, hide:[i]` | rubs off black ink with a finger |
| `tear` | `paper, cols, rows` | puts a torn page back together |
| `order` | `items:[pair] (true order), times:[…], wrong` | rebuilds what happened |
| `match` | `heads:[pair,pair], pairs:[[pair,pair]…], wrong` | joins two sides |
| `pick` | `cards:[{t,art,ok}|{t,art,why}], need, button` | chooses the ones that hold up |
| `link` | `cards:[evidenceIds], pair:['a','b'], wrong, say` | pulls a thread between two clues |
| `sort` | `left, right, cards:[{t,side,why}]` | flicks cards left or right, fast |
| `lock` | `pad:'digits'|'words', answer, words, label, wrong` | opens a phone, a safe, a file |
| `listen` | `len, marks:[{at,kind,t}], ok:[i], why, miss` | finds the wrong sound in a recording (kinds: door step ring voice train glass engine tick clap click water) |
| `hold` | `sec, label, slip` | keeps a finger steady while something passes |
| `beat` | `zone:[.42,.58], speed, label, button, miss` | acts at the exact moment |
| `route` | `nodes:[{id,x,y,t}], edges:[[a,b]], path:[…], wrong` | draws a way across a map |
| `bet` | `key:'X', who:[peopleIds] or options:[pairs], ask, seal` | seals a guess; opened later by `reveal:{key,right,yes,no}` |
| custom | `type:'c04_switch', …` in `chapters/cNN/play.js` | the signature moment of your chapter |

**Custom play** (`play.js`): `TAREEKH.play('c04_switch', api => { … return {solve(){…}, stop(){…}} })`. `api` has `frame` (the 16:9 picture box, `container-type:inline-size`), `controls` (under it), `data` (your play object), `flags`, `el(tag,cls,text)`, `button(cls,label,fn)`, `photo(id,cls)`, `t(pair)`, `say(pair)`, `miss(pair)` (a wrong try: buzz, count, message), `win({set})`, `save(obj)`/`part` (survives reload), `sound(name)`, `buzz(ms)`, `shake()`, `slam(pair)`, `raf(fn)` (stops by itself). `solve()` must finish it through the same handlers a thumb uses; the test player calls it. Touch and mouse, works at 360 px wide, never needs sound, no countdown shorter than 15 s without a retry. Styles go in `chapters/cNN/style.css`, every selector starting `[data-ch="NN"]`.

## 6 · Gates (the checker enforces these)

30 to 46 scenes · first play within two scenes of the opening · 12+ plays of 8+ kinds, none more than 3 times · 1+ `confront`, 1+ `bet`, 1+ `timer`, 2+ `chat`/`call`, 1+ custom · never more than two scenes in a row without a play, a real choice or something to find · 4+ real choices, 3+ of your flags read later in the chapter, 1+ stretch where two players see different scenes · 3+ secrets · at most 45 words of text and 5 lines per scene · goal at most 90 characters · every puzzle has 2+ hints and a `learn` · every speaker is in the people list · both languages everywhere · all roads reach an end, no dead ends.

`node tools/check.cjs NN` (rules and every road) · `python3 tools/play.py NN --lang hi|en --size 390x844 --shots` (a real browser plays it; pictures land in `review/cNN/shots/`) · `python3 tools/sheet.py NN` (all screens on one sheet). The tools queue for the browser by themselves; do not start Chrome yourself.

## 7 · Score sheet (100). 95 is the bar.

Hook in the first minute 10 · I know who, where, what now 10 · something new to do every 20 to 30 s 15 · puzzles fair, clever, physical 15 · suspense that climbs and a real clock 10 · choices that hurt and come back 10 · people I would text, dialogue that sounds spoken 10 · looks and moves like a premium game, no two screens alike 10 · payoff, twist, last image, "one more chapter" 10. A reviewer gives marks per line with evidence, never a round compliment. Nobody here has watched a real player, so nobody may call a score "proven".
