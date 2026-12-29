= EP 3 | A Quiet Night | 14 Nov 2029 | Three boats leave before it gets light. There is a man at the gate, unless he has somewhere better to be.
# The book is the same in every world. Which line of it lies depends on where the player sent Odell.
* 20:30 · You are at home · an envelope with his papers and a flat sandwich
@ Joss
20:31 Joss: There are three boats. Ten past two to Skarn, ten past three to Vik, ten past five to Holm.
20:32 Joss: When the gate is empty I go through. I won't write. It lights up my face.
20:33 ME: How do I know which boat your papers have to follow?
20:34 Joss: You always knew when I'd been at the biscuits.
@ Talk
% IF BEA_PAID | One lie, one listener
? "Joss sleeps in the brick kiln tonight." Who do you write that to?
- [ok] Bea => {HEARD}
- [ok] Ivo => {UNHEARD}
% END
% IF IVO_PAID | One lie, one listener
? "Joss sleeps in the brick kiln tonight." Who do you write that to?
- [ok] Bea => {UNHEARD}
- [ok] Ivo => {HEARD}
% END
% IF HEARD+BEA_PAID | He reads it when she does
@ Bea
21:05 ME: Joss sleeps in the brick kiln tonight. I'm taking him bread at one.
21:06 Bea: That's a terrible place. Take him a blanket too. Say it's from me.
% END
% IF UNHEARD+IVO_PAID | Only she reads it
@ Bea
21:08 ME: Joss sleeps in the brick kiln tonight. I'm taking him bread at one.
% END
% IF UNHEARD+IVO_PAID+NAMED | She was never asked anything
@ Bea
21:09 Bea: Poor thing. I have rolls, if he eats rolls.
% END
% IF UNHEARD+IVO_PAID+MISNAMED | She was asked yesterday
@ Bea
21:09 Bea: Is that true, or are you counting us again?
% END
% IF HEARD+IVO_PAID | He reads it when Ivo does
@ Ivo
21:05 ME: Joss sleeps in the brick kiln tonight. I'm taking him bread at one.
21:07 Ivo: Tell him not to look up. There are bats.
% END
% IF UNHEARD+BEA_PAID | Only Ivo reads it
@ Ivo
21:08 ME: Joss sleeps in the brick kiln tonight. I'm taking him bread at one.
% END
% IF UNHEARD+BEA_PAID+NAMED | He was never asked anything
@ Ivo
21:09 Ivo: Tell him not to look up. It's the bats.
% END
% IF UNHEARD+BEA_PAID+MISNAMED | He was asked yesterday
@ Ivo
21:09 Ivo: Is that true, or are you checking?
% END
* 23:15 · You are at home · you switch off the light and sit down beside it
% IF HEARD | Somebody took you at your word
@ Odell
01:20 Odell: There is nobody in this kiln, Ines. There is me, there is Pell, and there are a great many bats.
01:21 Odell: That was not nicely put.
% END
% IF UNHEARD | Nobody took you at your word
@ Harm
04:20 Harm: I can't sleep. I am at the back door of the bakery with the others who can't. Pell is first in the queue, cap on, like every night at this time.
% END
@ Harm
06:50 Harm: I asked Pell who came through his gate. Nobody, he says. He sent me his book so that I would stop asking.
* Harm sent a document · Gate book
06:51 Harm: Every hour signed. The boats have all gone, and the post goes after them at seven. You have an envelope, I think.
% IF HEARD | One of these lines is a lie
? CLOCK · When did he go through the gate?
- [ok] 01.00 to 02.00 => You write "Skarn" on the envelope. {FOLLOWED}
- [x] 02.00 to 03.00 => You write "Vik" on the envelope. {LOST}
- [x] 04.00 to 05.00 => You write "Holm" on the envelope. {LOST}
% END
% IF UNHEARD | One of these lines is a lie
? CLOCK · Which hour did he choose?
- [x] 01.00 to 02.00 => You write "Skarn" on the envelope. {LOST}
- [x] 02.00 to 03.00 => You write "Vik" on the envelope. {LOST}
- [ok] 04.00 to 05.00 => You write "Holm" on the envelope. {FOLLOWED}
% END
% IF BEA_PAID | She has waited long enough
@ Bea
07:10 Bea: Can I throw him out now?
07:10 ME: Now.
% END
% IF IVO_PAID | He has waited long enough
@ Ivo
07:10 Ivo: Can I throw him out now?
07:10 ME: Now.
% END
% IF MISNAMED+BEA_PAID | The other one
@ Ivo
07:30 Ivo: Did he get away?
07:30 ME: Yes.
07:41 Ivo: Good. That's all I wanted to know.
% END
% IF MISNAMED+IVO_PAID | The other one
@ Bea
07:30 Bea: Did he get away?
07:30 ME: Yes.
07:41 Bea: Good. That's all I wanted to know.
% END
% IF FOLLOWED | The envelope was there first
@ Joss
09:40 Joss: A man at the counter said my name and I nearly ran. It was the envelope.
09:41 Joss: There's a sandwich in it. It's completely flat.
09:44 Joss: It's very good.
% END
% IF LOST | An envelope in the wrong town
@ Joss
09:40 Joss: They asked who I was. I had nothing to show them.
09:41 Joss: I said I'm the brother of somebody who would know.
09:43 ME: Where are you?
09:44 Joss: On a bench. It's a good bench. They say Friday.
% END
! 11:05 · Talk · Harm: The coat is yours if you come and sign for it.
