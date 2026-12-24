# Unknown-number privacy

The seven-file masking change is part of the combined phone11-reviewed overlay. The shared entry point is studio.ui.phone.plugin.maskedNumber(label: String): String. The chat list, anonymous contact info, header, lock screen, shade and banner use the same safe label. A group-form notice on an unknown thread cannot add its contact name to the preview. Routes, preview content, order and badges are unchanged.

An already masked label must include at least one bullet or star. Up to four decimal digits and the small set of phone separators may also appear. Every other label becomes four bullets without recovering a suffix from the original input. Test cases exercise raw and named identities, valid phone separators, Arabic-Indic digit limits, line breaks, supplementary and superscript numerals, zero-width joiners and bidirectional controls.

The tests avoid printing input labels on comparison failure. AnonymousNoticeTest covers the masked notice projection through a VM delivery and NotificationCenter. AnonymousSessionThreadListTest mounts the list row, anonymous header and contact info and verifies the visible and accessible representations. The existing avatar test also requires unknown rows to issue no image request.
