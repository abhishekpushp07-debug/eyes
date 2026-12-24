"""Route Lab, sixth pass: the V5 lab kept whole, plus game lines in three tongues and a live count of every route.
Usage: lab6.py v5_lab.html out.html"""
import json, pathlib, sys, unicodedata

src, out = sys.argv[1], sys.argv[2]
t = pathlib.Path(src).read_text(encoding="utf-8")


def sub(a, b, n=1):
    global t
    assert t.count(a) == n, (t.count(a), a[:70])
    t = t.replace(a, b)


# Hinglish master -> (Hindi, English). Keys are the lab's own strings.
D = {
 "Kanoon ne sun liya.": ("क़ानून ने सुन लिया।", "The law has heard."),
 "Aaj se forward nahi bhejunga.": ("आज से फ़ॉरवर्ड नहीं भेजूँगा।", "From today I will send no more forwards."),
 "Aapne khud ko bhi bari karwa liya.": ("आपने ख़ुद को भी बरी करवा लिया।", "You have had yourself acquitted as well."),
 "Haazir.": ("हाज़िर।", "Haazir."),
 "“Haazir”": ("“हाज़िर”", "“Haazir”"),
 "Suprabhat. Har subah ek nayi tareekh le kar aati hai.": ("सुप्रभात। हर सुबह एक नई तारीख़ ले कर आती है।", "Good morning. Every morning brings a new tareekh."),
 "Ma’am ne kuch poochha?": ("मैम ने कुछ पूछा?", "Did Ma’am ask anything?"),
 "Ashok Sawant kaisa aadmi tha?": ("अशोक सावंत कैसा आदमी था?", "What kind of man was Ashok Sawant?"),
 "Solah saal aap mere daftar mein kyun baithi rahin?": ("सोलह साल आप मेरे दफ़्तर में क्यों बैठी रहीं?", "Why did you sit in my office for sixteen years?"),
 "Philomena, aaj mujhe kis cheez se bachna hai?": ("फ़िलोमीना, आज मुझे किस चीज़ से बचना है?", "Philomena, what must I keep away from tonight?"),
 "Naam unka tha, ma’am. Galti hamari thi.": ("नाम उनका था, मैम। ग़लती हमारी थी।", "The name was his, ma’am. The mistake was ours."),
 "“Aur?”": ("“और?”", "“And?”"),
 "Bahut kharaab typist the, ma’am. Naam mein galti dekhte toh poora panna dobara type karte. Paise ek ke lete the.":
    ("बहुत ख़राब टाइपिस्ट थे, मैम। नाम में ग़लती देखते तो पूरा पन्ना दोबारा टाइप करते। पैसे एक के लेते थे।", "A very bad typist, ma’am. If he saw a mistake in a name he typed the whole page again. He took money for one."),
 "Achhe aadmi hue phir.": ("अच्छे आदमी हुए फिर।", "A good man, then."),
 "Doosra panna main type karti thi.": ("दूसरा पन्ना मैं टाइप करती थी।", "The second page, I used to type."),
 "Pehle din chahti thi aap pehchaan lein. Doosre din se darr lagta tha, pehchaan lengi.":
    ("पहले दिन चाहती थी आप पहचान लें। दूसरे दिन से डर लगता था, पहचान लेंगी।", "On the first day I wanted you to recognise me. From the second day I was afraid you would."),
 "Aapki maa ki mutthi mein ek hai. Doosri aapke daayein haath ke neeche thi.": ("आपकी माँ की मुट्ठी में एक है। दूसरी आपके दाएँ हाथ के नीचे थी।", "One is in your mother’s fist. The other was under your right hand."),
 "Batti ko haath mat lagaiye.": ("बत्ती को हाथ मत लगाइए।", "Do not touch the lamp."),
 "Aapki maa ki mutthi mein hai.": ("आपकी माँ की मुट्ठी में है।", "It is in your mother’s fist."),
 "Is baar main aadha nahi likhungi.": ("इस बार मैं आधा नहीं लिखूँगी।", "This time I will not write only half."),
 "Solah din: shunya rupaye. Baaki sab: udhaar.": ("सोलह दिन: शून्य रुपये। बाक़ी सब: उधार।", "Sixteen days: zero rupees. Everything else: on credit."),
 "Teen star.": ("तीन स्टार।", "Three stars."),
 "Vakeel sahab, jis din tum kisi gawah ka naam poochhogi, us din main court aaunga.":
    ("वकील साहब, जिस दिन तुम किसी गवाह का नाम पूछोगी, उस दिन मैं कोर्ट आऊँगा।", "Vakeel sahab, the day you ask a witness their name, I will come to court."),
 "Vakeel sahab, jis din tum…": ("वकील साहब, जिस दिन तुम…", "Vakeel sahab, the day you…"),
 "cuts off after “tum…”": ("cuts off after “तुम…”", "cuts off after “you…”"),
 "Aunty. Woh strip. Ek minute.": ("आंटी। वो स्ट्रिप। एक मिनट।", "Aunty. That strip. One minute."),
 "Aakhri row mein hoon.": ("आख़िरी क़तार में हूँ।", "I am in the last row."),
 "Batti ko haath mat lagana.": ("बत्ती को हाथ मत लगाना।", "Don’t touch the lamp."),
 "Sai. Khana garam rakhna. Baba ghar aa raha hai.": ("सई। खाना गरम रखना। बाबा घर आ रहा है।", "Sai. Keep the food warm. Baba is coming home."),
 "21.00. Jo bhi karein, file sahi band hogi.": ("21.00. जो भी करें, फ़ाइल सही बंद होगी।", "21.00. Whatever you do, the file will be closed right."),
 "Aakhri row, beech ki kursi. Wahan se woh dikhta hai jo upar dekhe.": ("आख़िरी क़तार, बीच की कुर्सी। वहाँ से वो दिखता है जो ऊपर देखे।", "Last row, middle seat. From there you can see the one who looks up."),
}
LET = [  # the sixteen drafts, in order: Hindi, English
 ("आज रात तुम्हें अकेला नहीं छोड़ सकता।", "I can’t leave you alone tonight."),
 ("“Ms. Sahay” लिखने में दो मिनट लगे। भेजने में ग्यारह।", "It took two minutes to write “Ms. Sahay”. Eleven to send it."),
 ("फ़ोटो काट के भेज दी। तुम कोने में थीं। मेरे पास दोनों हैं।", "I cropped the photo before I sent it. You were in the corner. I have both."),
 ("तुम सो रही हो। बारह साल में पहली बार देखा। बिल: नौ मिनट। कोई चार्ज नहीं।", "You are asleep. In twelve years I had never seen it. Bill: nine minutes. No charge."),
 ("फिर ठीक करो। तीन लफ़्ज़ बोलने में मुझे कितना मज़ा आया था। ख़ुद से बोल के देखा।", "Then fix it. Three words, and how I enjoyed saying them. I tried them on myself."),
 ("माँ को लगा सात मिस्ड कॉल उनके लिए हैं। मैंने हाँ बोल दिया। ख़ुश हो गईं।", "Maa thought the seven missed calls were for her. I said yes. It made her happy."),
 ("“कहाँ हो” का जवाब तो भेज सकता था। मैं तुम्हारे दफ़्तर के नीचे था।", "I could at least have answered “where are you”. I was downstairs from your office."),
 ("आज का दिन चार साल बाद आएगा। तुम्हारी डायरी में अभी से कोई केस लगा है क्या?", "Today will not come again for four years. Is a case down in your diary for it already?"),
 ("चार शब्द तुम्हें बताने थे। चार मिनट तक मैं स्पेलिंग ठीक करता रहा।", "I had four words to tell you. For four minutes I went on correcting the spelling."),
 ("उसने कहा शादी कर लो या बिल भेजो। बिल बना लिया। पता घर का डालूँ?", "She said marry or send a bill. I have made out the bill. Shall I put the home address on it?"),
 ("मैंने भी स्टील का गिलास ख़रीदा है। तुम्हारे यहाँ वाले में नीचे तुम्हारा नाम खुदा है। इसमें क्या लिखवाऊँ?", "I have bought a steel glass too. The one at your place has your name cut into the bottom. What shall I have written on this one?"),
 ("सब बताने के बाद अगर तुम उठ के चली गईं तो मैं किस मुँह से बिल माँगूँगा?", "If you get up and leave after I have told you everything, with what face do I ask for my bill?"),
 ("दो बजे एक आदमी से तुम्हारा हाल पूछा। उसका भी पूछना चाहिए था।", "At two I asked a man how you were. I should have asked how he was, too."),
 ("तुमने दरवाज़ा धीरे से बंद किया। सीढ़ियों पे मुझे लगा अब खुलेगा। नीचे तक लगता रहा।", "You closed the door softly. On the stairs I thought, now it will open. I went on thinking it all the way down."),
 ("रिपोर्ट में फ़ोटो लगा दी है। इस बार किनारे तक छापी है।", "I have put the photograph in the report. This time it is printed right to the edge."),
 ("कल दो बजे तुम कहाँ खाओगी?", "Where will you eat at two tomorrow?"),
]
# spelling sheet, in the lab's own Hinglish lines
sub("Tumhare yahaan waale mein", "Tumhare yahan waale mein")
sub("Kal do baje tum kahaan khaogi?", "Kal do baje tum kahan khaogi?")
# every dictionary key must really be in the lab
import re
m = re.search(r"const letters = (\[\[.*?\]\]);", t, flags=re.S)
letters = json.loads(m.group(1))
assert len(letters) == 16 == len(LET)
missing = [k for k in D if k not in t and k not in ("“Aur?”", "“Haazir”", "cuts off after “tum…”", "Haazir.")]
assert not missing, missing
for k in ("“Aur?”", "“Haazir”", "cuts off after “tum…”"):
    assert k.replace("“", "").replace("”", "").split(" ")[-1].strip("?.…") in t
for i, row in enumerate(letters):
    D[row[2]] = LET[i]
D = {unicodedata.normalize("NFC", k): [unicodedata.normalize("NFC", a), b] for k, (a, b) in D.items()}

sub("<div class=\"eyebrow gold\">V5 &nbsp; / &nbsp; Episode 15 &nbsp; / &nbsp; Route lab</div>", "<div class=\"eyebrow gold\">V6 &nbsp; / &nbsp; Episode 15 &nbsp; / &nbsp; Route lab &nbsp; / &nbsp; Teen bhasha</div>")
sub("<p>Load an ending. Change one choice and see what it costs.</p>", "<p>Load an ending. Change one choice and see what it costs. Read the game’s own lines in Hinglish, हिंदी or English.</p>")
sub('<div class="actions"><span id="spoiler"', '<div class="actions"><span class="langs" role="group" aria-label="Language of the game lines"><button class="quiet compact" data-lang="hg" aria-pressed="true" title="Hinglish">HG</button><button class="quiet compact" data-lang="hi" aria-pressed="false" title="Hindi">हिं</button><button class="quiet compact" data-lang="en" aria-pressed="false" title="English">EN</button></span><span id="spoiler"')
sub("</main>", '''  <section class="card" id="census" aria-labelledby="censusTitle">
    <div class="rail"><h2 id="censusTitle">Every route, counted</h2><span class="eyebrow soft">New in V6</span></div>
    <p class="blurb">This device has just tried every combination of the choices above with the same rules. Nothing is sampled.</p>
    <div id="censusBody"></div>
  </section>
</main>''')
sub("<span>Offline · Changes last until you close or reload.</span>", "<span>Offline · Changes last until you close or reload. · V6: game lines in three tongues; the tool’s own labels stay in English.</span>")
sub("</style>", '''.langs{display:inline-flex;gap:4px;margin-right:10px}.langs button{min-width:42px;padding-inline:9px;font-weight:700}
.langs button[aria-pressed=true]{background:#f0bc72;color:#17120e;border-color:#f0bc72}
html[data-lines=hi] .quote blockquote,html[data-lines=hi] .bubble span,html[data-lines=hi] .reply{line-height:1.5}
#census{margin-top:18px}#census table{width:100%;border-collapse:collapse;margin-top:8px;font-size:.92rem}#census td,#census th{text-align:left;padding:7px 8px;border-top:1px solid rgba(128,128,128,.28)}
#census th{font-weight:600;opacity:.75}#census td.n{font-variant-numeric:tabular-nums;text-align:right;white-space:nowrap}#census .barcell{width:38%}#census .barcell i{display:block;height:8px;background:#f0bc72;border-radius:2px}
#census ul{margin:12px 0 0;padding-left:18px}#census li{margin:4px 0}
@media print{.langs,#census .barcell{display:none!important}}
</style>''')
JS = '''
<script>
/* V6 layer. The route model above is untouched. This only changes how the game's own lines are shown, and counts routes. */
(function(){
  'use strict';
  var DICT = __DICT__;
  var keys = Object.keys(DICT).sort(function(a,b){return b.length-a.length;});
  var lang = 'hg';
  var roots = ['panel','result','lock','beats','saved','jump'];
  function norm(s){return s.normalize ? s.normalize('NFC') : s;}
  function cut(s){               /* a lock screen is cut at a word, never inside a syllable */
    var m = s.match(/^[^.?।]{1,30}[.?।]/);
    if (m && m[0].length <= 31 && m[0].length < s.length) return m[0].replace(/[.।]$/,'') + '…';
    if (s.length <= 30) return s;
    var w = s.split(' '), o = '';
    for (var i=0;i<w.length;i++){ if ((o+' '+w[i]).trim().length > 28) break; o = (o+' '+w[i]).trim(); }
    return o + '…';
  }
  function draft(){ var hg = letters[letterId][2]; return lang==='hg' ? hg : DICT[norm(hg)][lang==='hi'?0:1]; }
  function localize(){
    document.documentElement.setAttribute('data-lines', lang);
    var b = document.querySelector('#lock .bubble.other span');
    if (b) b.textContent = cut(draft());
    if (lang === 'hg') return;
    var ix = lang==='hi' ? 0 : 1;
    roots.forEach(function(id){
      var el = document.getElementById(id); if (!el) return;
      var w = document.createTreeWalker(el, NodeFilter.SHOW_TEXT), n, list = [];
      while ((n = w.nextNode())) list.push(n);
      list.forEach(function(n){
        var s = norm(n.nodeValue), o = s;
        for (var i=0;i<keys.length;i++) if (s.indexOf(keys[i]) >= 0) s = s.split(keys[i]).join(DICT[keys[i]][ix]);
        if (s !== o) n.nodeValue = s;
      });
    });
  }
  var _update = update, _compare = compare;
  update = function(f){ _update(f); localize(); };
  compare = function(r){ _compare(r); localize(); };
  function setLang(l){
    lang = l;
    var bs = document.querySelectorAll('.langs button');
    for (var i=0;i<bs.length;i++) bs[i].setAttribute('aria-pressed', String(bs[i].getAttribute('data-lang')===l));
    update();
  }
  var bs = document.querySelectorAll('.langs button');
  for (var i=0;i<bs.length;i++) bs[i].addEventListener('click', function(){ setLang(this.getAttribute('data-lang')); });

  /* every route, with the model's own rules */
  function census(){
    var Dm = {plea:['honest','clever','burn'], consent:[true,false], widow:[true,false], pocket:['empty','own','chairs'], lampDay:[true,false], stripDay:[true,false],
      escort:[true,false], take:[true,false], screw:[true,false], warn:[true,false], move:[true,false], bond:['forgiven','open','closed'],
      hand:['phone','up','pocket'], act:['haazir','script','ask','confess'], question:['ashok','why']};
    var ks = Object.keys(Dm), seen = {}, by = {}, hearts = {}, total = 0, dayDead = 0, ashok = 0, upDead = 0, bad = 0;
    (function walk(i, s){
      if (i === ks.length){
        var r = Tareekh.resolve(s), st = r.state, k = [st.plea,st.consent,st.widow,st.pocket,st.lampDay,st.stripDay,st.escort,st.take,st.screw,st.warn,st.move,st.bond,st.hand,st.act,st.question].join('|');
        if (seen[k]) return; seen[k] = 1; total++;
        by[r.caseId] = (by[r.caseId]||0)+1; hearts[String(r.heart)] = (hearts[String(r.heart)]||0)+1;
        var safe = r.lampSafe && r.stripSafe;
        if (r.caseId===5 && st.lampDay && st.stripDay) dayDead++;
        if (r.caseId===5 && st.hand==='up') upDead++;
        if (r.question==='ashok') ashok++;
        if ((r.caseId===5) !== (st.act==='script' && !safe)) bad++;
        if (r.question==='ashok' && !(st.lampDay&&st.stripDay)) bad++;
        if ((r.heart==='Saath'||r.heart==='Udhaar') && [1,2,6,7].indexOf(r.caseId)<0) bad++;
        return;
      }
      Dm[ks[i]].forEach(function(v){ var n = {}; for (var k in s) n[k]=s[k]; n[ks[i]] = v; walk(i+1, n); });
    })(0, {fourth:'Sai', draft:false});
    var max = 0, c; for (c=1;c<=8;c++) max = Math.max(max, by[c]||0);
    var rows = '';
    for (c=1;c<=8;c++) rows += '<tr><td>'+c+' / '+Tareekh.names[c]+'</td><td class="n">'+(by[c]||0).toLocaleString('en-IN')+'</td><td class="n">'+Math.round(100*(by[c]||0)/total)+'%</td><td class="barcell"><i style="width:'+Math.round(100*(by[c]||0)/max)+'%"></i></td></tr>';
    document.getElementById('censusBody').innerHTML = '<table><thead><tr><th>Ending</th><th class="n">Routes</th><th class="n">Share</th><th></th></tr></thead><tbody>'+rows+'</tbody></table>'
      + '<ul><li><b>'+total.toLocaleString('en-IN')+'</b> different ways to arrive at 21:00. All eight endings can be reached.</li>'
      + '<li>Taameel after both ways were closed by day: <b>'+dayDead+'</b>.</li>'
      + '<li>Taameel routes that begin with her looking up: <b>'+upDead.toLocaleString('en-IN')+'</b>. Looking up is not an escape. An act is.</li>'
      + '<li>Routes on which she can ask about Ashok: <b>'+ashok+'</b>.</li>'
      + '<li>Rules broken by any route: <b>'+bad+'</b>.</li>'
      + '<li>Heart: Saath '+(hearts.Saath||0)+', Udhaar '+(hearts.Udhaar||0)+', Akeli '+(hearts.Akeli||0)+', none '+(hearts['null']||0)+'.</li></ul>';
    window.__census = {total:total, by:by, dayDead:dayDead, ashok:ashok, bad:bad};
  }
  census();
  /* #lang=hi&seed=3 opens a given ending in a given tongue */
  var h = (location.hash||'').replace('#','').split('&'), want = null;
  h.forEach(function(p){ var kv = p.split('='); if (kv[0]==='seed' && +kv[1]>=1 && +kv[1]<=8) loadSeed(+kv[1]); if (kv[0]==='lang' && ['hg','hi','en'].indexOf(kv[1])>=0) want = kv[1]; });
  if (!want) { try { want = localStorage.getItem('tareekh-lab-lang'); } catch(e){} }
  setLang(['hg','hi','en'].indexOf(want)>=0 ? want : 'hg');
  for (i=0;i<bs.length;i++) bs[i].addEventListener('click', function(){ try { localStorage.setItem('tareekh-lab-lang', this.getAttribute('data-lang')); } catch(e){} });
})();
</script>
</body>'''.replace("__DICT__", json.dumps(D, ensure_ascii=False))
sub("</body>", JS)
sub("<title>", "<title>", 1)
pathlib.Path(out).write_text(t, encoding="utf-8")
print("keys", len(D), "| size", len(t) // 1024, "KB")
