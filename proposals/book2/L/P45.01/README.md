# P45.01 · Draft documentation

The two account rows and the header follow the J59 draft of P44.01 exactly.
The third row permits only the product ID on a Buy press. No service is enabled.
Read ADR-0016 for the episode-pass model, local verification trade-off and exclusions.

From the directory containing P45.01, set J to the extracted J59 `proposals/book2/J`
directory and run the following Bash check. It compares every column and rejects
missing, reordered, modified or extra rows.

```bash
set -euo pipefail
source_file="${J:?set J to the J59 proposal root}/P44.01/docs/book2/outbound.md"
pin=b2abe6fa511f4c0bca807b17c5c978b0aa0ef005fc049e1824431c20f2e4afa5
printf '%s  %s\n' "$pin" "$source_file" | sha256sum --quiet -c -
account=$(grep -F '|' "$source_file")
purchase='| Purchase | Product ID only | Store billing | One Buy press | Open the store sheet | That Buy press |'
actual=$(grep -F '|' P45.01/docs/book2/outbound.md)
diff -u <(printf '%s\n' "$account" "$purchase") <(printf '%s\n' "$actual")
```

The accepted account policy, P45.19 gate, runtime consent checks and all integration
approvals remain open. Compare the approved P44.01 again before adoption.
