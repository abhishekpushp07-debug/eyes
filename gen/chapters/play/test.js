const { JSDOM, VirtualConsole } = require("jsdom");
const fs = require("fs");
const html = fs.readFileSync(process.argv[2] || "index.html", "utf8"); // usage: node test.js <the test page>
function run({ seed, stored, resume }) {
  return new Promise((resolve) => {
    const errors = []; const vc = new VirtualConsole(); vc.on("jsdomError", (e) => errors.push(String(e.message || e).slice(0, 200))); vc.on("error", (e) => errors.push(String(e).slice(0, 200)));
    let x = seed || 1; const rnd = () => (x = (x * 1103515245 + 12345) % 2147483648) / 2147483648;
    const dom = new JSDOM(html, { runScripts: "dangerously", pretendToBeVisual: true, url: "https://test.local/", virtualConsole: vc,
      beforeParse(w) { w.__FAST__ = true; w.__RESUME__ = !!resume; w.__PICK__ = seed ? (n) => Math.floor(rnd() * n) : null; if (stored) w.localStorage.setItem("tareekh.ch1.test.v2", JSON.stringify(stored)); w.addEventListener("error", (e) => errors.push("window: " + e.message)); } });
    const w = dom.window, t0 = Date.now();
    const iv = setInterval(() => {
      const done = w.document.querySelector("#ovin textarea#q1");
      if (done || Date.now() - t0 > 8000) {
        clearInterval(iv);
        const st = JSON.parse(w.localStorage.getItem("tareekh.ch1.test.v2") || "{}"), feed = w.document.querySelector("#feed");
        resolve({ ok: !!done, errors, picks: st.picks || [], flags: st.flags || [], text: feed.textContent, rows: feed.children.length }); w.close();
      }
    }, 20);
  });
}
(async () => {
  const first = await run({});
  console.log("first-answer road: reached the three questions:", first.ok, "· errors:", first.errors.length, "· things on screen:", first.rows, "· choices made:", first.picks.length, "· road:", first.flags.join(","));
  for (const must of ["Number sahi hai", "Galat number", "Ab main so jaaun?", "Papa ko mat batana, hansenge", "Sandwich aadha khaya hai", "Aaj raat tumhe akela nahi chhod sakta", "Phone par jaldi hota hai, saheb.", "SAFE", "Barah saal se main isi message", "Aajkal dhakkan bade aaram se khul jaate hain.", "Daksh sir gir gaye", "Haan beta. Main jaag rahi thi.", "Koi nahi uthata", "Mera kya hoga", "screw naya hai", "pehle hi khola ja chuka · 20.40"])
    console.log((first.text.includes(must) ? "  seen     " : "  not here ") + must);
  for (const bad of ["# ", "% IF", "{RIG}", "HINT", "‧", "undefined", "[object"]) if (first.text.includes(bad)) console.log("  LEAK in the page text:", bad);
  let fails = 0, errs = 0; const roads = new Set(), seenAll = new Set();
  for (let s = 1; s <= 120; s++) { const r = await run({ seed: s }); if (!r.ok) fails++; errs += r.errors.length; if (r.errors.length) console.log("seed", s, r.errors[0]); roads.add(r.flags.slice().sort().join(","));
    for (const k of ["Haan beta. Main jaag rahi thi.", "Koi nahi uthata", "screw naya hai", "Galat nahi tha", "Number galat nahi tha", "cab aa gayi hai", "Is baar aapki nahi sununga", "Kal subah. Pakka.", "Pahuncha koi?", "andhere mein bajta"]) if (r.text.includes(k)) seenAll.add(k); }
  console.log("120 random roads: did not reach the end:", fails, "· errors:", errs, "· different roads:", roads.size, "· branch lines met:", seenAll.size, "of 9 distinct");
  const half = first.picks.slice(0, Math.floor(first.picks.length / 2));
  const re = await run({ stored: { picks: half, t0: Date.now() - 600000, done: false, ans: {} }, resume: true });
  console.log("resume from the middle: reached the end:", re.ok, "· errors:", re.errors.length, "· choices in the end:", re.picks.length, "(first", half.length, "were replayed)");
})();
