# The key that signs the private builds

This page is for the owner. It answers seven questions.

1. Where does the key live?
2. Who knows it?
3. How is the first one made?
4. How is the next one made before it is needed?
5. What happens the day one is lost?
6. What happens the day one is stolen?
7. What does all this not stop?

Lines marked **OWNER** are yours alone. Nobody else, and no program in this repository, makes the real key, asks for it or
prints it. Until now only throwaway keys were used, made and deleted by the tests.

## Three words

- **Key.** A secret file that can sign. Whoever has the file and its pass phrase can sign in your name.
- **Public line.** One line of text that belongs to a key. It can only check a signature. It may be seen by anyone.
- **The list.** The public lines the app trusts. It lies inside the app, in `seal/keys.txt`. A sealed build that was signed by
  a key outside this list does not open.

This key is not the key that signs the app for Android. That one is described in `docs/security.md`. Keep the two apart. The
sixteen characters you give to a player are a third thing: they are in your private panel book, and they open the story.

## 1. Where does the key live?

- **OWNER** In one file, `seal-1.p12`, in a private folder on your own computer.
- The folder is outside every repository. The tool refuses a key that lies in one, because one careless commit would publish it.
- **OWNER** One copy on a USB stick, in a drawer or a safe. No copy in a mail, a chat or a shared cloud folder.
- The pass phrase is never written into a file of the project. You type it when you seal a build.

## 2. Who knows it?

- **OWNER** Two people: you, and one person you trust and name yourself. If only one person knows it, one accident ends it.
- The second person has the USB stick or the pass phrase in a closed envelope. Both together only if you want that person to
  be able to sign alone.
- Write down, on paper, who the two are and on which day they were told. Do not write it here. This repository is public.

## 3. How is the first one made?

**OWNER** This needs a computer with Java, once. Open a terminal and type:

```sh
mkdir -p ~/studio-keys
chmod 700 ~/studio-keys
keytool -genkeypair -alias seal -dname CN=seal -keyalg EC -groupname secp256r1 -validity 10000 -storetype PKCS12 -keystore ~/studio-keys/seal-1.p12
```

It asks for a pass phrase twice and shows nothing while you type. Take five or six words that do not belong together.

`studioc` is the studio's own tool. Whoever builds the app makes it ready on your computer with
`./gradlew :script:cli:installDist`, and may sit beside you. Only you type the pass phrase.

Then ask for the public line of the key. The first command waits for the pass phrase and also shows nothing:

```sh
read -rs STUDIO_SEAL_PASS; export STUDIO_SEAL_PASS
studioc keys trust ~/studio-keys/seal-1.p12
```

It prints one line. The sixteen signs after the `#` are the name of the key. Send this line to whoever builds the app: it is no
secret. It goes into the list.

To seal a build, in the same terminal:

```sh
export STUDIO_SEAL_STORE=~/studio-keys/seal-1.p12
studioc seal <compiled title> --through s1/e01 --doors <your private list> --out <a new folder>
studioc seal-check <that folder> --title <compiled title>
```

If the writer has answered lost players, add `--replies <the list of replies>` to the second command. The answers then lie sealed in
the build. Like your list of doors, that list stays outside every repository.

The last command looks for lines of the story that can still be read, and must say `No line in clear`. Close the terminal when you
are done. It forgets the pass phrase.

The app for your invited players is made from that folder. Put the list of public lines beside the title in it, and nothing else:

```sh
studioc keys trust ~/studio-keys/seal-1.p12 > <that folder>/keys.txt
./gradlew :app:checkReleaseContentsRelease -Pstudio.titles=<title> -Pstudio.sealedTitles=<that folder>
```

The build looks at the finished app without any key. It stops when a file is missing, open, too long or not signed by a line of the
list, and in the same way when any title lies open in a build that was given `-Pstudio.sealedTitles`.

The closed track of a store takes a bundle and no APK. `./gradlew :app:checkBundleContentsRelease` with the same two properties makes
it and looks at it by the same rules. Without `-Pstudio.sealedTitles` a sealed title is refused in a bundle, so none gets into the
public one by accident.

One thing it cannot see, because the seal hides it: whether the title was compiled with `--release`. `studioc seal` says
`Please look: this folder was not compiled with --release` when it was not. Then stop and compile it again. An app for players refuses
such a title, and nobody could begin.

## 4. How is the next one made before it is needed?

**OWNER** On the same day as the first one. Do step 3 again with the name `seal-2.p12` and another pass phrase. Ask for its public
line as well. The list in the app then has two lines: the key in use and the next one.

Put `seal-2.p12` away, on its own stick, in another place than the first. Sign nothing with it. It waits.

Because every app already knows the next key, you can change to it on any day, and no player notices. Change once a year, or
when the second person changes:

1. Sign the next build with `seal-2.p12`.
2. Make `seal-3.p12` and ask for its public line.
3. The next app gets a list with 2 and 3. Line 1 is taken out. From then on this app refuses everything key 1 has signed.
4. Delete `seal-1.p12` and its copies when nobody plays a build that it signed.

These steps were rehearsed from end to end with throwaway keys. The test `KeyRotationTest` does it again on every run.

## 5. What happens the day one is lost?

Lost means: nobody can open the file any more, and nobody else has it.

- Nothing stops. Builds that are out keep opening, because opening needs only the public line.
- **OWNER** Sign the next build with the waiting key, then go on with steps 2 and 3 above.
- If both are lost: make two new ones. The players need a new app with the new list, installed over the old one. Their progress stays.
- If only the pass phrase is lost, the key is lost. Nobody can bring it back, and no tool here can.

## 6. What happens the day one is stolen?

Stolen means: somebody else may have the file and the pass phrase. If you are not sure, treat it as stolen.

1. **OWNER** The same day, sign with the waiting key and stop using the stolen one.
2. **OWNER** Make a new waiting key.
3. Send every player a new app whose list does not hold the stolen key.
4. Tell the players to install only what comes from you, until they have that app.
5. Write down what happened and when, on paper or in your private folder.

What the thief can do: sign a false story folder that an old app would accept, if he also gets it onto that phone. What he
cannot do with this key: open a sealed build, read who your players are, or sign the app itself. If a list of invitation codes
was stolen too, close those doors and invite these people again: the panel book does both.

## 7. What does all this not stop?

- A player who was let in can photograph the screen, film it, or tell a friend.
- Somebody who takes his own phone apart with special tools can copy the story out of its memory while he plays.
- Somebody can change the app itself. A normal phone refuses to install it over ours, but a person who wants to can install the
  changed one.
- A mark says whose invitation it was. It does not say whose hand it was. A phone can be lent or stolen.

The seal keeps the story from people who were not invited, and shows where a leak came from. It does not make copying impossible,
and nothing that runs on somebody else's phone can.

## What waits for the owner

- **OWNER** Make `seal-1.p12` and `seal-2.p12`, and keep them as said above.
- **OWNER** Name the second person.
- **OWNER** Hand over the two public lines.

Until then there is no real sealed build. Everything else is ready and was tried with throwaway keys.
