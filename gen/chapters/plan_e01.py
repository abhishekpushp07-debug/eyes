"""Source of the Chapter 1 plan, third form: exactly 100 numbered lines; twelve scenes, each taken to its floor.
The 100 lines stand in this file as one list; chapters/e01/plan.md and the owner's doc are made from it, never the other way round.
usage, from the root of the branch: python3 gen/chapters/plan_e01.py outdir   ->  outdir/plan_body.md (the body of chapters/e01/plan.md)
and outdir/part_<n>.md (the same text in five pieces, for the owner's doc)
"""
import pathlib
import sys

INTRO = (
    "Teesra roop, aapki aakhri list ke saath. Chapter barah drishyon me hai, aur har drishya neeche tak khola hai. Har drishya me chhe cheezein hain: "
    "Parda (kya khulta hai), Khel (player kya karta hai), Dil (kis par pyaar aata hai), Gehrai (neeche kya chhupa hai), "
    "Jhatka (kya palatta hai) aur Khula sawaal (kya atka reh jaata hai). Chapter ek sawaal band karta hai aur chaar khule chhodta hai; "
    "baaki sab un chaar ke andar chhupa hai. Poore 100 line. Isme kahani ka hal hai: kisi test reader ko mat dikhana."
)

P, K, D, G, J, Q = "Parda", "Khel", "Dil", "Gehrai", "Jhatka", "Khula sawaal"

# (heading, lead, [lines]); a line is plain text or (label, text)
SECTIONS = [
    ("Yeh chapter player ke saath kya karta hai", "", [
        "Subah ek list aati hai: chhe naam, chhe tareekh. Pehli tareekh aaj hai aur ek superstar ki hai. Chhathi line advocate Mysa ki apni hai. Player din bhar teen phone me rehta hai, sahi jagah pehra lagwata hai, aur star phir bhi mar jaata hai.",
        "Teeno phone me ek-ek baat hai jo likhi gayi aur bheji nahi gayi: Mysa ki mitayi hui line, Abhishek ka draft, Inspector ki kati hui chauthi line. Raat ko adalat in me se ek chhaap deti hai, woh jo player ne bhi nahi dekhi thi. Baaki do ab bhi wahin pade hain.",
        "Chapter ek hi sawaal band karta hai: kya yeh list sach hai. Player phone rakhta hai to mann me chaar sawaal rehte hain: console par pehra tha, phir woh kaise mara; mitayi hui line adalat tak kaise pahunchi; 2016 me kya hua tha; aur 9 March ko mera kya hoga.",
    ]),
    ("Gehrai kaise banti hai", "", [
        "Har screen ke peeche ek kamra hai. Upar jo dikhta hai, woh sabko dikhta hai. Jo player ruk kar kholta hai, upar tak scroll karta hai ya ek shabd dhoondhta hai, use neeche kuch aur milta hai, aur woh upar wali cheez ka matlab badal deta hai.",
        "Khel us par ungli nahi rakhta. Jo player ne khud dhoondha, wahi use raat ko yaad aata hai. Jo nahi dhoondha, woh kisi agle chapter me use peeche se pakadta hai.",
        "Har jawab ke neeche ek bada sawaal hai. Is chapter me koi cheez poori nahi khulti: ek naam kaali patti ke neeche hai, ek folder par taala hai, ek kaaran ka khaana khaali hai.",
        "Har apna aadmi pyaara bhi hai aur shak ke layak bhi. Abhishek ki thali, aur uska taale wala folder. Inspector ki beti, aur uska khaali khaana. Aur khud Mysa: player din bhar jiske phone me raha, usne bhi us se ek baat chhupayi.",
    ]),
    ("Drishya 1 · Shuruaat · teen lock screen", "", [
        (P, "Slate: TAREEKH aur तारीख़. \"Scene 1, Take 1\". Teen take, teen bhasha, ek hi line: \"Teen phone, ek tareekh.\" Ek tap, clap girta hai."),
        (J, '9 March, 20.57. Teen lock screen, ek-ek second. Kul paanch second, aur touch band nahi hota: ek tap se aage. Mysa ka phone peetal par: "Tablet · 21.00". Abhishek ka: "Drafts (16)". Inspector ka: "Sai: BABA TV PAR AAP HAIN". Phir: "Solah din pehle."'),
        (G, 'Shuru me koi film nahi: pehle minute me player dekhta nahi, karta hai. Title film sirf 12 second ki hai aur chapter ke ant me aati hai: aakhri line ke baad andhera, ek typewriter title chhaapta hai, ek panne par kaali patti ke neeche ek naam, phir seedha Chapter 2. Lock screen ki teeno cheezein aaj hi ke din chupchaap phir milti hain: 21.00 ka "Tablet", 18.28 par "Drafts (1)", 18.55 par Sai.'),
        (Q, "9 March ki raat nau baje kya hota hai?"),
    ]),
    ("Drishya 2 · 06.00 · Chhathi line · Mysa ka phone", "", [
        (P, "Do notification ek saath. Judge Sahab ka roz ka forward: \"Suprabhat. Har subah ek nayi tareekh le kar aati hai.\" Aur: ~Khata ne use ek group me jod diya hai, \"Court Room 6\"."),
        (K, "Player roznama kholta hai: Daksh Raizada 22 February, Kunal Sethi 25 February, Lata Pawar 29 February, Narmada Salunke 4 March, Ratan Bhatia 9 March, aur \"6. Bachav paksh — 9 March\". Phir: \"Bachav paksh ka swagat hai, Ms. Sahay. Aapki kursi aath saal se khaali thi.\" Pehla chhota faisla, khel ke pehle 45 second ke andar: chup rah kar screenshot le, ya likhe \"Galat number.\" Likha to jawab: \"Number sahi hai, Ms. Sahay. Kursi bhi.\" Uska usool: \"Main sach nahi poochhti. Main saboot poochhti hoon.\""),
        (D, "Uski subah chalti rehti hai, aur wahi use pyaara banati hai. Maa, saat second ka voice note, peeche cooker ki seeti: \"Judge Sahab se mera good morning achha hai. Unka phool murjhaya hua tha.\" Phir ek purani cutting, beti lectern par, haath lamp ke switch par: \"Kal papa ki barsi hai. Aath baje mandir.\" \"Nahi bhoolungi, Maa.\" \"Pichhle saal bhi yahi likha tha.\" Philomena, solah saal se cabin ke bahar: \"kal raat aapne phir tablet nahi li. — P\" \"Main 40 ki hoon. 70 ki nahi.\" \"BP ko umar nahi pata hoti, ma'am. — P\""),
        (G, 'Contacts kholo to list ke naam wahin milte hain, uske apne rakhe hue naam se: "Daksh R. (client)", "Kunal (raat ko mat uthana)". Yeh list uski apni client list se bani hai. Aur usi jagah uski hansi bhi hai: "Abhishek (bill mat dena)", "Kadam, Unit 9 (teen line)", "Judge Sahab (forward)".'),
        (J, "\"Papa\" kholo: terah saal se har raat ek line. Kal raat ki: \"Aaj bhi jeet gayi. Aap hote toh poochhte, kisse.\" Har line par do grey tick: pahunchi sab, padhi ek bhi nahi. Shehar ki sabse sakht vakeel roz raat ek mare hue aadmi ko hisaab deti hai, aur uska phone aaj bhi kahin chalu hai."),
        (Q, 'Main chhathi kyun hoon? Aur 9 March ko mera kya hoga?'),
    ]),
    ("Drishya 3 · 07.14 · Pehli haan · Mysa ka phone", "", [
        (P, "Office IT: \"Khata\" naam ka naya keyboard draft save karne ki ijazat maangta hai. \"Abhi nahi\" kaho to chhe minute me daftar ke niyam ke saath laut aata hai."),
        (K, "Player haan kehta hai. Khel me uski pehli haan usi cheez ko milti hai jo use padhegi. Ab woh jahan bhi likhti hai, keyboard ki patti par ek chhota sa naam rehta hai: Khata. Player din bhar usi par likhta hai."),
        (D, "07.31 · Group jaagta hai, aur darr me bhi hansi hai. Kunal: \"tareekh?? yeh toh mera gaana hai.\" Revaa: \"Who is Narmada?\" phir \"That is my passport name. Who has my passport?\" Daksh: \"22 February. Woh toh aaj hai.\" Revaa group chhodti hai; agle hi pal use wapas jod diya jaata hai: \"Is adalat se koi uth kar nahi jaata. Aur tareekh badalti nahi.\" 07.42 · Pehla faisla: pehle kise bataye, Abhishek ko ya us Inspector ko jise usne 2019 me katghare me neecha dikhaya tha. Jise baad me bataya, uski pehli line me yeh chubhta hai."),
        (G, "07.45 · Group ke admin ka naam bhi Khata hai, aur uska number kahin save nahi. Player ne dono naam saath dekh liye. Philomena hans kar taal deti hai: \"Naam mein kya rakha hai, ma'am. Fort ki har doosri dukaan mein ek khata hota hai. — P\" Player bhi maan leta hai."),
        (J, "07.50 · Kunal ka chhupa group, \"CR6 minus psycho\". Link sirf paanch logon ko gaya tha. Do minute me Khata andar: \"Is adalat ki koi appeal nahi hoti.\" Chhe log ek doosre ko dekhte hain: link kisne diya? Mysa: \"Aap kaun hain?\" Khata: \"Yeh pehla sawaal hai jiska jawab aapko pehle se nahi pata. Darj.\""),
        (Q, 'Chhupe group tak woh do minute me kaise pahuncha? Kya woh mere phone ke andar dekh raha hai?'),
    ]),
    ("Drishya 4 · 08.00 · Teen file, do maut · Mysa ka phone", "", [
        (P, "08.00 · Police ise thagi kehti hai. Inspector, waqt pehle, teen line: yeh \"digital arrest\" hai, kisi ko ek rupaya mat bhejne dijiye. Aur alag se: \"2019. Katghara. 'Laparwaah afsar.' Mujhe yaad hai.\" Phir usi number se chhe sticker, aur: \"Sai thi. Dhyan mat dijiye.\" To woh wahi karti hai jo use aata hai: kaagaz."),
        (K, '08.10 · Chamber ki teen file khulti hain. Player teeno ke aakhri panne saath rakhta hai aur khud dhoondhta hai ki kya kabhi nahi badalta: kamra aur judge. Teeno par aakhri shabd: "Acquitted". Yeh use koi batata nahi. 08.20 · Group ki history, do maut ki cuttings ke saath: Rohit Sanghvi aur Yash Bhatia, dono apni tareekh se teen din pehle jode gaye, dono usi minute hataye gaye jis minute mare.'),
        (G, 'Jo judge player ne khud dhoondha, wahi uske phone me "Judge Sahab (forward)" hai, subah 06.00 wala. Yeh khel kabhi nahi kehta. 2016 wali file me teen aaropi the: Daksh, Rohit, Yash. Do mar chuke, teesre ki tareekh aaj hai. Aur us file ki gawah ka naam har panne par kaali patti ke neeche hai.'),
        (D, "08.36 · Inspector history dekhte hi: \"Thamba.\" Chaar minute. Phir: do band file dobara khulengi, do sipahi Juhu jayenge. \"Yeh hamari kami hai.\" Jo aadmi apni galti teen line me maan le, us par bharosa hone lagta hai. 09.55 · Ira: \"Ma'am\" / \"Pen bhar diya. Cap baayin taraf hai.\""),
        (J, "Rohit aur Yash ko teen din mile the. Daksh ko aaj subah joda gaya aur uski tareekh aaj hi hai: kisi ko jaldi hai. 10.08 · Khata: \"Bachav paksh ne roznama padh liya hai.\" Chhathi line badal jaati hai: \"6. Mysa Sahay — 9 March.\" Woh kisi ko kuch nahi likhti. Bas Maa ko 41 second ka phone karti hai."),
        (Q, '2016 wali file me aisa kya hai ki uske teeno aaropi is list par aa gaye? 2016 me kya hua tha?'),
    ]),
    ("Drishya 5 · 10.20 · Jiska jawab nahi gaya · Mysa ka phone", "", [
        (P, '10.20 · Ratan Bhatia: "Beta. Past members dekho. Mera beta." Player uske apne phone me "Yash Bhatia" dhoondhta hai. Aakhri message, 7 August 2026, 10.58: "…kisi ne mujhe ek ajeeb group mein daal kar tareekh bheji hai. \'9 August.\' Legal notice ban sakta hai kya? Papa ko mat batana, hansenge." Padha gaya: 11.02. Jawab: koi nahi. Do din baad Yash nahi raha.'),
        (K, 'Faisla: Ratan ko yeh dikhaye, ya pehle poochhe. Poochha to: "Nahi. Yash mujhse kuch nahi chhupata tha." Phir player bete ka message saamne rakhta hai. Ek lamba minute. "Usne bataya tha, beta. 7 ki raat, khaane par. Main hansa tha." Yahan sirf uska dukh hai; uski dhamki Chapter 2 me aati hai.'),
        (G, 'Yash ka message Mysa ne padha tha: do neele tick, 11.02. Jawab nahi diya. Player yeh kisi se sunta nahi, uske apne phone me dekhta hai. Jis aurat ke phone me woh subah se hai, usne ek ladke ko jawab nahi diya tha, aur ladka do din baad nahi raha.'),
        (D, "11.20 · Daksh, vanity van se: sheeshe me SoberUp ka \"1 saal\" sikka. \"Chhiyalis ka hoon aur sangeet mein nachta hoon. EMI badi cheez hai.\" Rohit ka naam sunte hi uski typing rukti hai. Faisla: use ghar bheje, ya bheed me rakhe aur sirf seal-band bottle pine de. Ghar woh nahi jaata. 11.32 · Ira: \"Ma'am\" / \"Aadha sandwich aapki mez par hai. Aunty ka phone aayega to mujhe sach bolna hai.\" Faisla: khaye ya nahi."),
        (J, "11.41 · Daksh ka voice note: \"Is saal phir 29 February hai. Jis saal yeh tareekh aati hai, main February bhar theek se nahi sota. Aapko pata hai kyun. … Chhodo. 1 March ko mujhe aapse ek kaam hai. Aaj ke baad batata hoon.\" Rohit 29 February ko mara tha."),
        (Q, 'Daksh ko 29 February se kya darr hai, aur 1 March ko use kya kaam hai? 2016 me kya hua tha?'),
    ]),
    ("Drishya 6 · 12.00 · Vakeel sahiba · Abhishek ka phone", "", [
        (P, "12.00 · Mysa ki line nikalti hai: \"Juhu. Mujhe us jagah ki har woh cheez chahiye jise woh apne haath se chhoota hai. Bill bhejna.\" Player wahan pahunchta hai jahan woh padhi gayi. Is phone me uska naam hai: \"Vakeel sahiba\"."),
        (K, "Player is aadmi ko uske phone se pehchanta hai. Lambi, garam line; har cheez ko paanch me se star; jisse mile, pehle \"Khaya?\" Uski maa: \"Ravivar ko mera operation hai. Yaad hai na?\" Mini: \"sir bride ne bola uncle 40% kam karo\" Ek note: \"Niyam\", pandrah number, sirf pehla bhara hua."),
        (D, "14.00 · Thali. Caption player chunta hai; ant har baar wahi: \"Tumne khaya, Vakeel sahiba?\" Ek minute me Ira ka jawab: \"Teen star. Namak kam.\" Aur agar subah Mysa ne sandwich khaya tha, to pehli baar uska apna jawab aata hai: \"Sandwich aadha khaya hai. Ira se keh dena, ab sach bol sakti hai.\" Rating phir bhi nahi."),
        (G, "Ek note: \"Bill · Vakeel sahiba\". Har kaam ke aage rakam likhi hai; total ke aage shunya. Chat me upar jao: har din do baje ek thali, neeche wahi sawaal, aur uske jawab mahino me ek baar: \"Noted.\" \"Bill bhejo.\" Yeh aadmi hisaab likhta hai aur bhejta nahi."),
        (J, "Gallery me folder: Shaadiyan, Sets, Thali, aur \"2016\", jis par taala hai. Is khel ka sabse garam aadmi, aur usi ke phone me ek band folder, jiska naam wahi saal hai jo subah baar-baar aaya."),
        (Q, '"2016" ke taale ke peeche kya hai? Aur yeh aadmi us se kab kahega?'),
    ]),
    ("Drishya 7 · 14.20 · Chhe camera · Abhishek ka phone", "", [
        (P, "14.20 · Shaadi ki film banane wale ladke uske purane chele hain. Unki mez: chhe camera, ek ghadi. Mysa ka ek hi sawaal, din me teen baar: \"Kuch mila?\""),
        (K, "Player \"DR ONLY\" crate ko gate 2 se tent ki mez tak, ek camera se doosre me, follow karta hai; poori jagah yaad ho jaati hai. Phir teen purane show ke clip, aur niyam 1: \"Jo cheez pichhle shot mein thi aur is shot mein nahi hai, wahi kahani hai.\" Player woh dhoondhta hai jo har show me hai: console ka pehla fader, jise sirf Daksh chhoota hai. \"Batti main khud jalata hoon.\""),
        (D, "\"Main hamesha galat theory pehle bolta hoon. Jo use kaat de, woh sach ke paas hota hai.\" Pehli theory: paani. Khud kaat deta hai: seal-band hai, sirf uska hai, us par ek sipahi ki duty hai. \"Do star.\" Doosri: console. \"Chaar star. Paanchvan tab, jab woh stage se utar aaye.\""),
        (G, "Rider Mysa ke apne daftar ka kaagaz hai, aur usme teen hi cheezein hain: band paani ki crate, suite 214, aur pehli batti apne haath se. Teeno clip ke kinare do cheezein aur har baar hain: wahi crate, aur show se pehle ek peda, jiska pehla aadha woh kamre ke sabse naye aadmi ko deta hai. Abhishek unhe dekhta hai aur aage badh jaata hai. Player bhi."),
        (J, "16.05 · Woh stage ki photo leta hai; console par ek electrician jhuka hai. 17.59 · Bunty aath second ka clip bhejta hai, aur player khud dekhta hai: camera 4 par tray wala ladka mez ke paas hai, phir genda hi genda. Kisi ne tent ke camera ke aage phoolon ka parda taang diya hai. Mini: \"sir bolenge continuity. main bol rahi hoon metadata.\" 18.28 · Woh Vakeel sahiba ko likhta hai: \"Aaj raat tumhe akela nahi chhod sakta.\" Send par ungli rukti hai. Drafts (1). Bill ki tarah yeh baat bhi likhi gayi aur bheji nahi gayi."),
        (Q, 'Kya console hi woh jagah hai? Aur shuruaat me "Drafts (16)" tha: kya woh solah din tak ek bhi nahi bhejega?'),
    ]),
    ("Drishya 8 · 18.30 · Teen line · Inspector ka phone", "", [
        (P, "18.30 · Stage ki photo aur star ki aadat Inspector ke phone par pahunchti hai, aur player bhi. 18.31 · Dono mard aamne-saamne. Inspector: \"Kaagaz jo kehta hai, wahi hua hai.\" Abhishek: \"Teen line. Dhai star. Climax phir kamzor.\" Inspector: \"Review nahi. Report.\" Yeh \"phir\" kahan se aaya? Abhishek tent ke parde ki baat uthata hai. Inspector: \"Tent par Gawde hai.\""),
        (K, 'Unit 9 ke group me sab apni posting likhte hain. Gawde likhti nahi, phone karti hai: "Phone par jaldi hota hai, saheb." Phir Notes. Aaj ki report: waqt pehle, phir teen line. Purani reports: har ek me ek chauthi line hai, kati hui. Duty sheet: Shinde stage par, Gawde star ke khane-paani par, Tambe khaali; har posting ke aage kaaran likha hai.'),
        (J, "Ek posting ke aage kaaran nahi hai: \"Dadar, Sahay ke ghar ke neeche, subah se.\" Munshi: \"Saheb, kaaran?\" \"Khaali rakho.\" Jis aadmi ne subah ise thagi kaha tha, usi ne subah se uske ghar ke neeche sipahi khada kar rakha hai."),
        (D, "18.55 · Sai, 15, capital me: \"BABA AAP DAKSH RAIZADA KE SAATH HO?? AUTOGRAPH. PLEASE.\" \"REVAA MA'AM BHI AAYENGI KYA??\" \"Sai. Homework.\" Jo aadmi kisi ko teen line se zyada nahi deta, woh beti ke har message ka jawab deta hai."),
        (G, "Ek note: \"Sahay: cross\". Nau saal ki tareekhein, har ek ke aage Mysa ka ek sawaal, uske haath se utara hua. Pehla, 2019 ka, usi se poochha gaya tha: \"Yeh chauthi line aapne dekh kar likhi thi, ya soch kar?\" Tab se woh teen hi line likhta hai, aur chauthi kaat deta hai. Player tay nahi kar pata ki yeh izzat hai, ya ek purana hisaab."),
        (Q, 'Yeh aadmi uska rakhwala hai, ya uska mukadma? 9 March ko yeh kis taraf khada hoga?'),
    ]),
    ("Drishya 9 · 19.30 · Ek sipahi · Inspector ka phone", "", [
        (P, '19.30 · Gawde phir likhti nahi. Ek photo, bina shabd: crate upar se, barah khaane, chautha khaali, barahvi bottle par kaali lakeer. Photo par zoom ka button saaf dikhta hai. Phir phone: "Gyarah seal-band, saheb. Chautha khaali. Likh liya."'),
        (K, "19.33 · Adv. Sahay se doosri photo: wahi stage, saadhe teen ghante baad. Player dono milata hai. Chaar cheezein badli hain; sipahi ek hai. Sahi jawab: console ke panel me ek naya chamakta screw. Galat jawab bhi pakka ho jaata hai. Hotel show nahi rokega, electrician console nahi kholega; to Tambe console par, aur pehli batti aaj laptop se."),
        (J, "19.46 · Datta, haath jode: \"console sealed rehta hai saheb 🙏\" Player dono photo saamne rakhta hai. \"ek screw dheela tha saheb. chhe baje maine kas diya. bas 🙏\" Uske message me koi ghabrahat nahi. Aur raat bhar woh usi console ke paas khada rehta hai, do sipahiyon ke beech."),
        (D, "20.40 · Phone ya chehra. Phone par Sai: \"BABA AAPNE KHAYA?\" Bheed ke us paar Mysa. Chehra chuna to player dekhta hai: phone uske kaan par, bees second, aur chehra badal jaata hai. Dono raaston par woh report me chauthi line likhta hai, \"20.40. Sahay. Phone kaan par. Chehra badal gaya.\", aur kaat deta hai. Phir Sai ko: \"Ho.\""),
        (G, "20.57 · Gawde, phir phone par: \"Ritual ho gaya. Crate mein gyarah. Ginti wahi.\" Ginti wahi hai. Doosri photo abhi player ke paas nahi hai. 21.11 · Tambe ki photo: console ke dono taraf police, upar haath se likha \"SAFE\", neeche lakeer."),
        (Q, '20.40 par usne phone par kya suna?'),
    ]),
    ("Drishya 10 · 21.15 · Saat minute · Mysa ka phone", "", [
        (P, '21.15 · Phone nau ghante baad Mysa ke haath me. Sabse upar wahi "SAFE" wali photo, Daksh ki maa ki bheji hui: "Yeh apne hi hain na, beta?" "Ji." Phir: "Ab main so jaaun? Kal subah uska dabba dena hai." Player jawab deta hai: "So jaiye." ya "Main phone karti hoon." Agle saat minute: har minute me ek hi kaam, ek bhi khaali nahi. Ghadi asli hai, par player ki raftaar se chalti hai; kaam hote hi agla minute. Koi intezaar nahi.'),
        (K, "Nau ghante ka dher: Ira ki ghante-ghante ki do line, aur 18.04 ki photo, suite 214 me Daksh contract padh raha hai. Thali, padhi hui, bina rating. Group me Revaa: \"Name your price. One number.\" Khata: \"Rishwat ki peshkash. Darj.\" 19.58 par: \"Bachav paksh ne console par pehra bitha diya hai. Darj.\" Adalat ko player ki chaal pata hai, aur use koi ghabrahat nahi. 21.00 ka \"Tablet\" chhoota pada hai."),
        (G, "21.16 · Daksh ki chat. 20.39 ka voice note; us par likha hai \"suna ja chuka, 20.40\". Player use ab sunta hai: 1 March ko woh sarkari vakeel Nandini Bhave ke paas ja kar sach likh kar dega. \"Aur aapko yeh pata hai.\" Bhave wahi naam hai jo subah teeno file par tha. Jiske phone me player poora din raha, usne yeh baat chhattis minute pehle sun li thi."),
        (G, 'Neeche 20.56 ki do photo, ankhuli: "Ek peda. Paanch daavedaar." "Mysa-ji, daantna mat." Player unhe ab kholta hai, aur zoom ka button saaf dikhta hai: crate par rakha kapde ka jhola, Ira ke baayen haath me aadha peda, kinare par film banata ek mehmaan, aur ek sipahi jo mithai ko dekh rahi hai.'),
        (K, '21.17 · Faisla: use kya jawab de. "Theek kar do, Daksh. Jo hoga, dekha jayega." ya "Kal subah baat karenge." ya "Daksh, yeh mat karna." 21.18 · Woh Zarine ko phone karti hai. Zarine: "If he signs anything tonight, I read it before the ink is dry." 21.19 · Daksh ka aakhri voice note, jo usi jawab se badalta hai. Haan kahi thi to: "Barah saal se main isi message ka intezaar kar raha tha, Mysa-ji."'),
        (D, "21.20 · Ek aadmi kuch nahi maangta. Abhishek: \"Jo bhi ho, aaj raat akeli ghar mat jaana. Gate 2 par hoon. Chai thandi ho rahi hai.\" \"Noted.\" \"'Noted' matlab aa rahi ho, ya 'Noted' matlab bura laga?\" \"Bill bhejna.\" \"Likh lo. Ek chai: das rupaye. Intezaar: muft.\" Paas khadi Ira: \"Ma'am\" / \"Aap muskura rahi hain.\""),
        (J, '21.21 · Inspector: "Lawn par rahiye." Faisla: Daksh lawn par chalis kadam door hai, haath me apni crate ki bottle. Khud uske paas jaye, ya Inspector ko phone kare. Gayi to: "Yeh kholiye na, haath khaali nahi hai." Player dhakkan khud ghumata hai; woh bina awaaz ke khul jaata hai. 21.22 · Dono raaston par: "Aajkal dhakkan bade aaram se khul jaate hain." Woh peeta hai. Khel rokne ka jhootha mauka nahi deta.'),
        (Q, 'Note 20.40 par suna ja chuka tha. Usne chhattis minute tak kya chhupaya? Aur 2016 ke baare me use kya "pata" hai?'),
    ]),
    ("Drishya 11 · 21.38 · Khaali darwaza · Mysa ka phone", "", [
        (P, "21.38 · Host awaaz deta hai. Uski film ka gaana \"Tareekh Pe Aana\" bajta hai. 21.40 · Inspector: \"Batti laptop se jali. Console ko kisi ne nahi chhua.\" Jeet ka ek minute. Spotlight khaali darwaze par ruki hai. Mehmaan taali bajate hain; unhe lagta hai yeh entry ka hissa hai."),
        (J, "21.41 · Ira: \"Ma'am\" / \"Daksh sir gir gaye\" / \"wings mein. dono constable ke saamne\" / \"saans nahi le rahe\". Console ke dono sipahi ab bhi apni jagah khade hain. 21.45 · Subah use ghar bhejne ko kaha tha to Abhishek, gate 2 se: \"Daksh ki bulayi cab aa gayi hai. Driver poochh raha hai, sahab kab aayenge.\""),
        (K, "21.47 · Inspector: ambulance Cooper ke liye nikli. \"Aaj usne kya khaya, kya piya?\" Player ritual ki photo lagata hai. \"Peda. Tray seal.\" Lawn wali bottle bhi seal hoti hai. Crate ki ginti: gyarah. Poori. Sab mithai ko dekh rahe hain."),
        (G, "22.20 · Inspector: \"Cooper casualty. Doctor ne 22.12 par mrit ghoshit kiya.\" 22.21 · Group me: \"1. Daksh Raizada — 22 February. Taameel. Darj.\" Aur uska naam hata diya jaata hai. Rohit aur Yash usi minute hate the jis minute mare. Daksh nau minute baad hata, aur Inspector ka message is phone par aaye theek ek minute hua tha."),
        (D, "22.24 · Ab Daksh ki maa ko phone karna hai, aur call ka button player dabata hai. \"So jaiye\" kaha tha to ghanti bajti rehti hai, koi nahi uthata. \"Main phone karti hoon\" kaha tha to pehli ghanti par: \"Haan beta. Main jaag rahi thi.\" 22.25 · Abhishek: \"Gate 2. Abhi bhi.\""),
        (Q, 'Console par pehra tha, phir woh kaise mara?'),
    ]),
    ("Drishya 12 · 22.28 · Jo bheja nahi gaya · Mysa, phir Inspector", "", [
        (P, "22.28 · Court Room 6. Khata: \"Ek sandesh jo bachav paksh ne aaj 20.41 par likha, aur bheja nahi.\" Phir: \"Daksh, tum yeh nahi karoge. Tumhe andaza hai mera kya hoga\" Kunal: \"bro??\" Revaa: \"Counsel.\" Ratan: \"Beta.\""),
        (K, "Aakhri kaam: Papa ko aaj ki line. Player teen me se ek chunta hai: \"Aaj haar gayi.\" ya \"Aaj ek aadmi mara. Uski vakeel main thi.\" ya \"Aaj kisi ne woh padh liya jo maine bheja nahi tha.\" Jo bhi chune, ungli usi keyboard par hai jiski patti par subah se likha hai: Khata. Do grey tick."),
        (D, "22.29 · Inspector ka phone, Cooper ke bahar. Sai, 22.05, bina padha: \"BABA AUTOGRAPH MILA??\""),
        (G, "Notes me aaj ki report khuli hai: teen line, aur neeche wahi kati hui chauthi. Ab us line ka matlab badal gaya hai: jis pal ke baad yeh sandesh likha aur mitaya gaya, woh pal usne apni aankhon se dekha tha."),
        (J, "Lock screen: \"Unknown number · 1 forwarded message · 'Mera kya hoga.'\" Yeh line ab us aadmi ke phone me hai jo nau saal se uske sawaal utaar raha hai, jisne uske ghar ke neeche sipahi khada kiya hai, aur jise 2019 yaad hai."),
        (Q, 'Mitayi hui line adalat tak kaise pahunchi? Aur 9 March ko mera kya hoga?'),
    ]),
    ('Chaar khule sawaal', 'Chapter ke ant me player ke mann me sirf yeh chaar rehte hain. Baaki sab inhi ke andar chhupa hai.', [
        'Band hua, sirf ek: kya yeh list sach hai? Haan. 21.41 par.',
        'Pehla: console par pehra tha, phir woh kaise mara? Iske andar chhupe hain tent ka parda, crate ki ginti, peda, aur woh dhakkan jo bade aaram se khul gaya.',
        'Doosra: mitayi hui line adalat tak kaise pahunchi? Iske andar chhupe hain naya keyboard, chhupe group ka link, Papa ka phone jo kahin chalu hai, aur woh naam jo Daksh ke mare hue nau minute baad hataya gaya.',
        'Teesra: 2016 me kya hua tha? Iske andar chhupe hain teen aaropiyon wali file, kaali patti, Daksh ka 29 February, Abhishek ka taale wala folder, aur "Aur aapko yeh pata hai."',
        'Chautha: 9 March ko mera kya hoga? Iske andar chhupe hain chhathi line, Inspector ka khaali khaana, uska note "Sahay: cross", aur aakhri screen ke teen shabd.',
    ]),
    ('Khel yahan chup rehta hai', 'Suspense isi chuppi se bachta hai.', [
        'Keyboard aur admin ka ek hi naam player ek baar dekhta hai, aur Philomena ki hansi me bhool jaata hai. Raat ko jab mitayi hui line chhapti hai, khel dono ko jodta nahi. Player ne khud haan kaha tha.',
        'Do photo me crate ka khaali khaana chauthe se barahve par ja chuka hai. Poora jawab unhi do photo me hai, aur chapter un par ek shabd nahi kehta. Par zoom ka button saaf dikhta hai, taaki suraag chhupa hua nahi, saamne rakha hua ho.',
        'Inspector ka kaaran khaali hi rehta hai, aur Sai bhi kuch nahi kholti. Player yeh tay kiye bina sota hai ki yeh aadmi uska rakhwala hai ya uska mukadma. Jawab agle chapter me milta hai, uski pehli chauthi line me.',
        'Abhishek ka folder nahi khulta, aur uska draft Mysa tak nahi pahunchta. Uske phone me junior ka naam "Ira ji" save hai; is par khel chhathe chapter tak kuch nahi kehta.',
        'Jo log uske sabse paas hain, un par shak ki roshni ek baar bhi nahi padti. Ira har jagah hai, aur sabse buri khabar wahi deti hai. Philomena roz tablet poochhti hai. Judge Sahab roz phool bhejte hain. Gawde teen baar dikhti hai, aur teeno baar likhti nahi, phone karti hai.',
    ]),
    ('Player ke haath me', '', [
        'Haath kabhi khaali nahi rehta: pehla faisla 45 second ke andar, phir scroll, do photo milana, chhe camera me peechha, awaaz sunna, shabd chunna, ek dhakkan ghumana, ek call lagana. Har paheli ka ek seedha raasta bhi hai, taaki koi atke nahi.',
        'Teen faisle aage ke chapter tak jaate hain: sipahi console par gaya ya nahi; Mysa ne Daksh ko haan kahi ya nahi; woh khud lawn par gayi ya nahi. Gayi to dhakkan par uski ungliyon ke nishaan hain.',
        'Ek jeet pakki hai, aur player ko agle chapter ki pehli line me milti hai: console sach me taiyaar tha. Usne ek maut roki thi. Doosri kisi aur raaste se aayi.',
        'Sipahi kahin aur gaya ho to: "SAFE" wali photo banti hi nahi, maa poochhti hain "Pahuncha koi?", batti jalti nahi aur gaana andhere me bajta hai. Galat jawab pakka rehta hai. Par ant me ek chhota ishara milta hai, "console ke side panel par ek screw naya hai", taaki player khud ko bewakoof na samjhe.',
    ]),
    ('Bojh baanta, kaata nahi', '', [
        'Chapter 2 me gaya: Sister Lata ka voice note, Ratan ki dhamki aur "Mujhe mat batao", aur Kunal, Revaa, Ratan ka past. Pehle ghante me player ko paanch hi naam yaad rehne hain: Mysa, Daksh, Ira, Abhishek, Inspector.',
        'Lambai: ek raaste par 42 se 45 minute. Isse upar gaya to Drishya 7 ke teen clip me se ek kam; do kaafi hain.',
    ]),
    ('Test', 'Iske bina kuch pakka nahi.', [
        'Das log khelte hain. Beech me unhe kuch nahi bataya jaata.',
        'Chapter ke baad sirf teen sawaal: Daksh kaise mara hoga? Sabse zyada shak kis par hai? Chapter 2 khologe ya nahi?',
        'Saat se zyada log Chapter 2 kholein to chapter pass. Paanch se kam ho to bojh ab bhi zyada hai, likhai nahi.',
    ]),
    ('Kitaab se alag, aur kyun', '', [
        'Do jagah maine kitaab se thoda alag chuna. Ek: Mysa Daksh ka note 20.40 par akele sun leti hai aur 20.41 par jawab likh kar mita deti hai; player us pal ka sirf chehra dekhta hai, Inspector ke phone se, aur note 21.16 par khud sunta hai. Do: subah list me "6. Bachav paksh" likha hai, aur 10.08 par wahan uska naam aata hai.',
        'Aakhri list se: teen lock screen paanch second ke hain aur film ant me hai, sirf 12 second ki; judge player khud dhoondhta hai; khule sawaal chaar hain; saat minute player ki raftaar se chalte hain. Jo roka, taaki aage ka suspense na ghate: Sai ka woh sawaal jo Inspector ka dil khol deta, thali kiska khayal thi, aur 9 March ki raat nau baje ka raaz.',
    ]),
]


def render(sections, first=1):
    out, n = [], first
    for title, lead, lines in sections:
        out.append(f"## {title}\n")
        if lead:
            out.append(lead + "\n")
        for line in lines:
            label, text = line if isinstance(line, tuple) else (None, line)
            num = f"{n:02d}" if n < 100 else f"{n}"
            out.append(f"- **{num}** · **{label}.** {text}" if label else f"- **{num}** · {text}")
            n += 1
        out.append("")
    return "\n".join(out), n


if __name__ == "__main__":
    outdir = pathlib.Path(sys.argv[1])
    outdir.mkdir(parents=True, exist_ok=True)
    total = sum(len(lines) for _, _, lines in SECTIONS)
    assert total == 100, f"{total} lines, not 100"
    chunks = [(0, 3), (3, 7), (7, 11), (11, 14), (14, 20)]  # section index ranges, one doc update each
    n = 1
    for i, (a, b) in enumerate(chunks, 1):
        text, n = render(SECTIONS[a:b], n)
        (outdir / f"part_{i}.md").write_text(text.rstrip() + "\n", encoding="utf-8", newline="\n")
    body, _ = render(SECTIONS)
    (outdir / "plan_body.md").write_text(INTRO + "\n\n" + body, encoding="utf-8", newline="\n")
    words = len(body.split())
    longest = max(len((l[1] if isinstance(l, tuple) else l).split()) for _, _, lines in SECTIONS for l in lines)
    print(f"sections {len(SECTIONS)} · lines {total} · words {words} · longest line {longest} words")
