# Tareekh · Teen phone, ek tareekh
**Mumbai • 22 February 2028 se** 

## Khelna hai
[Tareekh-Play.zip](./Tareekh-Play.zip) download karo. Pehle extract karo, phir Tareekh.html Chrome ya Edge mein kholo. GitHub ya file manager ki preview mein game nahi chal paata. Khelne ke liye internet ya account ki zaroorat nahi.

- Shaadi mein qatl se 75 second ki film chalegi. Seedha khelo se bhi pehli raat dekhoge. Tum ek waqt pe ek insaan ka phone thaamte ho. Naam aur waqt screen pe dekho. Uski taraf se jawaab chuno.
- Kaagaz mein mili hui cheezein kholo. Nishaan lagaao. Saath dekho ke liye aakhri chaar nishaan kaam aayenge. Kaun? mein pehchaan ke log aur beete din dikhte hain.
- Aa mein likhne ki diary, harf ka size, rang aur apne faislon ki copy milegi. Naya phone ya browser badalne se pehle JSON rakho. Diary aur nishaan isi browser mein rahenge. JSON mein tumhaare faisle hain. Nayi copy laane par yahaan ka khel badlega. Private browsing mein bina export kiye progress kho sakti hai.
- Tareekh-03-Faisle.json se chautha din shuru kar sakte ho. Pehle do din ke nau jawaab aur teesre din ke faisle saath aayenge. Baaki jagah kitaab ka raasta liya hai. Alag se khele hue Chapter 04 ki exported JSON bhi isi game mein khulti hai.
- Kisi faisle ke neeche Yahaan se badlo chuno. Uske baad ki kahaani phir khelni hogi. Puraani copy rakhna ho toh pehle export karo.
- Kitaab padho aur Tareekh.pdf ek chune hue raaste ki kahaani hain. Baaki ant aur doosre raaste khel mein hain. Guide, CSV aur code mein spoilers hain. Kahaani kalpanik hai. Ismein maut aur yaun hinsa ka zikr hai.

## Kaunsi file loon?

- **Tareekh.html** khud mein poora offline game hai. Play ZIP mein yahi ek file hai.
- **Tareekh.pdf** ek saath saare pandrah chapters padhne ke liye hai. Doosre panne ke chapter naam par tap karo.
- **Tareekh-Play-Guide.pdf** mein har chapter ka ek scene aur uske liye ek test hai. Aakhri paanch panne poori kahaani ke liye hain. Pehle khel lo.
- **Tareekh-Source.zip** se chhoti films ke saath game dobara bana sakte ho. Ismein PDFs, taiyaar HTML aur bade video ke originals nahi hain. Original tasveerein, filmein aur unki edit files ke liye poora Complete-Edition folder ya Tareekh-Build.zip lo.
- Device par game update karne se pehle faisle export kar lo. Har tab ki jagah ek hi browser mein ek waqt par ek copy khelo. Personal notes ko alag rakhna hai toh pehle unki copy bana lo.

## Build
The default offline HTML has the four opening films for chapters 1–4, the fonts, drawings, all fifteen scripts and the player embedded. Calls and in-story media use written performances, captions, illustrated frames and evidence descriptions. This package is a web game. There is no Android binary, Kotlin project or server. Use Python 3.9+ and Node 20+ from the extracted root.

    python3 build.py
    node verify.cjs
    node coverage.cjs

The default player uses lite/ for smaller film copies and a WebP cover. To use the larger original media instead, run python3 build.py --hd in a separate copy. Optionally regenerate lite/ with sh encode.sh and FFmpeg. Each motion folder contains the optional intro edit project. Use Node with @napi-rs/canvas 0.1.100, FFmpeg, and Python 3 in a disposable copy. For example, sh motion/03/render.sh produces motion/03/opening-new.mp4. Review before replacing the corresponding numbered video in art/. Keep captions aligned. Keep the font licence with the typefaces.

## Editorial handoff
- 01.json through 15.json are the game scripts. Stable string IDs may contain letters. Preserve ID and option order for save compatibility. game.js replays the decision history. Choices carry their own gates, retries, flags and evidence. The order of the events matters.
- player.html is a template. edition.css handles visual overrides. extra.js handles reader evidence visibility, film controls, diary and saves. people.json supplies the recap and character list. oldart.js, lens.js and details.js contain close views. game.js also draws the chapter panoramas.
- Run node draft_check.cjs to check both variable messages on send, receipt and removal. Run python3 tables.py to export the CSV indexes. JSON is authoritative. Indexes start at zero. A leading apostrophe in the CSV protects spreadsheet cells. Evidence records may reappear in a later chapter.
- Run python3 press.py for the single reading route and python3 guide.py for the 20-page guide. Both need ReportLab and PyMuPDF. readout.cjs reads the same HTML used to play. Guide-source.txt contains one header and three paragraphs per page. The fourth header field identifies a quotation or gives a playtest prompt. The book uses an English transliteration and speaker labels. PDF metadata may vary across builds.
- Optional device simulation uses Python Playwright. Run python3 browser_check.py /path/to/chromium. Linux users can verify a fresh copy with sha256sum -c SHA256SUMS. Check before rebuilding.
