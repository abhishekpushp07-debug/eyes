# Person page

Create `PersonPage.Visible` from the current revealed season view. Supply the single cast player, visible peers keyed by cast ID with their current naming stamp and service classification, visible messenger threads keyed by thread ID and the app IDs that own them. A null peer identifies a group with current visible members. Pass the host's display labels for each row. Never use a preload, group alias or future title as a private heading.

The menu uses `owner`. All app entry points use `page` for the same cast ID. Supply individual revealed calls with their season-unique IDs in log order and a calls app ID only when installed. Each call preserves its own log row. Media requires an opened preview and the sender's visible thread. Its source retains episode and sequence.

`Visible` snapshots its inputs, including group membership. Build a new view after a reveal, rewind or profile change. Resolve the current page by `contact` even if two people have the same heading. Pass the captured row to the current page's `open` with the phone navigator callback. Discard the tap when the page is gone. Only rows from the current page can navigate, even if a different profile now shows identical labels and destinations.

From the checkout root use JDK 21 and LIB and SERIAL as in P29.04. Run `bash proposals/book2/F/P29.16/check.sh`. The synthetic JVM check compiles P29.03 service classification, P29.04 identity, P29.15 naming and the model's frozen collections. It extracts ContactKind and SysEvent from the model sources. The two heading fixtures prepare saved and unsaved cases only. Real Mini data, live cast, log and navigator adapters, Compose rendering and Android SHOT remain open.
