# Tareekh · Full build archive

For the offline game alone, [download the Play ZIP](../Tareekh-Play.zip), extract it and open Tareekh.html in your browser.

For the complete project with original media, the book, the guide, tests and all 15 scripts in one archive, download the four parts below into the same folder. Keep their filenames unchanged.

1. [Tareekh-Build.zip.001](./Tareekh-Build.zip.001)
2. [Tareekh-Build.zip.002](./Tareekh-Build.zip.002)
3. [Tareekh-Build.zip.003](./Tareekh-Build.zip.003)
4. [Tareekh-Build.zip.004](./Tareekh-Build.zip.004)

Open the .001 file with 7-Zip and extract it. You can also reassemble the exact ZIP on a computer with Python 3. Run this in the folder containing the four parts.

```sh
python -c "import pathlib,hashlib; p=pathlib.Path; b=b''.join(p('Tareekh-Build.zip.%03d'%n).read_bytes() for n in range(1,5)); assert hashlib.sha256(b).hexdigest()=='5e1f7ab08552a79018052e348d876bfafecf857ecd3be0aadf63cfb0e9a342c3'; p('Tareekh-Build.zip').write_bytes(b)"
```

The assembled Tareekh-Build.zip is 37,706,083 bytes. Its SHA-256 is `5e1f7ab08552a79018052e348d876bfafecf857ecd3be0aadf63cfb0e9a342c3`.

Extract it into a new folder and follow [the build instructions](../README.md). The same files are also individually available in the parent folder.
