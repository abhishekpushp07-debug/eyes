# Pehli baar apne phone par

## Pehle install, phir ek baar bina ruke khelo

1. Studio se mili **APK** kholo. Yeh Android par app lagane ki file hai.
   Sirf apni mili hui copy use karo. Agar phone ijazat maange, toh jis jagah
   se file kholi hai usko thodi der ke liye ijazat do. Agar phone purani app
   badalne ya hataane ko kahe, ruk jao. Purana khel mit sakta hai. Sirf nayi
   app ke liye **Install** dabao. Dono haalat mein woh ijazat phir band kar do.
2. Pehle apne asli sandesh aur doosri apps ki soochnaayein chhupa do.
   Microphone band rakho. **Screen recording** shuru karo, yaani phone par jo
   dikhega uska video banao. Video isi phone par rakho.
3. Agar kahani seedhe khul jaaye toh khel shuru karo. Agar soochi dikhe toh
   studio ki bataayi kahani chuno aur **Play** dabao. Kahani ka phone kholo.
   Naya sandesh padho, jawaab chuno aur zaroorat par pehle mila saboot dikhao.
   Kuch photo aur awaazein abhi misaal ke liye hain.
   Pehle das minute ka video rakho. Bina khel roke recording band kar
   sako toh kar do. Warna hissa poora karke band karo.
   Apni raftaar se khelo. Khel chhoot jaaye toh app phir kholo. Agar soochi
   dikhe toh **Continue** se wahin se aage khelo.
4. Hissa poora hone par [pehli baar ka panna](../book1/playtest-sheet.md) bharo.
   Kahaan mann laga, kahaan intezaar lamba tha, kahaan jawaab samajh
   nahi aaya, aur kya agla hissa aaj hi khelna chahoge?
5. Sirf studio ki jaanch waali copy mein teen ungliyaan screen
   par daba kar rakho. **Export playtest log** chuno. Phone par apni niji
   jagah chuno aur **Save** dabao. Is **CSV** file mein khel ke dauraan
   kya kiya aur kitna waqt laga, uski table hai. Ismein kahani ke bol
   nahi hote, par isi copy mein pehle khele gaye hisson ka hisaab bhi ho sakta hai.
   Agar file na mile toh apne note sambhaal lo aur studio ko batao ki file nahi mili.
   Video aur file pehle khud dekh lo. Sirf studio ke saath niji taur par baanto.

## Report kaise padhein

[Phone ki jaanch](../book1/device-report.md) mein **Floor** kam taaqat
waala phone hai aur **Reference** doosra tay kiya hua phone. Apne phone
ke saamne likhi seema aur asli naap dekho. **ms** matlab ek second ka
hazaarvaan hissa. **MB** yaani megabyte. Isse pata chalta hai ki khel
chalaate waqt phone ki kitni yaaddaasht istemaal hui.
**Frame** khel ki ek tasveer hai. **P95** ka matlab hai ki 100 mein se 95
tasveerein itne samay mein ban gayin. **PSS** phone ki yaaddaasht mein app ka hissa hai.
**Jank** dikhta hua jhatka hai. **Margin** bachi hui gunjaish hai.
Minus aaye toh seema paar ho gayi. **Pending-device** matlab abhi phone
par naapna baaki hai. Misaal ke liye, agar seema 700 ms hai aur app
750 ms mein khuli, toh use khulne mein 50 ms zyaada lage. Khaali jagah ko
zero mat maano. Apne note mein phone ka naam aur der ka mauka bhi likho.

Teen soochiyon mein batao ki pehle kya banwaana hai.
Studio se mili **Art** soochi mein har tasveer ka mauka aur aakaar dekho.
[Sound](../sound-brief.md) mein dekho ki kaunsi awaaz kab aur kitni der bajegi.
[Model](../model-brief.md) mein chuno ki kis saboot ko **3D** mein, yaani ghuma
kar har taraf se, dekhna chahoge. Sirf photo se bhi khel poora hona chahiye.

**Voice** mein dekho kaun kya bolega, kitni der aur kis andaaz mein.
**Writing** mein bache hue jawaab, tasveeron ka bayaan aur kahani ke faisle dekho.

## Badlaav kaise maangein

Hissa, video ka samay, jo hua aur jo chahiye likho. Misaal ke liye,
“Pehle hisse mein 02:15 par ek jawaab padhte hi doosra aa gaya. Ek pal
aur chahiye.” Aap bas apni baat likho. Neeche file ke naam team ke liye hain.
`.txt` mein kahani hai aur `.toml` mein khel ki jaankaari aur niyam hain.

| Kya badlega | Team kahaan dekhegi |
| --- | --- |
| Baat ki raftaar ya rukne ka samay | `title.toml` mein `pacing`, yaani baaton ke beech ka waqt |
| Kisi kirdaar ke bol | Us hisse ki `e1.txt`, `e2.txt` jaisi file |
| Naam ya baar-baar mana karne ka jawaab | `cast.toml` |
| Button par likha shabd | `lexicon.toml` |
| Kis mauke par kaunsi tasveer ya kaunsa saboot | Usi hisse ki `e1.bind.toml` jaisi file |

Aakhir mein likho, **aage badhein** ya **pehle ye sudhaarein**.
[Book 2 ka iraada](../book2-handoff.md) hai purane khel ki jagah yaad rakhte hue
nayi kahani ke liye zaroori kaam jodna aur naye saamaan ke saath phone
phir jaanchna. Aapki haan ke baad hi iska kaam shuru hoga.
