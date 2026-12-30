# ADR-3057 · The invitation is the key of a sealed build

Accepted 2026-12-29 for Phase 57

## Context

Unreleased chapters go to invited players. The app has no network, and no server may be needed to open it. An APK can be
unpacked by anybody, so what lies in it in clear is published. The digests in `index.json` prove that a file is whole. They do
not prove who wrote it, because whoever changes a file can change its digest.

## Decision

- What is not released is not in the build. `studioc seal` cuts the compiled title first and seals what is left.
- Each file is sealed with AES-256-GCM under the key of its episode. Title, path and slot are authenticated with it.
- The keys are random and new in every run, so a file of an older edition does not open in the next, and neither do the keys
  of a player who has left. They lie in the build only inside doors, one for each invited player. A door opens with a key made
  from his sixteen characters by PBKDF2 with HMAC-SHA-256 and 100,000 rounds. The characters carry 65 random bits.
- One ECDSA P-256 signature covers `seal.json`, which holds the digest of the index as it lies there, and the index holds the
  digest of every plain file. In a build with doors the index is sealed like the rest, because whoever has the digest of a
  short paper can try out what it says. `seal.json` also signs `seal.files`, a list of the digests of the sealed files, by
  which a finished build is checked without any key.
- The compiler names a picture by its digest. In a build with doors it gets another name, made from that one with a key of
  this build, so nobody can prove by a name that a picture he owns is in it. It is the key of the title, which also makes
  the keys of the files. The two never meet, because the message for a file begins with `STSL` and that for a name with `assets/`.
- The app holds a list of public keys, normally the one in use and the next one. With a list, an unsigned folder is refused.
  An unreadable list trusts nobody. Without a list nothing changes, so every existing build reads as before.
- The seal lies below `PackReader`. Packs, compiler and saves know nothing of it, and compiling stays deterministic.
- Only the platform's own cryptography and the JDK's `keytool` are used. No dependency is added.

A password for the whole build was rejected: it names nobody and cannot be taken back. A server that hands out keys was
rejected: it needs an account, a permission and a network. Signing without sealing stays possible for the ordinary release.

## Consequences

A leaked build without a code opens nothing. It says which title it is, which episodes are in it, how many doors with which
marks, and how many files of which size there are and to which episode each belongs: no words, no digest of a plain file and
no name of a picture. The length of a plain file can be worked out to the byte. So whoever already holds the very same picture
as a file finds its length here, which is no proof and nearly one. Padding would hide it and change the format. With a code it names its invitation. A build is sealed for named people, so a new
player needs a new build. Sealing the same title twice gives different bytes, since keys and nonces are never used again.
A sealed file is a few dozen bytes longer and is opened whole in memory.

A pin that only a later episode names keeps its place in the released packs and loses its words. Its episode therefore has
another digest once that episode is released. The structure hash stays the same, and saves go on.

It does not stop an invited player from copying what he sees, nor a rooted phone from reading memory. The custody of the
signing key is in [keys.md](../book3/keys.md). `ReleasedTitleTest`, `SealCommandTest`, `TamperTest`, `ClearTextTest` and
`KeyRotationTest` protect the decision. What a phone costs to open an episode still has to be measured on one.

## Reversal

Build the app without `seal/keys.txt` and with the compiler's folder. Plain folders open as before and saves are not touched.
