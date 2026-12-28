# Template measurements

Keep P31.02 alongside this folder. Run `bash check.sh /path/to/compiler-libs /path/to/serialization-core.jar`
using the libraries listed in P31.02.

The viewer supplies a decoded template table, pixel width, density and font scale. Use the same text shaper
for measurement and drawing. Each slot receives its available width and a system role. Grid and underline
rules sit inside the slot edges. MESSAGE slots share a neutral conversation row. A source index belongs to
a whole line box, including all its columns or its generated number. Furniture has no source address.

Assumptions for this draft

- Only `auto` advances the document-wide counter. Literal numbers stay intact. Brackets use parentheses
  and Roman tokens use upper case.
- The first register row per sheet holds the supplied column headings. The first unnumbered paragraph at
  the start of a letter supplies the salutation. Mail uses sender and received metadata once.
- The caller validates template IDs and binds immutable documents before measurement. The host supplies
  theme tokens and real system font metrics. Tests use synthetic metrics.

The title table decoder, kit and viewer integration, module checkGenericity and both themes of TemplatesShots
remain open. No golden or device evidence is claimed.
