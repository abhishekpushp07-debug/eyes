# Twelve people and the store

This page is for the owner. It says how a round of invited players gets the game through Google Play, what the store asks, what
we answer, and what to do when a code reaches somebody it was not meant for.

Lines marked **OWNER** are yours alone: your account, your key, your invitations, your money. No program in this repository does
them, and nobody here asks you for a password.

**How sure is this?** What Google asks was looked up on 29 December 2026 through a search over Google's own help pages. The
pages themselves could not be opened from where this was written. Every such line carries a number, and the addresses stand at
the end. Google changes its rules. Open the page before you rely on the line.

## The road in short

| # | Step | Who | Minutes |
|---|---|---|---|
| 1 | Write down who is invited, one door for each person, and one more for the store's reviewer | **OWNER** | not measured |
| 2 | Make the build of the round and let it be checked | whoever builds | not measured |
| 3 | Fill in the store's questions (the answers stand below) | **OWNER** | not measured |
| 4 | Put the build on the closed track, with the list of addresses | **OWNER** | not measured |
| 5 | Wait until the store has looked at it: usually seven days or less, sometimes longer [1] [4] | | days |
| 6 | Send each person two things: the store's link and their own letter with the code | **OWNER** | not measured |
| 7 | Fourteen days of playing | the players | 14 days |
| 8 | Ask for their pages, read what they wrote, close the round | **OWNER** | not measured |

The minutes are filled in by the first person who walks this road with a clock. Until then nothing stands there.

### Steps 1 and 2, word for word

Walked on 30 December 2026 with the practice title and a throwaway key, as far as the sealed folder. The app itself and the store
were not part of that walk. `~/round` is your private folder: any name, outside every repository.

```sh
mkdir -p ~/round && chmod 700 ~/round
studioc panel invite ~/round --name store --language english
studioc panel invite ~/round --name <any name> --phone "<model>" --language hinglish
studioc panel list ~/round
```

`invite` prints a letter with the code: copy it whole, one for each person. `list` shows who is in and how many more may come.
Languages are `hinglish`, `hindi` and `english`.

```sh
studioc compile <title> --release --out <a new folder>
studioc seal <that folder>/<title> --through s1/e01 --doors ~/round --out <another new folder>
studioc seal-check <the sealed folder> --title <the compiled title>
```

Without `--release`, `seal` stops and says so. The last line must say `No line in clear`. The key and its pass phrase, and how the
app is made from the sealed folder, stand in `docs/book3/keys.md`, step 3. **Invite everybody first and seal then:** whoever comes later has no door in this
build.

## Who has to have twelve people?

- A **personal** developer account made after 13 November 2023 needs a closed test before it may publish for everybody: at least
  twelve people, opted in without a break for the last fourteen days before you ask. [1]
- Somebody who leaves the test and comes back begins again at day one. [1] So invite a few more than twelve. How many more is your
  choice; Google names no number.
- Google then asks how the test went, whether people really played, and what you changed after what they said. [1] The page with
  the remarks and what became of each is your answer to that.
- **OWNER** Look in your console which kind of account you have. Only you can see it.

## Before the first build

- **OWNER** The developer account. It costs money and asks for your identity. Google shows some of your details to players.
  Look at which ones before you confirm.
- **OWNER** An address where testers can write to you. The store wants one and shows it to them. Take one that is not your private one.
- **OWNER** A page with a privacy text. Google wants a link to one even from an app that collects nothing. [3] A text you can use
  stands below.
- New apps go to Google as a *bundle* (`.aab`), and Google keeps the key that signs the app for the phones. [5] That is not the key
  that seals the story. The sealing key never leaves you (`docs/book3/keys.md`).

## The list of invited people

- On the closed track you give the store a list of e-mail addresses, typed in or as a file with one address on each line. [2]
- It has to be the address of the Google account that person uses in the Play Store. A different one is the most common reason for
  "app not available". Ask each person for exactly that one.
- The list lives in your console and nowhere else. **No address, no name and no list of doors ever goes into this repository.** It is public.
- The store does not write to these people. You send them the link, and it appears only when the test is published. [2] They open
  it, agree to test, and install. Searching for the game in the store finds nothing. [2]

## The thirteenth door

The store's reviewer opens the app like everybody else and stands before a closed door. An app that cannot be looked at can be
refused. So:

1. Give the reviewer a door of their own: `studioc panel invite ~/round --name store --language english`. Never the code of a
   player: a picture that turns up later would then point at a person who did nothing.
2. In the console, under *App content*, at the question about sign-in, choose that part of the app is restricted, and put in the
   code with these words in English: [6]

   > This is a private test of an unfinished story. On the first screen, type the code below and tick the first line.
   > The code can be used again and again and from anywhere. No account and no network are needed.

3. The reviewer is not one of the twelve. What this door writes does not count in the round. `studioc round check` knows this
   door by the name `store`, so invite nobody else under that name.

## What the store asks, and what we answer

The answers are true for a round made as described here. If anything is added to the app later, go through them again.

| The store asks | Our answer | Why it is true |
|---|---|---|
| Does the app collect or share user data? | No | Nothing is sent. The build has no permission to use the network, and the release check looks. What stays on the phone need not be declared. [3] |
| Is the form needed on a closed track? | Yes | Only an app that is on the *internal* track alone is free of it. [3] |
| And the page a player hands over? | Not collected | The player saves a file and gives it to you by a way of their own choosing. |
| Can people ask for deletion? | They do it themselves | *Your page*, *Leave and delete it all* deletes page, words, key and saves. |
| Ads? | No | |
| Purchases? | No | |
| Is part of the app restricted? | Yes | The thirteenth door, above. |
| Age and content | **OWNER** | Only you know the story. Answer for the darkest scene, not for the first one. |
| Who is it for? | **OWNER** | Not for children, if the story is not. |

Two things that others collect, and we do not:

- The Play Store itself may tell you about crashes and installs on phones whose owners allowed that. It comes from Google, not
  from the game. Our privacy text says so.
- Android can keep a copy of an app's files in a player's own Google account. For a sealed title this is switched off: the save, the
  page and the key stay on the phone. A new phone therefore begins again.

### A privacy text you can use

**OWNER** Read it, change what is not true for you, put your address in.

> This is a private test of an unfinished story. The game sends nothing. What you do is written down on your phone only: always
> your place in the story and your answers, and if you say yes, where you stopped and what was hard. You can read all of it under "Your page", and
> delete all of it under "Leave and delete it all". It reaches me only if you save that page and give it to me yourself. The screen carries
> a faint mark that belongs to your invitation. Google Play may show me installs and crashes, if you allowed that on your phone.
> Questions: [address]

## When somebody passes a code on

You notice it because a picture turns up, or because somebody writes to you whom you do not know.

1. **Ask before you accuse.** A mark says whose invitation it was, not whose hand it was. Phones are lent, lost and stolen.
2. `studioc trace <picture> --book ~/round` says which door it was. Sometimes it says that it cannot tell. Then it cannot. A
   picture of a black page names nobody, and on Android 8 and 9 no dark page does. Ask for a picture of a bright page, or for the
   message with the code.
3. Take that person's address out of the list on the closed track. From then on the store gives them no new build.
4. Close the door: `studioc panel leave ~/round <door>`. The next build is made without it, and the code opens nothing there.
5. **What cannot be undone:** a build that is already installed keeps opening with its code, without any network. We chose that,
   because the other way would mean asking a server each time somebody wants to play.
6. If a list with several codes was lost, close all of these doors and invite the people again.

## Without the store?

You can also hand over the app as a file. It is quicker, and good for one or two people beside you. Know this before you choose it:

- It does not count for the twelve people of the store.
- From January 2027 Google begins, country by country, to stop ordinary phones from installing apps of developers who are not
  registered with it. There is a free small account for a limited number of phones; Google's own pages name different numbers
  (20 and 50), so look before you count on it. [7]
- An app from the store and the same app from a file are signed with different keys, unless you gave Google your own key at the
  start. The phone then refuses to put one over the other, and whoever changes loses the saves. One road for each person.

## Sources, looked up on 29 December 2026

1. App testing requirements for new personal developer accounts: https://support.google.com/googleplay/android-developer/answer/14151465
2. Set up an open, closed, or internal test: https://support.google.com/googleplay/android-developer/answer/9845334
3. Provide information for Google Play's Data safety section: https://support.google.com/googleplay/android-developer/answer/10787469
4. Publish your app: https://support.google.com/googleplay/android-developer/answer/9859751
5. The future of Android App Bundles is here: https://android-developers.googleblog.com/2021/06/the-future-of-android-app-bundles-is.html
6. Requirements for providing sign in details for review: https://support.google.com/googleplay/android-developer/answer/15748846
7. Android developer verification: https://developer.android.com/developer-verification

Written without a source, from general knowledge: that the account costs money and that the store shows some of your details; that the
wrong account is the most common reason for "app not available" (Google's forum names it as one reason).
