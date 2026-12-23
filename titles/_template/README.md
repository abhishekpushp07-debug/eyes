# Start a title

The sample uses an unprotected .story file. To try the ordinary .txt layout in a separate folder, run `python3 tools/export_fixture.py template /tmp/starter` from the repository root. The episode contents are identical. The studio CLI is a later build milestone.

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
