# Messages skin

Inside the pinned `ChatPlugin.withSkin`, select the skin from `LocalChatSkin.current` for this host.
The app kind owns it even when the thread kind or ID is identical in another fixture. Keep the shared
list, timeline, selection and reveal code. The existing `threadRow`, `receiptTicks` and `typingRow`
already gate their own indicators. Pass `skin.typing` to presence and `skin.ticks` to receipt effects.

Use `skin.initial` for a round avatar in the list and header. Supply the non-blue palette for the Messages
accent role, including readable foreground ink. Use that role for outgoing bubble ink and the composer
accent too. For a P29.03 service supply its generic glyph via the base avatar and keep the composer absent.
For other rows only the initial of the currently visible label is drawn. Resolve `skin.words` once per
host and lexicon. Its composer preserves the normal send and release actions. The proposed keys
`messages.composer.placeholder` and `messages.receipt.delivered` have English defaults for level 0.

For the header subtitle use `skin.subtitle(data, words, style.typing, number)` for both text and speech.
Supply the already formatted, revealed P29.04 mask for the exact direct thread, otherwise null.
Use `skin.corners` in the outline key. It retains the shared tail and run gap with the pinned skin radii.

On each revealed snapshot or receipt change, resolve one `words.delivery` for this thread from the
chronological `RevealedRows.size`, `rows.row(index).outgoing(player)` and current receipt for that
exact occurrence. Keep the resulting index with that snapshot. Show its small label below the bubble whose
`MessageRow.index` matches it. A later incoming message leaves the caption on the last outgoing
bubble. A newer sent-only or unknown receipt suppresses it until delivery is confirmed.

Run `bash proposals/book2/F/P29.02/check.sh` from the checkout root with JDK 21, LIB and SERIAL as in
P29.04. PINNED defaults to the checkout root and may point to a second copy of the pinned chat, model and
kernel sources. The JVM harness extracts the real skin, row, header, composer and bubble declarations
without Android rendering and uses the P29.04 number and P29.09 receipt proposals. Paired fixtures
prepare the list, header and conversation comparisons. They do not compare images.

Host wiring, lexicon registration, palette validation, Compose rendering, the actual semantics tree
and the Android golden comparison remain open. P29.01 and the approval gates
are still required. This draft provides no chapter or device evidence.
