# Tareekh · 03 / Kinaara

**Thursday, 24 February 2028 · Mumbai**

## Pehle khelo

Download the folder's **Tareekh-03-Play.zip** on GitHub or use the complete Build ZIP supplied in the chat. Extract it and open **Tareekh-Chapter-03.html** in Chrome or Edge. The game runs locally. A file preview can disable buttons. The one HTML has the entire game, fonts, film, sound and evidence inside it.

1. Chapter 02 V3 ke aakhir mein apne faislon ki JSON nikaali thi toh **Pichhle faisle** se kholo. Usi browser ki saved game try kar sakte ho. Kuch phones par alag local files ek doosre ki save nahi padh paati hain. Aise mein nau jawaab haath se bhi mila sakte ho.
2. Film ke liye **Kal raat**. Bina film ke **Seedha khelo**. Pichhle jawaab pehli baar badalne par game khulta hai. Shuru karne ke liye kisi doosri file ki zaroorat nahi hai.
3. Naam aur phone upar dekhte raho. **03** mein diary, **Kaun?** mein log, **Kaagaz** mein saboot hain. Film ke neeche waqt dabaa kar dekho. Jaanch aur apne faisle alag hain. Apne faisle badloge toh aage ka khel phir se chalega.
4. **Aa** mein akshar, rang aur khel ki awaaz badal sakte ho. Shuru ki film ka apna volume hai. Chapter ke aakhir mein JSON rakho. Browser ka data hataane se save aur diary mit sakte hain. Notes local hain aur file mein nahi jaate.

The chapter deals with death, bereavement and a breach of privacy. The story PDF follows one route and shows answers. Read the guide, source tables, tests and production notes after playing.

## Rebuild the player

From the extracted Build ZIP or the chapter directory on GitHub, run these commands with Python 3.9+ and Node 20+.

```sh
python3 build.py
node verify.cjs
sha256sum --check SHA256SUMS
```

The Python build uses only the standard library. No other chapter or external download is required. The last command checks the released files before local customisation. The repository also includes smaller convenience archives outside the manifest. Tareekh-03-Assets.zip is the source-only package. Extract it, run the first two commands and open the newly built HTML. The full Build ZIP contains the player and both PDFs as well.

## How the content is stored

- assets/chapter.json is the playable script. Array order is authoritative. Treat event IDs as opaque strings. Keep original IDs when revising a passage. A guard such as WENT includes a row when set. A minus excludes it. Multiple terms must all hold.
- assets/player.html contains the UI, scene reader, SVG drawings, choices, replay logic and Chapter 02 V3 import. assets/previous.json is the earlier decision schema. assets/people.json feeds the context-sensitive directory. The final player embeds these three data sets. There is no network service.
- For a question, display o[].a, then o[].r, in order. A look is a preview. Retry only when the question has retry and the selected option has x. Other choices stand. Apply f on completion, ff only on a first success. Show references from ref, attachments from m and option unlocks from p. Never open the whole evidence catalogue on launch.
- Evidence.csv and Decisions.csv are working indexes. CSV choices start at 1. In JSON they start at 0. Fields used for logic are authoritative in chapter.json. The 12 files in plates/ export the original SVG diagrams used for five exhibits. Edit the generators in player.html to change gameplay drawings.
- Story photos, film fragments, phone calls and voice notes are presented through authored descriptions, frames and transcripts. They are not full live-action footage or actor recordings. The actual 30-second portrait recap and a bottle click are in assets/. The recap uses a specially generated stage illustration, burnt-in captions, original location sound design and no music. A transcript is in motion/recap.vtt. The text route works without audio or video.
- To optionally re-render the intro in a disposable working directory, install @napi-rs/canvas 0.1.100 for Node and FFmpeg with libx264 and AAC. Run `sh motion/render.sh` then rebuild. This recreates intermediate JPEG frames and a WAV in motion/. Different encoders can change checksums. All rendered assets required by build.py are included.
- The guide's editable text is in Guide-source.txt. The PDFs are reader and editorial deliverables. The build target is the playable offline HTML. This folder is not a native Android project.
