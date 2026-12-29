= EP 2 | The Fog | 13 Nov 2031 | Nobody can see the pier, and one boat is still out.
# The second question. With the clapper of e1 it leads to "home", without it to "hammer". The shed leads to "adrift".
* 05:40 · You are at pier three · the lamp lights up a white wall
@ GROUP · Pier Three
05:41 Moss: Found it. Under the nets behind the ice house, not a scratch on it.
05:42 Quill: The people in the white house. They wanted to sleep past six.
05:43 Moss: Tern has been out since four, and I cannot see the water.
% IF CLAPPER | The clapper is dry
@ Quill
05:45 Quill: You have the clapper with you. Good. It goes in with one pin.
% END
% IF -CLAPPER | The clapper went with the tide
@ Quill
05:45 Quill: The steps are empty. The tide has the clapper now.
% END
@ Moss
05:47 Moss: The ladder is wet, and I am too old for it. You say what we do.
? What happens to the bell?
- [ok] Hang it up now => You climb. Moss holds the ladder with both arms. {HUNG}
- [ok] Lock it in the shed until it is light => Moss turns the key twice and says nothing.
% IF HUNG+CLAPPER | The bell has its voice
05:55 Moss: Again. Slowly. He counts the strokes.
@ Tern
06:10 Tern: I heard it. I am at the steps. Is there tea?
% END
% IF HUNG-CLAPPER | A hammer has to do
@ Moss
05:55 Moss: Take the hammer. It sounds like a kitchen, but it is something.
@ Tern
06:30 Tern: I heard somebody beat a pan. I am on the sand, a mile too far south. Bring a rope.
% END
% IF -HUNG | It stays quiet
@ Moss
05:55 Moss: Now we stand here and listen.
@ GROUP · Pier Three
07:20 Quill: The fog is going. The small boat is not at the steps.
% END
! 07:30 · Weather · Clear until the evening.
