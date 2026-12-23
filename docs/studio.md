# How Studio hosts a story

**Studio** is the Android app and the tools that turn phone stories into playable games.
A **title** is one game. Its folder gives the game an identity and describes the phone.
A **season** groups episodes in play order and carries the player's choices between them.
An **episode** is a playable script with a beginning, choices and an ending.
A **pack** is the compiled, versioned content the app loads for play.

Change a title by editing files in `titles/<id>/`. Change engine behaviour in Kotlin.
The compiler reads the public title files and produces a pack. At runtime the engine
reads the pack. It never reads the writer's working folder or checks for a particular title.

A title supplies scripts, cast and threads, names for tools and apps, the phone's look,
pacing numbers, interface strings, assets, media bindings and content rules. It can
ask for a message to arrive after a pause or name an item of evidence.

The engine decides how a chat scrolls, how to save a pin and how to write and restore
a save file. These behaviours apply to every title. Private notes stay out of the pack.

## Add a new game in ten steps

1. Copy `titles/_template/` to `titles/<id>/` with a new lowercase id.
2. Set the id, name, language and versions in `titles/<id>/title.toml`.
3. Add contacts, aliases and threads to `titles/<id>/cast.toml`.
4. List seasons, episode files, apps and tools in `titles/<id>/title.toml`.
5. Write the first episode in `titles/<id>/seasons/s1/e1.txt`.
6. Connect media to the script in `titles/<id>/seasons/s1/e1.bind.toml`.
7. Add original or licensed media in `titles/<id>/assets/`.
8. Record sources and permissions in `titles/<id>/assets/LICENSES.md`.
9. Run `studioc doctor` to find missing or inconsistent declarations.
10. Run `./gradlew compileTitles` to build the packs.
