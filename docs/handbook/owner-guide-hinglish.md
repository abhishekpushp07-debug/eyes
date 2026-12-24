# Pehli baar apne phone par

## Pehle install, phir ek baar bina ruke khelo

1. Studio se mili **APK** kholo. Yeh Android par app lagane ki file hai.
   Sirf apni mili hui copy use karo. Agar phone ijazat maange, toh jis jagah
   se file kholi hai usko thodi der ke liye ijazat do. **Install** dabao,
   phir woh ijazat band kar do. Agar phone purani app hataane ko kahe,
   wahin ruk jao. Purana khel mit sakta hai.
2. Pehli copy mein kuch photo aur awaazein abhi misaal ke liye hain.
   Kahani ki list mein se pehli kahani kholo. **Play** dabao aur kahani ka
   phone kholo. Naya sandesh padho, jawaab chuno aur zaroorat par pehle
   mila saboot dikhao. **Continue** se chhoda hua khel phir khulta hai.
3. Pehle das minute ki screen recording rakho, yaani phone par jo dikha
   uska video. Apne asli sandesh chhupa lena. Ek baar apni chaal se khelo.
   Baad mein [pehli baar ka panna](../book1/playtest-sheet.md) bharo.
   Kahaan mann laga, kahaan intezaar lamba tha, kahaan jawaab samajh
   nahi aaya, aur kya agla hissa aaj hi khelna chahoge?
4. Sirf studio ki jaanch waali copy mein, khelne ke baad teen ungliyaan
   screen par daba kar rakho. **Export playtest log** chuno. Isse ek **CSV**
   milti hai, yaani harkaton aur unke samay ki ek table. Ismein kahani ke
   bol nahi hote. Agar yeh vikalp na dikhe toh apne likhe note hi kaafi hain.
   File aur video apne paas rakho aur sirf studio ke saath niji taur par baanto.

## Report kaise padhein

[Phone ki jaanch](../book1/device-report.md) mein **Floor** kam taaqat
waala phone hai aur **Reference** doosra tay kiya hua phone. Apne phone
ke saamne likhi seema aur asli naap dekho. **ms** matlab ek second ka
hazaarvaan hissa. **MB** matlab app ne kitni jagah yaaddaasht mein li.
**P95** ka matlab 100 mein se 95 tasveerein itne samay mein ban gayin.
**Jank** dikhta hua jhatka hai. **Margin** bachi hui gunjaish hai.
Minus aaye toh seema paar ho gayi. **Pending-device** matlab abhi phone
par naapna baaki hai.

Studio se kaam ki teen soochiyaan lo. **Art** mein har tasveer ka mauka,
uska aakaar aur kya banana baaki hai dekho. **Voice** mein kaun bolega,
kitne second, kya bolega aur kis andaaz mein dekho. **Writing** mein
bache hue jawaab, tasveeron ka bayaan aur kahani ke faisle dekho.
[Ghoomne waali cheezon](../model-brief.md) aur [awaazon](../sound-brief.md)
ki alag soochiyaan bhi hain.

## Badlaav kaise maangein

Hissa, video ka samay, jo hua aur jo chahiye likho. Misaal ke liye,
“Jawaab padhte hi doosra aa gaya. Ek pal aur chahiye.” Khud file badalne
ki zaroorat nahi hai.

| Kya badlega | Team kahaan dekhegi |
| --- | --- |
| Baat ki raftaar ya rukne ka samay | `title.toml` ka `pacing` hissa |
| Kisi kirdaar ke bol | Us hisse ki `e1.txt`, `e2.txt` jaisi file |
| Naam ya baar-baar mana karne ka jawaab | `cast.toml` |
| Button par likha shabd | `lexicon.toml` |
| Kis mauke par kaunsi tasveer ya kaunsa saboot | Usi hisse ki `e1.bind.toml` jaisi file |

Aakhir mein likho, **aage badhein** ya **pehle ye sudhaarein**.
[Book 2 ka iraada](../book2-handoff.md) hai purane khel ki jagah yaad rakhte hue
nayi kahani ke liye zaroori kaam jodna aur naye saamaan ke saath phone
phir jaanchna. Aapki haan ke baad hi iska kaam shuru hoga.
