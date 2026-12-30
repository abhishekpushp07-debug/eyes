= EP 2 | A Green Lamp | 9 Nov 2028 | Tove is standing on the jetty. Somebody has been kind.
@ Tove
* Tove · online
23:02 Tove: Did you leave a light on?
23:03 ME: That's the stern lamp. Papa's invention. It comes on by itself when it gets dark.
% IF TYPED-CUT | He read it when she did
23:04 Tove: Not the stern.
23:04 Tove: Inside.
23:05 Tove: It's green, Ona. That's my lamp.
? Reply
- [ok] Don't go in => Tove: "The pot is back in its place." · "Only the tree is facing the other way." {LAMP}
- [ok] Is anybody in there? => Tove: "I can see the whole cabin. Nobody." · "The stove is lit." {LAMP}
% END
% IF TEXTED+GRANTED | It was on the card
23:04 Tove: Your text came when I got up to the street. I thought you'd changed your mind.
23:04 Tove: It's not the stern. It's in the cabin.
23:05 Tove: It's green. I only know one green lamp.
? Reply
- [ok] Don't go in => Tove: "The pots are all in a row." · "Somebody has straightened them." {LAMP}
- [ok] How would he know? => Tove: "You tell me. I had it from you." {LAMP}
@ Halt
* Halt · Trip card "Summer" · Found in your texts: spare key, third pot, jetty
% END
% IF TEXTED-GRANTED | An hour late
@ Tove
23:05 Tove: Then I'm at the right boat.
23:06 Tove: Your text came when I got up to the street. For an hour and a half I thought you'd changed your mind.
% END
% IF TYPED+CUT | The key is where it was
@ Tove
23:05 Tove: Then I'm at the right boat. Your tree is really very dead.
% END
% IF SAID | The key is where it was
@ Tove
23:05 Tove: Then I'm at the right boat. Did you get your train?
23:06 ME: I got a bench.
% END
% IF -LAMP | Dry land
@ Tove
23:11 Tove: I'm in. It smells of tar and your father.
% END
@ Papa
23:20 ME: Sleep, number one.
% IF LEFT | The big letters
23:24 Papa: Read it twice. Big letters.
23:25 Papa: Is somebody on my boat?
23:26 ME: Tove. Her shoe has a hole.
23:28 Papa: Good. A boat wants feet in it.
% END
% IF OUT | The small letters
23:29 Papa: The tablet wants a password now.
23:31 Papa: On the phone I can see that you wrote. Not what. My glasses are in the bag with my ring.
23:32 ME: It only says sleep.
23:35 Papa: It buzzed again. I'll take it that was you.
% END
% IF LAMP | Everything she left there
@ Tove
23:48 Tove: The harbour master went in first. He is seventy-nine and he took the boathook.
23:49 Tove: Nobody. The pan is on the stove. The boots are by the bunk, side by side.
23:50 Tove: He has carried my whole life in here and tidied it.
23:51 Tove: And the laptop is on the table.
% END
% IF -LAMP | Steps
@ Tove
23:48 Tove: Somebody is walking on the jetty.
23:49 Tove: Up. Down. Now he's at the pots.
? Reply
- [ok] Put the light out => Tove: "It's out. I'm on the floor." · Nothing for nine minutes. · Tove: "The steps have gone." {DARK}
- [ok] Ring the harbour master => Tove: "He's coming with his boathook. He is seventy-nine." · Nothing for nine minutes. · Tove: "They talked about the weather. Then one of them left." {HOOK}
00:02 Tove: He didn't find it. He looked under the first one.
00:03 Tove: My boots are standing out there. Greased. The laptop is stuck in the left one.
% END
@ Tove
% IF -CUT | The whole evening
* 00:04 · The laptop is awake. Our chat is still open on it.
00:05 Tove: He was there the whole time. When I told you about the shoe he was there.
% END
% IF CUT | Until she threw him out
* 00:04 · The laptop is awake. Our chat stops on it in the middle of my break.
00:05 Tove: He was there until I threw him out. When I told you about the shoe he was there.
% END
@ Rask
00:09 Rask: It's four degrees. Somebody has to think of these things.
? Reply
- [ok] You read along => Rask: "It was open. I didn't open it." {TOLD}
- [ok] Don't answer => Under his name it says online. After a while it doesn't. {QUIET}
% IF LAMP | The night bus
@ Tove
00:14 Tove: I'm not going to sleep in his light.
00:15 Tove: There's a night bus to Norrby. Is there room where you are?
00:15 ME: Eleven chairs and a coffee machine.
* 07:41 · At the hospital · eleven chairs, two of them taken
* Tove has come in the wrong shoes. Under the left one there is a small lake.
* Papa rolls past with a 1 on his wrist. He looks at the lake. "That one needs a boat," he says.
* On the jetty a green lamp burns for nobody.
% END
% IF -LAMP-SAID | Before they fetch him
* 07:41 · At the hospital · eleven chairs, one of them taken
* Papa rolls past with a 1 on his wrist. You walk beside him as far as the doors.
* Behind you the phone buzzes. Tove has slept nine hours. The boots are still outside.
% END
% IF SAID | After they fetched him
* 09:34 · At the hospital · eleven chairs, none of them taken
* Number one on the list went in at eight. He asked the nurse to look down the corridor once more.
* Tove has slept nine hours. You put the bread on the chair next to yours.
% END
@ Papa
! 11:20 · Talk · Papa: Is there bread?
