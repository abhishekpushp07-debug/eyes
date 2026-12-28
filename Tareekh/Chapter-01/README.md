# Tareekh · 01  /  Shaadi mein qatl

**22 February 2028 · Mumbai**  
Private Chapter 1 package. Begin with the game. The guide and two tables contain spoilers.

## Khelne ka tareeka

1. ZIP extract karo. Tareekh-Chapter-01.html ko Chrome ya Edge mein kholo. File preview mein buttons band ho sakte hain. Internet ki zaroorat nahi hai.
2. Pehli baar film se shuru karo. 75 second mein pehla sawaal aur tumhara kaam dono milenge. Seedha khelo mein bhi pehle jurm ki jhalak milegi. Sirf padho mein ek chuna hua raasta hai.
3. Phone par naam dekho. Usi insaan ki taraf se jawaab do. Kaun? aur Kaagaz mein ab tak ki jaankaari milegi. Kaagaz kholo, Nishaan lagaao, phir Saath dekho se chaar cheezein tak milaao.
4. Wahi browser aur wahi file rakho. Resume ke liye local storage ki permission chahiye. Private browsing, storage clear karna ya file ka path badalna progress mita sakta hai. Yahaan se badlo ke baad waale faisle phir lene honge.
5. Story PDF ek chune hue raaste ki kitaab hai. Khelne ke baad guide padho. Dono mein Chapter 1 hi hai.

## Build the offline player

The ready HTML embeds the MP4, fonts, visual, chapter and reader. There is no server, account, SDK, package manager or online request needed to play. This is an offline web edition. There is no Android application or Kotlin project in this delivery.

Use a local Python 3.9+ interpreter from this folder. An unchanged build should match the SHA-256 entry for the included HTML. Back up your own changes before rebuilding.

    python3 build.py
    node verify.cjs

Windows can use py -3 build.py. The Python builder has no third-party dependencies. Verification uses Node 20+ with built-in modules. Run it on trusted local source only. It loads the actual route code in the HTML. Changes to the protected story IDs or events may require new acceptance assertions.

## Editing map

- assets/chapter.json is the source of truth. ev is the ordered event list. i is a stable string ID. k identifies type, t carries copy or a paper ID. phone changes perspective. to identifies a conversation. beat carries narration. q contains actions or choices. m attaches media, ref references evidence. p holds the paper archive, media holds descriptions, words and close details. roads holds replay points.
- For each question, o is the options list. a is the visible answer, r is the result, f holds flags and p adds evidence. Respect conditions in g. An x option only forces a retry where retry is enabled. Optional looks can return to the same prompt. Preserve ID spelling, order and the distinction between a failed deduction and a permanent decision.
- assets/people.json feeds the character and recap panels. assets/player.html is a template. Open the built HTML to play. Text changes in the CSVs or PDFs do not change gameplay.
- Evidence.csv lists papers and media with event links. Decisions.csv lists the prompts, selected copy and outcomes for handoff. Use the JSON and player for exact gates. Guide-source.txt is the editable text of the 20 guide pages.
- assets/opening.mp4 is a finished portrait film with original instrumental music and on-screen text. assets/opening.vtt is an optional text track. No narrator is needed. Story calls, voice notes, CCTV and photos appear through written dialogue, transcripts and descriptions. These are the playable exhibits. Additional recorded performances and photoreal footage are outside this edition.
- The supplied revised Chapter 1 HTML and records were used together with the accompanying 120-factor judgment. Original attachments and unrelated chapters are excluded. The cover and game fonts come from the supplied game. Keep Fonts-OFL.txt with the fonts.

## Optional film edit

The player rebuild above uses the included MP4 unchanged. For motion editing only, use an environment with Node 20+, @napi-rs/canvas 0.1.100 and FFmpeg with libx264 and AAC installed. These optional tools are not bundled. The original instrumental track is film-source/score.flac. Text and scene timings are in film-source/render.cjs. Keep the nine subtitle timings in sync with opening.vtt.

    node film-source/render.cjs
    sh film-source/render.sh

The first command produces nine preview stills. The second exports 1,800 frames and writes film-source/opening-new.mp4. It will not overwrite an existing movie. Review the result before replacing assets/opening.mp4 and running the Python builder again. Encoding and fonts may vary by system.

## Acceptance

Read Validation.txt for the tested scope. SHA256SUMS covers files in this release, excluding the checksum list itself. The decision and evidence tables are editorial exports. No material beyond this one chapter is needed for the HTML build.
