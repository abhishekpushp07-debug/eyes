# Title folders

Each title has its own directory. Its manifest controls season and episode order.
An episode filename is relative to its season. Number the files from one.

```text
titles/<id>/
├── title.toml                 Identity, seasons, apps and content rules
├── cast.toml                  Contacts, aliases and threads
├── rules.toml                 Optional rules
├── clues.toml                 Optional clues
├── lexicon.toml               Optional interface words
├── seasons/
│   └── s<N>/
│       ├── e<N>.txt           Original UTF-8 episode
│       ├── e<N>.bind.toml     Optional media bindings
│       └── SHA256SUMS         Owner-supplied byte checks, when present
├── assets/
│   ├── img/                   Images and depth maps
│   ├── audio/                 Voice and cues
│   ├── model/                 Models
│   ├── doc/                   Documents
│   └── LICENSES.md            Ownership and licence records
└── builders/                  Private working notes, always excluded
```

Keep the original bytes, including line endings. Verify them against the
owner's checksum list before compiling. Never include private notes in
diagnostic excerpts, generated fixtures, reports, packs or the app.
