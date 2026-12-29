= EP 2 | Until Six | 4 Mar 2028 | They may hold her for one day. The inspector has fifty minutes of it left, and you have a chair.
* 05:08 · Quay Street station · a desk, a clock, a sergeant with a flask
* Ollis: "In at six yesterday, so out at six today, unless he gets something to keep her with. I write down both times. Here, your copy."
+ P06 | Custody sheet, copy | I. Odell. In: 3 March, 06.00. Out: blank. Kept by Sergeant Ollis.
% IF QUIET | She remembers the silence
* Miss Odell: "You made a whole room go quiet on me. I thought: that one. Now do it to him."
% END
% IF -QUIET | She remembers the manners
* Miss Odell: "You were very polite to me on Thursday. Please don't be polite to him."
% END
* 05:14 · Dunne switches the recorder on
* Dunne: "Parcel 4471. You took it in, you shelved it, and then it walked." · Miss Odell: "Parcels don't walk, Inspector."
% IF KEY | Your own question comes back
* Dunne reads from the record of your hearing: one key, it goes home on my belt. · Dunne: "You got that out of her, Pell. Thank you."
% END
% IF -KEY | He has to ask it himself
* Dunne: "Who else has a key?" · Miss Odell: "Nobody. It goes home on my belt."
% END
* 05:23 · Dunne: "So you felt sorry for Tobin Rusk, and you let him have it back."
? She looks at you. Do you let her answer?
- [ok] Object. That is not a question => Dunne: "Fine." · He turns a page that he has already turned.
- [ok] Let her answer => Miss Odell: "Nine hundred, for a parcel of ninety? I would have, if he had asked." · Dunne: "Would have. Thank you." {TALKED}
* 05:31 · Dunne: "Then explain this to me." · He lays a slip on the table, very gently.
+ P07 | Release slip | Parcel 4471, released to bearer. 3 March, 22.15. Signed I. Odell.
* Dunne: "Her name. Friday night, a quarter past ten. She let it go herself."
* 05:34 · Dunne: "Go on, Pell. Look at it for as long as you like."
? What do you show the inspector?
- [ok] The custody sheet => Dunne reads it. He reads the slip. He reads the sheet again. · Nobody speaks. The clock does. · Miss Odell: "On Friday night I was in this chair, Inspector. You brought me soup." {CHAIR}
- [x] The counter receipt => Dunne: "That was Thursday's quarrel. I'm on Friday's."
- [x] Bea's message => Dunne: "Your driver again. And where was she on Friday?"
- [ok] Nothing => You turn the slip round with one finger, and turn it back.
? What do you say to him?
- [x] Whose handwriting is this? => Dunne: "Hers." · Miss Odell: "I cross my sevens."
- [x] Where did you get it? => Dunne: "The depot sent it over." He hears himself say it.
- [ok] Nothing more => You fold your hands. It takes him a moment to see that you mean it.
* 05:47 · Dunne: "It is a fine, that's all. Sign, and you have breakfast at home. Don't, and I can do this every week until spring." · He says it slowly, like a man with all the time in the world.
? Which paper does she sign?
- [ok] The statement: I let the parcel go => She signs the way she stamps, hard and straight. Dunne is already standing. {SIGNED}
- [ok] The custody sheet, on the line for Out => She writes her name and leaves the hour blank. · Miss Odell: "I can wait, Inspector. I have kept a counter."
* 05:58 · Nobody has looked at the clock for a while. Now everybody does.
% IF SIGNED | He caught his train
* Dunne: "Charged on her own signature, at one minute to six." He says it like a man who has caught a train.
% END
* 06:00 · The clock over the door says six
% IF -SIGNED | Time
* Ollis opens the door without knocking. · Ollis: "Time, Inspector."
% END
% IF CHAIR-SIGNED | The slip is his problem now
* Ollis: "And whoever signed that slip, sir, it was nobody in my cells. I would have written it down."
% END
% IF TALKED-CHAIR-SIGNED | Until Monday
* Dunne: "Monday, Miss Odell, at nine. Bring the key."
% END
% IF -TALKED-CHAIR-SIGNED | Nothing to hold her with
* Dunne switches the recorder off himself. He doesn't say good morning.
% END
* The door stands open
@ Tobin
06:12 Tobin: Is she out?
% IF SIGNED | No
06:13 ME: No. She signed.
% END
% IF -SIGNED | Yes
06:13 ME: She's out. She wants breakfast, and then she wants a word with the depot.
% END
06:14 Tobin: But then who has the parcel?
! 06:20 · Parcels · Number 4471 is out for delivery. To Pell, today.
