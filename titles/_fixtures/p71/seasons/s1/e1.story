= EP 1 | The Key | 11 May 2028 | A borrowed key, an empty tin, and a man who wants it in writing.
@ Jory
17:02 Jory: They found out about the tin.
17:02 Jory: It was empty on Monday, when you looked in it for matches. You remember.
17:03 Jory: Harl wants to see everybody who had the key this week. That is you.
17:04 Jory: He doesn't know that I sleep there. You don't have to lie for me. Just don't start talking.
? Reply
- [ok] How long can you stay there? => Jory: "Until somebody says it out loud. The rent went up and I didn't."
- [ok] Did you take it? => Jory: "There was nothing in it to take. You saw it before I did."
* 17:40 · The front desk · Harl, a lamp, a very sharp pencil that he keeps for himself
* Harl: "Three hundred and forty, in a tin, in a boathouse. Mrs Tamm counted it on Sunday and missed it on Wednesday. In between you had the key."
* Harl: "Write it down. What you did, and on which day. I can't file a conversation."
* He gives you a pen. Not the pencil. The pen.
? What do you write?
- [x] You slide it across the desk => Harl: "Very neat. There is no tin in it." · Harl: "Somebody is short of three hundred and forty, and you write to me about a key." · He slides it back.
- [ok] You sign under every line => Harl: "You knew." He doesn't write anything down. You already have. {KNEW}
- [ok] You sign under the struck line => Harl tilts the page to the lamp. · Harl: "I can still read that one, you know." {STRUCK}
- [ok] You sign it as it is => Harl: "A key and a day. That goes into the folder."
* Harl: "You'll hear from me. People always do."
@ Jory
18:31 Jory: And?
% IF KNEW | It is in the file
18:32 ME: I wrote that it was empty when I looked.
18:34 Jory: Then they'll ask how you knew. And then they'll ask who told you where the matches are.
% END
% IF STRUCK | It is in the file, with a line through it
18:32 ME: I wrote that it was empty. Then I crossed it out.
18:34 Jory: In pen?
18:35 Jory: Wren. In pen?
% END
% IF -KNEW-STRUCK | It is not in the file
18:32 ME: I wrote what he can file.
18:34 Jory: Good. Keep it that boring.
% END
! 21:10 · Mrs Tamm · The meeting is on Saturday. Everybody may speak. I have a kettle and a list.
