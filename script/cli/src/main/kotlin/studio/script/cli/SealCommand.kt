package studio.script.cli

import studio.kernel.Hash
import studio.script.model.seal.BuildMark
import studio.script.model.seal.DoorPlace
import studio.script.model.seal.Invitation
import studio.script.model.seal.KeyRing
import studio.script.model.seal.PackSignature
import studio.script.model.seal.SealStatement
import studio.script.model.seal.SealVerdict
import studio.script.model.seal.SealedFolder
import studio.script.model.seal.SealedPack
import studio.script.model.seal.TrustedKeys
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.security.KeyPair
import java.security.SecureRandom
import kotlin.io.path.name

/** One invited player, as the owner's private list knows him: his mark and the code he was given. */
internal class Guest(
    val mark: BuildMark,
    val invitation: Invitation,
) {
    companion object {
        /** One guest a line, `number mark code`; `#` begins a remark. A fault is told by its line, never by its text. */
        fun list(lines: List<String>): List<Guest> {
            val guests =
                lines.mapIndexedNotNull { index, line ->
                    val words = line.substringBefore('#').split(' ', '\t').filter(String::isNotBlank)
                    if (words.isEmpty()) {
                        null
                    } else {
                        read(words)
                            ?: refuse("Line ${index.inc()} of the doors is not `number mark code`")
                    }
                }
            val single =
                guests.distinctBy { it.invitation.door }.size == guests.size &&
                    guests.distinctBy { it.mark }.size == guests.size
            if (!single) refuse("Two doors have the same number or the same mark")
            return guests
        }

        private fun read(words: List<String>): Guest? {
            if (words.size != COLUMNS) return null
            val (number, mark, code) = words
            val invitation = Invitation.of(code)?.takeIf { it.door == number.toIntOrNull() } ?: return null
            return BuildMark.of(mark)?.let { Guest(it, invitation) }
        }

        private const val COLUMNS = 3
    }
}

/**
 * The files of one build: `index.json` with the digests of the plain bytes, as the phone's reader expects it, the
 * statement, its signature, and every other file at its old path. With guests each file is sealed with the key of its slot.
 * The keys are made here for this one build, are never used again and stand in it only inside the guests' rings: whoever
 * left holds nothing that opens the next build. Without guests nothing is sealed.
 */
internal fun ReleasedTitle.seal(
    guests: List<Guest>,
    signer: KeyPair,
    random: SecureRandom = SecureRandom(),
): Map<String, ByteArray> {
    fun fresh(size: Int) = ByteArray(size).also(random::nextBytes)
    val manifest = folder.pack.manifest
    val keys = slots.values.toSet().associateWith { fresh(SealedPack.KEY_BYTES) }
    val ring = KeyRing(keys)
    val doors =
        guests.map { guest ->
            val place = DoorPlace(manifest.id, guest.invitation.door, guest.mark)
            ring.wrap(place, guest.invitation.keyFor(place), fresh(SealedPack.NONCE))
        }
    val index = folder.index()
    val digest = Hash.sha256(index).hex
    val statement = SealStatement(manifest.id, manifest.version, digest, episodes, manifest.locale, doors).encode()
    val payload =
        if (guests.isEmpty()) {
            folder.files
        } else {
            folder.files.mapValues { (path, plain) ->
                val slot = slots.getValue(path)
                SealedPack.seal(plain, slot, keys.getValue(slot), fresh(SealedPack.NONCE), manifest.id, path)
            }
        }
    val signature = PackSignature.sign(statement, signer).encode()
    return payload + mapOf(INDEX to index, SealStatement.FILE to statement, SealStatement.SIGNATURE_FILE to signature)
}

/** Opens a finished build the way a phone does, with one of its own codes, and compares every byte. */
internal fun ReleasedTitle.opensAgain(
    build: Map<String, ByteArray>,
    guest: Guest?,
    trusted: TrustedKeys,
): Boolean {
    val title = folder.pack.manifest.id
    val verdict =
        SealedFolder(title, trusted, build::getValue).open { door ->
            guest?.takeIf { it.invitation.door == door.number }?.run {
                invitation.keyFor(
                    DoorPlace(title, door.number, mark),
                )
            }
        }
    return verdict is SealVerdict.Open && folder.files.all { (path, plain) -> plain.contentEquals(verdict.read(path)) }
}

/** The panel book, so that whoever left it has no door in the next build, or a plain list with one guest a line. */
private fun guests(file: Path): List<Guest> {
    if (file.name != PanelFolder.BOOK) return Guest.list(Files.readAllLines(file))
    return Guest.list(
        PanelFolder(file.parent).book().guests.map { "${it.door.number} ${it.door.mark} ${it.door.code}" },
    )
}

/** `studioc seal <compiled-title-dir> --through s1/e03 --doors <private file>|none [--replies <private file>] --out <dir>` */
internal fun sealCommand(call: PanelCall): Int {
    val options = call.options(THROUGH, DOORS, REPLIES, OUT)
    val source = call.operands.singleOrNull()
    if (source == null || !options.keys.containsAll(listOf(THROUGH, DOORS, OUT))) {
        call.output.appendLine(
            "Usage: studioc seal <compiled-title-dir> $THROUGH s1/e03 $DOORS <private file>|$NOBODY " +
                "[$REPLIES <private file>] $OUT <dir>",
        )
        return USAGE
    }
    val guests = guests(call, options.getValue(DOORS))
    val replies = options[REPLIES]?.let { replies(call, it, guests) }
    val signer = SigningKeys.signer(call)
    val title = TitleFolder.read(call.file(source))
    val plain = title.releasedThrough(options.getValue(THROUGH))
    val released = replies?.into(plain, title) ?: plain
    val build = released.seal(guests, signer)
    val trusted = TrustedKeys.read(TrustedKeys.line(signer.public).orEmpty()) ?: TrustedKeys.NOBODY
    if (!released.opensAgain(build, guests.firstOrNull(), trusted)) {
        refuse("The finished build does not open again. Nothing was written")
    }
    writeBuild(call.file(options.getValue(OUT)).resolve(title.pack.manifest.id.value), build)
    val what = listOfNotNull(released.episodes.joinToString(), replies?.note, "${build.size} files")
    call.output.appendLine("${state(guests)}: ${what.joinToString()}, ${build.values.sumOf { it.size }} bytes")
    call.output.appendLine("Signed by ${trusted.names.joinToString()}")
    if (!title.pack.release) call.output.appendLine("Please look: this folder was not compiled with --release")
    released.notes.forEach(call.output::appendLine)
    return SUCCESS
}

private fun state(guests: List<Guest>) =
    if (guests.isEmpty()) "Signed, not sealed" else "Sealed for ${guests.size} doors"

private fun guests(
    call: PanelCall,
    doors: String,
): List<Guest> {
    if (doors == NOBODY) return emptyList()
    val guests = guests(call.privateFile(doors))
    if (guests.isEmpty()) refuse("The list of doors is empty. Say $DOORS $NOBODY for a build that is not sealed")
    return guests
}

private fun replies(
    call: PanelCall,
    list: String,
    guests: List<Guest>,
): SealedReplies {
    if (guests.isEmpty()) refuse("Replies go into a sealed build only. Here they would stand in clear")
    return SealedReplies.read(call.privateFile(list))
}

/** A half written build must never look like a whole one, and an older one is never overwritten. */
private fun writeBuild(
    target: Path,
    build: Map<String, ByteArray>,
) {
    if (Files.exists(target)) refuse("$target is there already. Remove it or name another folder")
    Files.createDirectories(target.parent)
    val stage = Files.createTempDirectory(target.parent, ".seal-")
    try {
        writeFiles(stage, build)
        Files.move(stage, target, ATOMIC_MOVE)
    } finally {
        stage.toFile().deleteRecursively()
    }
}

private const val THROUGH = "--through"
private const val DOORS = "--doors"
private const val REPLIES = "--replies"
private const val OUT = "--out"
private const val NOBODY = "none"
