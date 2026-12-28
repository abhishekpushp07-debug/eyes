TAREEKH    /    01    /    SHAADI MEIN QATL
Interactive picture edition  •  Aftercut  •  Mumbai

KAISE KHELEIN

ZIP se files nikaalo. Tareekh-01-Aftercut.html ko Chrome ya Edge mein kholo.
“Kahani suno” se Mysa ki Hindi awaaz mein shuruaat hogi. Film 56 second
ki hai. Phone seedha pakadne par vertical cut khulta hai. Chauda frame
chahiye toh shuru karne se pehle phone ghumaao. Menu mein film phir se
dekh sakte ho. “Seedha khelo” se pehli tasveer turant khulegi.

• Parda kheecho. Tasveer par gol nishaan chhoo kar sawaal poochho.
• Waqt waale buttons se ek hi jagah ki do tasveerein badlo. Farq dikhe
  toh tasveer par chhoo kar uski jaanch karo. Galti par bhi khel jaari hai.
• Dadar mein “Khidki” se train dekho. Ungli ya mouse se sheesha saaf karo.
  Enter bhi chalega. “Phone uthaao” se waapas. Seedha list kholna bhi theek hai.
• Clip ko rok kar teeron se ek-ek frame dekho. Tasveer ka kona dabaakar
  use bada kar sakte ho. Diary mein suraag aur baatcheet dono hain.
• Kuch faislon se badalta hai ki tumne khud kya dekha aur kya sirf suna.
  Peechhe jaane waale teer se apna faisla badal sakte ho.
• D se diary, M se awaaz aur Ctrl+Z se ek kadam peechhe.
  “Mysa ko suno” se us pal ki awaaz dobara sun sakte ho.

SAVE AND PRIVACY

The standalone HTML includes both openings, evidence, music, voices, scenes
and controls. It works offline. Local progress depends on browser storage.
Keep the same file location and profile. A private tab, a changed path or
cleared browser data may lose progress. The earlier edition has a separate save.
No login, network, microphone, camera, analytics or online sync is used.
The included story assets contain spoilers. Keep this build private.

THIS EDITION

Chapter 1 only. This interactive adaptation shortens and rearranges dialogue
for the picture puzzles. It opens at the wedding and reconstructs the same
day. The images use the supplied character reference. The films combine
illustrations, animated records and generated motion, with an original
synthetic Hindi narrator. Nine in-game moments have additional narration.
The rest of the exchanges are readable in Roman Hindi. The videos depict
fictional events. There is no need to install an app or connect to a service.

BUILD

Use Python 3.9+ in this folder and run python3 build.py
The finished assets are included. The script writes the self-contained
HTML. Edit src/story.js for the scenes and src/puzzles.js for interactions.
Fonts and licenses are under fonts. The source of the optional window effect
is src/window.js. Other motion is in src/live.js and src/film.js.

Optional movie production needs Bash, Node 24 with @napi-rs/canvas 0.1.100,
and FFmpeg with H.264 / AAC support. In order, run
  bash render/film.sh
  bash render/portrait.sh
  bash render/window.sh
  node render/shows.cjs
  python3 build.py
The other investigative clips are supplied as finished MP4 masters.

TESTS

Install Python Playwright and provide a Chromium executable with H.264/AAC.
  python3 qa/film.py /path/to/chromium
  python3 qa/playthrough.py /path/to/chromium
These checks cover unmuted startup, seeking, handoff, replay and skip, plus two
different routes through the chapter in offline Chromium. They test touch and
desktop viewports, wrong answers, revisiting choices, diary, save and resume.
They do not certify physical phones, all branches or a native Android build.
