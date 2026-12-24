# Shell performance
1. Read frame progress in a graphics layer, outside composition and measure.
2. Animate scale, translation and alpha. Keep text and padding fixed.
3. Reuse the icon bounds measured at rest until the next layout.
4. Retain the outgoing window only during a visible transition.
5. Drop covered screens and keep their routes in plain state.
6. Read each badge independently and observe only the clock minute in the bar.
7. Keep one wallpaper decode per window across lock, home and the outer frame.
8. Measure the grid, status bar, wallpaper and app after their first composition.
9. Use the studio.shell.reduce trace to distinguish commits from animation frames.
10. Check the mounted child counters after each transition step and confirm each moving layer reads its progress.
