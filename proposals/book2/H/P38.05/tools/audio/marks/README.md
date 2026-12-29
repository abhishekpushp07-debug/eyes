# Local line marks

Open index.html from disk in a Web Audio browser. Load one local clip, paste
one line per caption and enter the minimum quiet gap in milliseconds. Blank lines
are ignored. Replace marks from silence starts at the first audible frame and
after each strictly longer gap. The detector uses a 2% peak threshold across
channels. Check the proposed starts by ear. Replacing marks discards manual edits.

Tab between controls. Use Home or arrow keys on the playhead to seek. Play
and press M while focus is on a button to insert a start. Choose a row with
the arrows and use Hear line to audition up to the next mark or the end.
Use the two nudge buttons for 10 ms steps. Delete a mark and tap again to
move further. Loading another file clears the timing list.

Save exports only the TOML marks field, in integer milliseconds for one path.
Use a separate list per branch. Confirm durations against the final encoded
asset before binding. No recording, file name or caption is exported.

Run `node --test tests/marks.test.js` here. For the second simulation, open
the local index.html in a fresh headless browser with console and network
listeners attached before navigation. Require zero page or console errors and
zero network requests. Both resources should load over file URLs only.

To resume, load the same clip and lines, expand Restore saved timing, paste
the field from marks.toml and activate Replace marks from saved timing.
A successful restore replaces the entire list. An invalid field, mismatched
count or out-of-range time leaves the existing list and export intact.
The field has no clip identifier. Check the recording and branch yourself.

For a keyboard check, use two captions and a local two-second WAV. Press M
at zero with focus on Play. Seek to the end with End and back one millisecond
with Left. Focus Play and press M. Save the file, delete a mark and check
that Save is disabled. Restore the downloaded field and check that the
output is identical. Try duplicate times and check that nothing changes.
