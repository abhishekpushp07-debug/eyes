= EP 4 | Friday | 10 Oct 2031 | The last bus leaves at 23.40.
# Four last scenes: a paper, a photo (a clip as soon as S04 can play one), a message (a place as soon as S13 has one), and a conversation that stops.
* 23:30 · You are at stop four · it has stopped raining
@ GROUP · Line Seven
23:31 Brae: So this is it.
23:32 Lodd: Say goodbye to it from me.
% IF KEPT+WROTE | He kept the letter and wrote
@ Files
* Brae sent a document · the letter from the office, with six names under it
* 23:44 · You are at stop four · you read the names twice
% END
% IF KEPT-WROTE+BUS | He kept the letter, said nothing, and sat in the bus
@ Fenn
* Fenn sent a photo · the last stop, seen from the driver's seat
23:44 Fenn: You had it in your pocket all the time.
% END
% IF WROTE-KEPT | He wrote without the letter
@ Lodd
23:44 Lodd: My mother says they will keep the bus. In a museum, with your letter beside it.
% END
% IF KEPT-WROTE-BUS | He kept the letter and took the car
@ Fenn
23:44 Fenn: I waited two minutes. I thought you might still
% END
% IF -KEPT-WROTE+BUS | He did neither, and sat in the bus alone
@ Fenn
23:44 Fenn: I waited two minutes, and you were the only one. I thought the others might still
% END
% IF -KEPT-WROTE-BUS | He did neither, and took the car
@ Fenn
23:44 Fenn: I waited two minutes. I thought you might still
% END
! 23:59 · Radio · Good night.
