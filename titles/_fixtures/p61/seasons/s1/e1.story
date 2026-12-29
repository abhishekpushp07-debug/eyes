= EP 1 | Only You | 13 Nov 2029 | Your brother needs eighty and a head start. You tell two friends, each of them only you.
# The leak is planted at 17:54: an old phone goes into a window on Cole Street, switched on, with a friend's name still in it.
* 17:02 · You are at home · your brother's papers in the bread tin
@ Joss
17:04 Joss: The boat wants eighty. I have eleven and a button.
17:05 ME: Whose button?
17:05 Joss: Mine. Odell has the coat. It hangs in his window on Cole Street, in good light. I walk past to see how I'm doing.
17:06 Joss: He rang the bell at noon. I held my breath until he went. Then I held it a bit longer, for practice.
17:07 ME: I'll find the eighty. Tomorrow you're on a boat.
17:08 Joss: Don't tell anybody where I am.
17:08 ME: I don't know where you are.
17:09 Joss: Good.
@ Talk
? Who can you ask for eighty without being asked back?
- [ok] Bea => {BEA_PAID}
- [ok] Ivo => {IVO_PAID}
% IF BEA_PAID | Four twenties
@ Bea
17:20 ME: Can you lend me eighty until Friday? And not ask why?
17:20 Bea: Why.
17:21 Bea: Sorry. Reflex.
17:52 Bea: Under your mat. Four twenties.
17:53 ME: Where do you get eighty in half an hour?
17:54 Bea: I had an old phone in a drawer. Now Cole Street has a phone and I have a drawer.
% END
% IF IVO_PAID | Four twenties
@ Ivo
17:20 ME: Can you lend me eighty until Friday? And not ask why?
17:29 Ivo: Is it for something stupid?
17:29 ME: Yes.
17:30 Ivo: Good. Then I'm not the only one this month.
17:52 Ivo: In your letterbox. Count it, I was running.
17:53 ME: Where do you get eighty in twenty minutes?
17:54 Ivo: Cole Street isn't proud. They took my old phone and didn't even turn it over.
% END
@ Joss
18:10 ME: I have it. And your papers. Where?
18:11 Joss: The weighbridge. Bea has a car and Ivo has the key to the hut.
18:12 ME: They'd like each other.
18:12 Joss: That's what I'm afraid of. Give them different hours. Two cars look like a funeral.
@ Talk
? Who comes first?
- [ok] Bea, with the car => {BEA_FIRST}
- [ok] Ivo, with the key => {IVO_FIRST}
% IF BEA_FIRST | Two hours for one morning
@ Bea
18:20 ME: Half past six tomorrow, at the weighbridge. Before the lorries wake up.
18:21 Bea: Do lorries sleep?
18:21 ME: I've told only you.
18:22 Bea: OK. Setting an alarm.
@ Ivo
18:24 ME: Tomorrow at the weighbridge, quarter past seven. When the last lorry has gone.
18:26 Ivo: I'll bring the key and the bad thermos.
18:26 ME: I've told only you.
18:27 Ivo: You say that as if there was a queue.
% END
% IF IVO_FIRST | Two hours for one morning
@ Ivo
18:20 ME: Half past six tomorrow, at the weighbridge. Before the lorries wake up.
18:22 Ivo: At half past six I'm only a rumour. But I'll be there.
18:22 ME: I've told only you.
18:23 Ivo: You say that as if there was a queue.
@ Bea
18:24 ME: Tomorrow at the weighbridge, quarter past seven. When the last lorry has gone.
18:25 Bea: I'll bring blankets. Don't tell me who for.
18:25 ME: I've told only you.
18:26 Bea: I know. You're whispering in writing.
% END
* 21:40 · You are at home · the papers, the eighty, sandwiches for a grown man
@ Odell
21:46 Odell: Good evening, Ines. We haven't met. Your brother has a coat with me.
% IF BEA_PAID+BEA_FIRST | He has it word for word
@ Odell
21:47 Odell: I'm an early riser myself. Before the lorries wake up. That is nicely put.
% END
% IF BEA_PAID+IVO_FIRST | He has it word for word
@ Odell
21:48 Odell: I shall let you both sleep, then. When the last lorry has gone. That is nicely put.
% END
% IF IVO_PAID+BEA_FIRST | He has it word for word
@ Odell
21:47 Odell: I shall let you both sleep, then. When the last lorry has gone. That is nicely put.
% END
% IF IVO_PAID+IVO_FIRST | He has it word for word
@ Odell
21:48 Odell: I'm an early riser myself. Before the lorries wake up. That is nicely put.
% END
@ Odell
21:49 Odell: Don't trouble to answer.
% IF BEA_PAID | You wrote that to one person
? Those are your words. Who had them from you?
- [ok] Bea => There it is, just below her four twenties. {NAMED}
- [x] Ivo => You read him again, and he sounds different now. {MISNAMED}
% END
% IF IVO_PAID | You wrote that to one person
? Those are your words. Who had them from you?
- [x] Bea => You read her again, and she sounds different now. {MISNAMED}
- [ok] Ivo => There it is, just below his four twenties. {NAMED}
% END
% IF NAMED+BEA_PAID | Not in writing
* 21:58 · At Bea's door · you in slippers, your phone at home
* "Who else reads what I write to you?" She thinks about it honestly. "My mother, when she stands behind me."
* "The phone from the drawer. Is your name still in it?" She looks at her hands. "It was for your eighty," she says.
* She wants to throw him out at once. You hold her wrist. He wants you to think it was her. Let him think you do.
@ Ivo
22:10 ME: Don't come tomorrow.
22:12 Ivo: I've already made the coffee. Now I have to drink it.
% END
% IF NAMED+IVO_PAID | Not in writing
* 21:58 · At Ivo's door · you in slippers, your phone at home
* "Who else reads what I write to you?" "Who would want to," he says, and then he sees your face.
* "The old phone. Is your name still in it?" It takes him as long as a flight of stairs. "I counted the money twice," he says. "Not the phone."
* His thumb is already on the button. You put your hand over it. He wants you to think it was him. Let him think you do.
@ Bea
22:10 ME: Don't come tomorrow.
22:11 Bea: I've put blankets in the car. They can stay there.
% END
% IF MISNAMED+BEA_PAID | The wrong door
@ Ivo
21:55 ME: Who did you tell about tomorrow?
21:56 Ivo: Nobody. I don't know anything about tomorrow. I know a time and a lorry.
21:57 ME: Somebody told.
21:59 Ivo: You said only me.
22:01 Ivo: The key is under the bin. I won't be there.
% END
% IF MISNAMED+IVO_PAID | The wrong door
@ Bea
21:55 ME: Who did you tell about tomorrow?
21:55 Bea: My pillow. That it would be a short one.
21:56 ME: I'm asking.
21:58 Bea: You said only me. How many only-mes are there?
21:59 Bea: Take a taxi, Ines.
% END
@ Joss
22:20 ME: Not tomorrow. Stay where I don't know where you are.
22:21 Joss: I've got one boot on.
22:21 ME: Take it off.
! 23:58 · Talk · Odell: Sleep well, all three of you.
