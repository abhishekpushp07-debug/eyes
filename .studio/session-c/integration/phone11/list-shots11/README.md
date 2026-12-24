# P16.19 and P16.24 private viewport checks

Use this as a private companion to the list11 probe. It runs its own deterministic TitleSession replay using the same route, layout, actor and row helpers. It renders the three list moments in light and dark, using the kit's PhoneTall, PhoneSmall with LARGE_FONT and an additional 1.5 text scale on PhoneSmall. The frames are sampled in memory and immediately recycled. No real title screenshots or labels are copied to the handoff or repository.

The checker verifies row collection size, visual order of the button semantics, full accessible labels, available click actions, at least 48 dp targets, non-overlap and scroll coverage of every displayed conversation. It uses the shared synthetic palette with actual title lexicon, row data and kind-specific presentation. Production styling, info pages and independent visual golden approval are outside this isolated check.
