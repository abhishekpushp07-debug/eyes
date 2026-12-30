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

Save writes the TOML marks field in integer milliseconds for one path and
a trailing SHA-256 comment for the exact encoded recording. Copy the full
Binding line including its comment before parsing TOML. The legacy compiler
input is available separately. It cannot establish recording identity.
Use a browser with Web Crypto on local files.

To reproduce the copy error, set one mark and compare Binding with the
download. Previously only the download retained the recording ID. Both
now carry the same field. Load a different take of equal length and check
that restoring the copied line fails without offering a legacy override.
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
Paste the entire downloaded line including its comment. A different take
is rejected even if the duration and file name match. A bare legacy list
requires manual confirmation. Check the branch and caption order yourself.
To reproduce, change a single sample in the WAV, reload it and attempt to
restore the original download. Check that no marks appear, then reload the
original WAV and restore the same text successfully.

For a keyboard check, use two captions and a local two-second WAV. Press M
at zero with focus on Play. Seek to the end with End and back one millisecond
with Left. Focus Play and press M. Save the file, delete a mark and check
that Save is disabled. Restore the downloaded field and check that the
output is identical. Try duplicate times and check that nothing changes.

For a numeric check without audio, use 96,336 frames at 48,000 Hz. Multiplying
seconds by 1,000 used to yield 2007.0000000000002 and allow mark 2007.
The editor scales the decoded frame count first. The test above rejects 2007
on both export and restore, then accepts it with one extra frame. This checks
the editor buffer only. Resampling can change the final asset's frame count.
