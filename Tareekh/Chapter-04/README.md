# Tareekh · 04 / Sawa Nau
**25 February 2028 · Mahim, Mumbai** 

## Khelo
1. Tareekh-04-Play.zip download karke extract karo. Tareekh-Chapter-04.html ko browser mein kholo. GitHub ka preview game nahi chalaata. Internet ki zaroorat nahi hai.
2. Kal raat ki film 30 second ki hai. Bina awaaz ke bhi saari baat padh sakte ho. Seedha khelo se bhi raat ka pehla sawaal milega.
3. Chapter 3 ke end par bachaayi hui Tareekh-03-Faisle.json hai toh Apne faisle laao chuno. File ke bina pehle teen din kitaab ke hisaab se beete. Purane nau jawaab aur Chapter 3 ke faisle import hote hain. Jo puraane faisle file mein nahi the, unke liye kitaab ka raasta hai.
4. Har baar phone badle toh naam dekho. Kaagaz mein nishaan lagaao. Saath dekho mein cheezein milaao. Apne faislon ki JSON rakho. Ismein diary, bookmarks aur nishaan nahi aayenge. Browser ka storage bandh ho ya file move ho toh resume kho sakta hai.
5. Story PDF ek khela hua raasta hai. Guide, tables aur source mein doosre raaston ke jawaab bhi hain. Khelne ke baad kholo.

## Rebuild
Unpack Tareekh-Chapter-04-Build.zip for the complete release. The smaller Tareekh-04-Assets.zip holds the build sources without compiled HTML or PDFs. Use the following from the extracted folder.

    python3 build.py
    node verify.cjs

Python 3.9+ builds the standalone player without dependencies. Node 20+ runs the route checks. Open the generated HTML locally. This is a web edition. No server, native app, SDK or online font service is required.

- assets/04.json is the editable chapter. Files 01 through 03 supply earlier choices, evidence and history for replay. Keep option order stable. IDs can contain letters. Decisions.csv and Evidence.csv are exports. Edit the JSON to change the game.
- Player layout and behaviour live in assets/player.html, edition.css, game.js and extra.js. Lens and oldart scripts draw exhibits. The nine plates are vector exports for handoff. In-world film, chat photos, voice notes and sounds use illustrations, transcripts and descriptions. The actual opening MP4 is a silent captioned recap. Keep Fonts-OFL.txt with the fonts.
- Optional print workflow requires Python with ReportLab and PyMuPDF, and Node for the in-game reading route. Run python3 press.py then python3 guide.py. Guide-source.txt contains four lines per page. The last field of the header locates the source quotation. Page breaks and embedded metadata may vary by software version.
- Optional film rebuild uses Node, @napi-rs/canvas and FFmpeg with libx264. Use sh motion/render.sh in a working copy. It replaces the included MP4. Keep recap.vtt in sync. Final HTML embeds everything and does not require the VTT.
- Optional browser tests require Python Playwright. Run python3 browser_check.py /path/to/chromium in an extracted copy. This regenerates the plates.
- On Linux, run sha256sum -c SHA256SUMS before edits. Each archive has its own manifest. The folder manifest covers the distribution including ZIPs.
