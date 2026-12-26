# Pehli baar apne phone par

## Pehle install, phir ek baar bina ruke khelo

1. Studio se mili **APK** kholo. Yeh Android par app lagane ki file hai.
   Sirf apni mili hui copy use karo. Agar phone ijazat maange, toh jis jagah
   se file kholi hai usko thodi der ke liye ijazat do. **Install** dabao,
   phir woh ijazat band kar do. Agar phone purani app hataane ko kahe,
   wahin ruk jao. Purana khel mit sakta hai.
2. Pehle apne asli sandesh aur doosri apps ki soochnaayein chhupa do.
   Microphone band rakho. **Screen recording** shuru karo, yaani phone par jo
   dikhega uska video banao. Video isi phone par rakho.
3. Studio ne jis kahani ka naam diya hai, woh chuno. **Play** dabao aur
   kahani ka phone kholo. Naya sandesh padho, jawaab chuno aur zaroorat
   par pehle mila saboot dikhao. Kuch photo aur awaazein abhi misaal ke liye hain.
   Pehle das minute ka video rakho. Bina khel roke recording band kar
   sako toh kar do. Warna hissa poora karke band karo.
   Apni chaal se khelo. Agar khel chhoot jaaye toh **Continue** se phir kholo.
4. Hissa poora hone par [pehli baar ka panna](../book1/playtest-sheet.md) bharo.
   Kahaan mann laga, kahaan intezaar lamba tha, kahaan jawaab samajh
   nahi aaya, aur kya agla hissa aaj hi khelna chahoge?
5. Sirf studio ki jaanch waali copy mein, chaaho toh teen ungliyaan screen
   par daba kar rakho. **Export playtest log** chuno. Phone par apni niji
   jagah chuno aur **Save** dabao. Is **CSV** file mein khel ke dauraan
   kya kiya aur kitna waqt laga, uski table hai. Ismein kahani ke bol
   nahi hote, par isi copy mein pehle khele gaye hisson ka hisaab bhi ho sakta hai.
   Agar file na mile toh apne likhe note hi kaafi hain.
   Video aur file pehle khud dekh lo. Sirf studio ke saath niji taur par baanto.

## Report kaise padhein

[Phone ki jaanch](../book1/device-report.md) mein **Floor** kam taaqat
waala phone hai aur **Reference** doosra tay kiya hua phone. Apne phone
ke saamne likhi seema aur asli naap dekho. **ms** matlab ek second ka
hazaarvaan hissa. **MB** yaani megabyte. Isse pata chalta hai ki khel
chalaate waqt phone ki kitni yaaddaasht istemaal hui.
**P95** ka matlab 100 mein se 95 tasveerein itne samay mein ban gayin.
**Jank** dikhta hua jhatka hai. **Margin** bachi hui gunjaish hai.
Minus aaye toh seema paar ho gayi. **Pending-device** matlab abhi phone
par naapna baaki hai. Misaal ke liye, agar seema 700 ms hai aur app
750 ms mein khuli, toh use khulne mein 50 ms zyaada lage. Khaali jagah ko
zero mat maano. Apne note mein phone ka naam aur der ka mauka bhi likho.

Studio se kaam ki teen soochiyaan lo. **Art** mein har tasveer ka mauka,
uska aakaar aur kya banana baaki hai dekho. **Voice** mein kaun bolega,
kitne second, kya bolega aur kis andaaz mein dekho. **Writing** mein
bache hue jawaab, tasveeron ka bayaan aur kahani ke faisle dekho.
[Ghoomne waali cheezon](../model-brief.md) aur [awaazon](../sound-brief.md)
ki alag soochiyaan bhi hain.

## Badlaav kaise maangein

Hissa, video ka samay, jo hua aur jo chahiye likho. Misaal ke liye,
“Pehle hisse mein 02:15 par ek jawaab padhte hi doosra aa gaya. Ek pal
aur chahiye.” Neeche file ke naam team ke liye hain. Aap bas apni baat likho.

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
