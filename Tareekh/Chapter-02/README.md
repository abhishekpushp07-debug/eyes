# Tareekh · 02 / Teen Niyam · V3

**23 February 2028 · Mumbai**  
Pehle game kholo. Guide, validation notes aur tables mein answers hain.

## Khelo

1. ZIP extract karo. Tareekh-Chapter-02.html ko Chrome ya Edge mein kholo. Preview mein buttons band ho sakte hain. Player, game ki saari files aur film isi ek HTML mein hain.
2. Pehle chapter ke jawaab yaad hain toh **Kal ke faisle** kholo. Agar browser purane offline game ka poora save padh sake toh usse aath jawaab le sakte ho. Varna khud chuno. Badalne ki confirmation se sirf Chapter 2 ka raasta reset hota hai.
3. Naye player ke liye **Kal raat** pe 30 second ki film hai. **Seedha khelo** mein chhoti recap bhi hai. Kal ke jawaab nahi chune toh game kitaab waali shuruaat lega. **Sirf padho** ek tay raaste ki kitaab hai.
4. Phone ke oopar naam dekho. Uski taraf se jawaab do. **Kaun?** mein log aur **Kaagaz** mein mili hui cheezein hain. Chaar tak ko nishaan laga ke saath dekh sakte ho. Paanch second buttons waale film ke nakshe mein alag alag second chuno. Screen chhoti ho toh usi ke saath likhe lafz padho.
5. Beech mein band kar sakte ho agar browser local storage ki ijaazat deta hai. Wahi file aur browser use karo. Private browsing, file ki jagah badalna, ya browser data mitaana save ko hata sakta hai. **Yahaan se badlo** ke aage ke faisle phir se lene honge. Khatm hone par apne faisle JSON mein rakh sakte ho. Is edition mein us file ko import karne ka button nahi hai.

6. **Meri diary** ke liye upar **02** ya **Kaagaz** kholo. Kisi waqt ko chhoone se us phone ki shuruaat phir padh sakte ho. Jo phone abhi mila nahi hai woh yahaan nahi dikhega. 12 sawaalon par apna andaaza 280 characters mein likh kar **Note rakho** dabaao. Kisi ko bheja nahi jaayega. Faislon ki file mein bhi nahi dikhega. Notes isi browser mein hain, shared device par kisi aur ko dikh sakte hain. Raasta badalte waqt uske aage ke notes bhi mitenge.

## V3

Start a new Chapter 2 save for this edition. The earlier Chapter 2 save is separate. Keep using the same copy of the HTML to resume. The downloadable file with the V3 suffix and the unversioned HTML inside this ZIP are identical. Browsers may assign them separate local storage. The PDF shows one route. For alternative conversations, play the HTML.

## Offline rebuild

Use Python 3.9+ in this extracted directory. No install or network access is required to rebuild the playable HTML. An existing HTML with this filename will be replaced. Edit the source, keep a copy, then run

    python3 build.py
    node verify.cjs

Node.js 18+ is only needed for the route checks. To verify an unmodified release on Linux, run

    sha256sum --check SHA256SUMS

### Source map

- assets/chapter.json holds only the Chapter 2 script. Preserve event order in ev. Event IDs are stable strings and do not sort chronologically. Use the g guard for required or excluded flags. For questions, o holds choices, a is text, r is response, f sets flags and ff rewards first attempts. A choice with x leads to another attempt only when retry is set. Keep option indices stable for old saves. If they change, version the storage key.
- assets/people.json holds the staged character directory and recaps. assets/previous.json replays flags from a completed earlier save without embedding another chapter. The import reads tareekh_01_qatl_v1 only on request. New player state uses tareekh_02_niyam_v3.
- assets/player.html includes the HTML, CSS, JavaScript, interaction logic, SVG diagrams and asset placeholders. Visual samples show selected moments. Voice notes and case footage are represented through text descriptions, transcripts and where relevant diagrams. They do not depend on voice or camera files.
- assets/cover.png is original cover art. assets/opening.mp4 is a 30-second portrait film with onscreen text and original instrumental music. Fonts and the SIL Open Font License are included. The optional motion folder contains score.flac, a caption transcript, and animation source. For an optional film re-render use Node with @napi-rs/canvas available, FFmpeg with libx264 and AAC, then run sh motion/render.sh. It creates motion/opening-new.mp4. Inspect it before copying to assets/opening.mp4 and rebuilding. No motion dependencies are needed to play the included film.
- Decisions.csv and Evidence.csv are reference exports. The JSON is authoritative for gating, timing and outcomes. Open text as UTF-8. Tareekh-Chapter-02.pdf follows one reading path. Tareekh-02-Guide.pdf and Guide-source.txt contain the 20-page editorial guide. The HTML builder does not regenerate the editorial PDFs or CSV.
- Validation.txt records what was tested. These files are for a self-contained web player. Native Android source and APK are outside this package.

## Notes for V3

Kal ke faisle now carries the sandwich and the actual nightly line from Chapter 1. The browser can read a complete Chapter 1 save only if both files share local storage. You may enter the same eight answers by hand. Prior Chapter 2 histories use different keys and will not be loaded.

The suite comparison and the report crop both live in assets/player.html as original SVG drawings. To change those puzzles, pair each view and each written description with its corresponding option in assets/chapter.json. The camera samples are diagrams. They do not establish the identity of an unrecognizable speaker. The audio, news and wedding scenes inside the story are told through dialogue, written sound cues and visual records. No required media streams from outside this package. The opening film is included.

Choice 394 comes back at the 15.34 chat. 412 affects the duty, caption challenge, lunch departure and television edit. 508Q belongs to Mysa and also reads Chapter 1's ATE. 554Q reads Kunal's request, with the evening result at 594a or 594b. Preserve 448's removal of the first photograph in both forks. Launch verify.cjs after changes and inspect the visible chapter on mobile widths. Exported decisions do not include personal notebook text. The notebook is local, not encrypted.

Revision.csv compares this edition with the previous delivered Chapter 2 by event ID, including changed and added events. It is for editorial use after reading. The earlier edition and other chapters are not needed for the build.
