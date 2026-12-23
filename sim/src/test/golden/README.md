# Route transcripts

Record the first-right, wrong-first and fixed random routes from the verified
local development pack. Keep the random seed identical across comparisons.
Each line contains a context id, a sender id or dash, an item kind, a grapheme
count and the first twelve hexadecimal characters of the UTF-8 SHA-256 digest.
A final newline terminates each delivery. No preview or body is recorded.

Review only the lines that changed. Regenerate a route after verifying the
reason for its change against local input. Keep private title data and
spoiler-bearing fixtures outside version control.
