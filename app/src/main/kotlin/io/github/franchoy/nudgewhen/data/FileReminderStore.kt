package io.github.franchoy.nudgewhen.data

import io.github.franchoy.nudgewhen.domain.PersistenceRecoveryReason
import io.github.franchoy.nudgewhen.domain.PersistenceRecoveryRequiredException
import io.github.franchoy.nudgewhen.domain.Reminder
import io.github.franchoy.nudgewhen.domain.ReminderStore
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.CharBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.nio.channels.FileChannel
import java.nio.file.AccessMode
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.PosixFileAttributes
import java.nio.file.attribute.PosixFilePermission
import java.nio.file.attribute.PosixFilePermissions
import java.nio.file.attribute.UserPrincipal
import java.time.DateTimeException
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Base64

/**
 * File-backed [ReminderStore] using a line-oriented wire format.
 *
 * Three header versions are supported on load:
 *
 *   NWR1
 *   <id><TAB><base64url-encoded-utf-8-text>
 *   ...
 *
 *   NWR2
 *   <id><TAB><base64url-encoded-utf-8-text><TAB><done-literal>
 *   ...
 *
 *   NWR3
 *   <id><TAB><base64url-encoded-utf-8-text><TAB><done-literal><TAB><time-literal>
 *   ...
 *
 * `done-literal` is `0` for `done = false` and `1` for `done = true`.
 *
 * `time-literal` is `-` for an absent reminder time, or a minute-precision
 * local wall-clock timestamp written as `uuuu-MM-dd'T'HH:mm`, for example
 * `2024-01-31T08:30`.
 *
 * Records are separated by a single LF (`\n`). There is no trailing LF after
 * the final record, and `save(emptyList())` produces exactly the header line
 * `NWR3`. ID grammar rules and Base64URL-with-padding are used both when
 * loading and when saving.
 *
 * Backward compatibility on load:
 * - NWR1 records load with `done = false` and `time = null`.
 * - NWR2 records load with their stored `done` value and `time = null`.
 * - NWR3 records load with their stored `done` value and their stored time.
 *
 * NWR1 and NWR2 are read-only formats: loading never rewrites the file. The
 * first later successful persistence-changing save rewrites the same file as
 * NWR3 (lazy in-place format migration). No migration flag, no separate
 * migration file and no load-time rewrite are performed.
 *
 * Headers other than `NWR1`, `NWR2` and `NWR3` are rejected with
 * `IllegalStateException`.
 *
 * Date/time validation:
 * - One explicitly constructed strict formatter is used in both directions:
 *   `DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm").withResolverStyle(ResolverStyle.STRICT)`.
 * - A loaded time literal is parsed with that formatter, is rejected when the
 *   year is outside `1..9999` or when seconds/nanoseconds are non-zero, and
 *   is then re-serialized with the very same formatter. The re-serialized
 *   text must be exactly equal to the original literal, so only canonical
 *   timestamps are accepted.
 * - A save-side time is accepted when it is `null`, when seconds and
 *   nanoseconds are zero and when the year is inside `1..9999`; otherwise an
 *   `IllegalArgumentException` is raised.
 * - Malformed persisted data raises `IllegalStateException`.
 *
 * Validation correctness boundary:
 * - `save` validates the complete input list before accessing the filesystem.
 *   A failed validation does not modify the canonical or staging file.
 * - `save` serializes the complete output in memory before writing.
 * - Legacy-format lazy migration to NWR3 is provided by controller-level
 *   no-save paths (same-state `setDone`, same-state `setTime` and
 *   normalized-identical `edit`), which do not invoke `save`. The first
 *   successful persistence-changing save rewrites the complete file as NWR3.
 * - Save uses private same-directory staging, complete channel writing,
 *   force, established close and one atomic namespace replacement.
 * - A move exception or uncertain channel closure fences subsequent saves.
 *   Load reads only the canonical file; it never clears the fence.
 * - Requires a stable app-owned local directory and one serial writer.
 *   No universal power-loss or durable-directory-commit guarantee.
 */
class FileReminderStore internal constructor(
    private val file: File,
    private val io: ReminderFileIo,
) : ReminderStore {
    constructor(file: File) : this(file, NioReminderFileIo)

    private var recoveryRequired = false
    private var saveInProgress = false

    override fun load(): List<Reminder> {
        val target = resolveTarget()
        if (!inspectCanonical(target)) return emptyList()

        val rawBytes = io.read(target.canonical)

        val fileText: String = decodeStrictUtf8(rawBytes, "persistence file")

        if (fileText.isEmpty()) {
            throw IllegalStateException("Empty persistence file")
        }

        val lines: List<String> = splitLogicalLines(fileText)

        if (lines.isEmpty()) {
            throw IllegalStateException("Empty persistence file")
        }

        val header = lines[0]
        if (header != HEADER_NWR1 && header != HEADER_NWR2 && header != HEADER_NWR3) {
            throw IllegalStateException("Unsupported persistence file header")
        }

        val records: List<String> = lines.drop(1)
        val reminders = ArrayList<Reminder>(records.size)
        val seenIds = HashSet<String>(records.size)

        for (record in records) {
            if (record.isEmpty()) {
                throw IllegalStateException("Blank reminder record")
            }

            val firstTab = record.indexOf('\t')
            if (firstTab < 0) {
                throw IllegalStateException("Reminder record without TAB separator")
            }

            val id: String
            val encodedText: String
            val doneLiteral: String?
            val timeLiteral: String?

            if (header == HEADER_NWR3) {
                val secondTab = record.indexOf('\t', firstTab + 1)
                if (secondTab < 0) {
                    throw IllegalStateException(
                        "NWR3 reminder record missing done field TAB separator",
                    )
                }
                val thirdTab = record.indexOf('\t', secondTab + 1)
                if (thirdTab < 0) {
                    throw IllegalStateException(
                        "NWR3 reminder record missing time field TAB separator",
                    )
                }
                if (record.indexOf('\t', thirdTab + 1) >= 0) {
                    throw IllegalStateException(
                        "NWR3 reminder record with extra TAB separator",
                    )
                }
                id = record.substring(0, firstTab)
                encodedText = record.substring(firstTab + 1, secondTab)
                doneLiteral = record.substring(secondTab + 1, thirdTab)
                timeLiteral = record.substring(thirdTab + 1)
            } else if (header == HEADER_NWR2) {
                val secondTab = record.indexOf('\t', firstTab + 1)
                if (secondTab < 0) {
                    throw IllegalStateException(
                        "NWR2 reminder record missing done field TAB separator",
                    )
                }
                if (record.indexOf('\t', secondTab + 1) >= 0) {
                    throw IllegalStateException(
                        "NWR2 reminder record with extra TAB separator",
                    )
                }
                id = record.substring(0, firstTab)
                encodedText = record.substring(firstTab + 1, secondTab)
                doneLiteral = record.substring(secondTab + 1)
                timeLiteral = null
            } else {
                if (record.indexOf('\t', firstTab + 1) >= 0) {
                    throw IllegalStateException("Reminder record with multiple TAB separators")
                }
                id = record.substring(0, firstTab)
                encodedText = record.substring(firstTab + 1)
                doneLiteral = null
                timeLiteral = null
            }

            validateLoadedId(id)
            if (!seenIds.add(id)) {
                throw IllegalStateException("Duplicate reminder id: $id")
            }

            val decodedText: String = decodeBase64UrlToText(encodedText, id)
            val done: Boolean = when (doneLiteral) {
                null -> false
                "0" -> false
                "1" -> true
                else -> throw IllegalStateException(
                    "Invalid done literal for reminder id: $id",
                )
            }
            val time: LocalDateTime? = when {
                timeLiteral == null -> null
                timeLiteral == ABSENT_TIME_LITERAL -> null
                else -> parseLoadedTime(timeLiteral, id)
            }
            reminders.add(Reminder(id, decodedText, done, time))
        }

        return reminders
    }

    override fun save(reminders: List<Reminder>) {
        check(!recoveryRequired) { "Persistence recovery requires a fresh process" }
        check(!saveInProgress) { "Reentrant persistence save" }
        saveInProgress = true
        try {
            saveValidated(reminders)
        } finally {
            saveInProgress = false
        }
    }

    private fun saveValidated(reminders: List<Reminder>) {
        val seenIds = HashSet<String>(reminders.size)
        for (reminder in reminders) {
            validateSaveId(reminder.id)
            if (!seenIds.add(reminder.id)) {
                throw IllegalArgumentException("Duplicate reminder id: ${reminder.id}")
            }
            validateSaveTime(reminder.time)
        }

        val encoded: ByteArray = serialize(reminders)
        publish(encoded)
    }

    private data class Target(val canonical: Path, val owner: UserPrincipal)

    private fun resolveTarget(): Target {
        val absolute = file.toPath().toAbsolutePath()
        val leaf = absolute.fileName ?: throw IOException("Missing canonical leaf")
        require(leaf.toString() != "." && leaf.toString() != "..") { "Unsafe canonical leaf" }
        val parent = io.resolveParent(absolute.parent ?: throw IOException("Missing parent"))
        val attributes = io.attributes(parent)
        check(attributes.isDirectory) { "Persistence parent is not a directory" }
        io.checkReadable(parent, directory = true)
        return Target(parent.resolve(leaf), attributes.owner())
    }

    // Only absence from the exact leaf inspection is interpreted as absence.
    // Parent resolution, access checks and subsequent reads are outside this catch.
    private fun inspectLeaf(path: Path): PosixFileAttributes? = try {
        io.attributes(path)
    } catch (absent: NoSuchFileException) {
        null
    }

    private fun inspectCanonical(target: Target): Boolean {
        val attributes = inspectLeaf(target.canonical) ?: return false
        check(attributes.isRegularFile && attributes.owner() == target.owner) {
            "Unsafe canonical persistence file"
        }
        io.checkReadable(target.canonical, directory = false)
        return true
    }

    private fun requireSafeStage(
        stage: Path,
        attributes: PosixFileAttributes,
        target: Target,
        canonicalPresent: Boolean,
        exactMode: Boolean,
    ) {
        check(attributes.isRegularFile && attributes.owner() == target.owner) {
            "Unsafe staging entry"
        }
        val permissions = attributes.permissions()
        check(if (exactMode) permissions == STAGE_PERMISSIONS else STAGE_PERMISSIONS.containsAll(permissions)) {
            "Unsafe staging permissions"
        }
        check(!canonicalPresent || !io.sameFile(stage, target.canonical)) {
            "Staging entry aliases the canonical file"
        }
    }

    private fun publish(encoded: ByteArray) {
        val target = resolveTarget()
        val canonicalPresent = inspectCanonical(target)
        val stage = target.canonical.resolveSibling(target.canonical.fileName.toString() + ".nwr-stage")
        val stale = inspectLeaf(stage)
        if (stale != null) {
            requireSafeStage(stage, stale, target, canonicalPresent, exactMode = false)
            io.unlink(stage)
        }

        // A failed create that did not return a handle establishes no ownership.
        val channel = io.createStage(stage, STAGE_PERMISSIONS)
        var verified = false
        var primary: Throwable? = null
        try {
            requireSafeStage(stage, io.attributes(stage), target, canonicalPresent, exactMode = true)
            verified = true
            val bytes = ByteBuffer.wrap(encoded)
            while (bytes.hasRemaining()) {
                val before = bytes.position()
                val remaining = bytes.remaining()
                val limit = bytes.limit()
                val written = channel.write(bytes)
                if (written <= 0 || written > remaining || bytes.position() - before != written || bytes.limit() != limit) {
                    throw IOException("Invalid staging write progress")
                }
            }
            channel.force(true)
        } catch (failure: Throwable) {
            primary = failure
        }

        // Exactly one close attempt, including a failed write/force/verification.
        // Never retry close or unlink while closure is uncertain.
        try {
            channel.close()
        } catch (closeFailure: Throwable) {
            recoveryRequired = true
            val earlier = primary
            if (earlier != null && earlier !is Exception) {
                suppress(earlier, closeFailure)
                throw earlier
            }
            if (closeFailure !is Exception) {
                if (earlier != null) suppress(closeFailure, earlier)
                throw closeFailure
            }
            val cause = earlier ?: closeFailure
            if (earlier != null) suppress(earlier, closeFailure)
            throw PersistenceRecoveryRequiredException(PersistenceRecoveryReason.PRECOMMIT_RESOURCE_UNCERTAIN, cause)
        }

        val failure = primary
        if (failure != null) {
            if (verified) {
                // Stable private-directory custody is required. Reinspect before the
                // single cleanup attempt; never unlink an unverified/unsafe leaf.
                try {
                    requireSafeStage(stage, io.attributes(stage), target, canonicalPresent, exactMode = true)
                    io.unlink(stage)
                } catch (cleanupFailure: Throwable) {
                    if (cleanupFailure !is Exception && failure is Exception) {
                        suppress(cleanupFailure, failure)
                        throw cleanupFailure
                    }
                    suppress(failure, cleanupFailure)
                }
            }
            throw failure
        }

        // The actual atomic replacement is the commit point. Any exceptional
        // completion is unacknowledged, even when the provider refused to move.
        recoveryRequired = true
        try {
            io.atomicMove(stage, target.canonical)
        } catch (failure: Exception) {
            throw PersistenceRecoveryRequiredException(PersistenceRecoveryReason.COMMIT_OUTCOME_UNKNOWN, failure)
        }
        // Only a normal move return acknowledges publication. No later I/O.
        recoveryRequired = false
    }

    private fun suppress(primary: Throwable, secondary: Throwable) {
        if (primary !== secondary) primary.addSuppressed(secondary)
    }

    private fun serialize(reminders: List<Reminder>): ByteArray {
        val builder = StringBuilder()
        builder.append(HEADER_NWR3)
        for (reminder in reminders) {
            val textBytes = reminder.text.toByteArray(StandardCharsets.UTF_8)
            val encodedText = Base64.getUrlEncoder().encodeToString(textBytes)
            builder.append('\n')
            builder.append(reminder.id)
            builder.append('\t')
            builder.append(encodedText)
            builder.append('\t')
            builder.append(if (reminder.done) "1" else "0")
            builder.append('\t')
            val time = reminder.time
            builder.append(if (time == null) ABSENT_TIME_LITERAL else formatSaveTime(time))
        }
        return builder.toString().toByteArray(StandardCharsets.UTF_8)
    }

    private fun validateSaveId(id: String) {
        if (id.isEmpty() ||
            id.contains('\t') ||
            id.contains('\r') ||
            id.contains('\n')
        ) {
            throw IllegalArgumentException("Invalid reminder id")
        }
    }

    private fun validateLoadedId(id: String) {
        if (id.isEmpty()) {
            throw IllegalStateException("Empty reminder id")
        }
        if (id.contains('\t')) {
            throw IllegalStateException("Reminder id contains TAB")
        }
        if (id.contains('\r')) {
            throw IllegalStateException("Reminder id contains CR")
        }
        // An LF in a loaded ID would already have split the record into
        // multiple logical lines, so this case is reported at split time.
    }

    private fun splitLogicalLines(text: String): List<String> {
        // Persistence records use LF as the only line separator.
        if (text.endsWith("\n")) {
            throw IllegalStateException("Trailing LF in persistence file")
        }
        return text.split("\n")
    }

    private fun decodeBase64UrlToText(encoded: String, id: String): String {
        val decodedBytes: ByteArray = try {
            Base64.getUrlDecoder().decode(encoded)
        } catch (e: IllegalArgumentException) {
            throw IllegalStateException(
                "Invalid Base64URL for reminder id: $id",
                e,
            )
        }
        return decodeStrictUtf8(decodedBytes, "reminder id $id")
    }

    private fun decodeStrictUtf8(bytes: ByteArray, source: String): String {
        val decoder = StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        try {
            val charBuffer: CharBuffer = decoder.decode(ByteBuffer.wrap(bytes))
            return charBuffer.toString()
        } catch (e: CharacterCodingException) {
            throw IllegalStateException(
                "Malformed UTF-8 in $source",
                e,
            )
        }
    }

    private fun validateSaveTime(time: LocalDateTime?) {
        if (time == null) return

        if (time.second != 0 || time.nano != 0) {
            throw IllegalArgumentException(
                "Reminder time must have minute precision: $time",
            )
        }

        if (time.year < MIN_TIME_YEAR || time.year > MAX_TIME_YEAR) {
            throw IllegalArgumentException(
                "Reminder time year is outside the accepted bounds " +
                    "$MIN_TIME_YEAR..$MAX_TIME_YEAR: $time",
            )
        }
    }

    private fun formatSaveTime(time: LocalDateTime): String = TIME_FORMATTER.format(time)

    private fun parseLoadedTime(literal: String, id: String): LocalDateTime {
        val parsed: LocalDateTime = try {
            LocalDateTime.parse(literal, TIME_FORMATTER)
        } catch (e: DateTimeException) {
            throw IllegalStateException(
                "Invalid time literal for reminder id: $id",
                e,
            )
        }

        if (parsed.year < MIN_TIME_YEAR || parsed.year > MAX_TIME_YEAR) {
            throw IllegalStateException(
                "Time literal year outside the accepted bounds for reminder id: $id",
            )
        }

        if (parsed.second != 0 || parsed.nano != 0) {
            throw IllegalStateException(
                "Time literal with non-zero seconds or nanoseconds for reminder id: $id",
            )
        }

        // Canonical-form gate: the parsed value is re-serialized with the very
        // same strict formatter and the result must equal the original literal
        // exactly. Any non-canonical spelling is rejected.
        val canonical: String = TIME_FORMATTER.format(parsed)
        if (canonical != literal) {
            throw IllegalStateException(
                "Non-canonical time literal for reminder id: $id",
            )
        }

        return parsed
    }

    companion object {
        const val HEADER_NWR1: String = "NWR1"
        const val HEADER_NWR2: String = "NWR2"
        const val HEADER_NWR3: String = "NWR3"

        private val STAGE_PERMISSIONS = setOf(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE)

        private const val ABSENT_TIME_LITERAL: String = "-"
        private const val MIN_TIME_YEAR: Int = 1
        private const val MAX_TIME_YEAR: Int = 9999

        private val TIME_FORMATTER: DateTimeFormatter = DateTimeFormatter
            .ofPattern("uuuu-MM-dd'T'HH:mm")
            .withResolverStyle(ResolverStyle.STRICT)
    }
}

/** Internal deterministic fault seam. Production uses only the default adapter. */
internal interface ReminderStageChannel {
    fun write(bytes: ByteBuffer): Int
    fun force(metadata: Boolean)
    fun close()
}

internal interface ReminderFileIo {
    fun resolveParent(path: Path): Path
    fun attributes(path: Path): PosixFileAttributes
    fun checkReadable(path: Path, directory: Boolean)
    fun read(path: Path): ByteArray
    fun sameFile(first: Path, second: Path): Boolean
    fun unlink(path: Path)
    fun createStage(path: Path, permissions: Set<PosixFilePermission>): ReminderStageChannel
    fun atomicMove(stage: Path, canonical: Path)
}

internal object NioReminderFileIo : ReminderFileIo {
    override fun resolveParent(path: Path): Path = path.toRealPath()

    override fun attributes(path: Path): PosixFileAttributes =
        Files.readAttributes(path, PosixFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)

    override fun checkReadable(path: Path, directory: Boolean) {
        val provider = path.fileSystem.provider()
        if (directory) provider.checkAccess(path, AccessMode.READ, AccessMode.EXECUTE)
        else provider.checkAccess(path, AccessMode.READ)
    }

    override fun read(path: Path): ByteArray = Files.readAllBytes(path)

    override fun sameFile(first: Path, second: Path): Boolean = Files.isSameFile(first, second)

    override fun unlink(path: Path) {
        Files.delete(path)
    }

    override fun createStage(path: Path, permissions: Set<PosixFilePermission>): ReminderStageChannel {
        val channel = FileChannel.open(
            path,
            setOf(StandardOpenOption.WRITE, StandardOpenOption.CREATE_NEW),
            PosixFilePermissions.asFileAttribute(permissions),
        )
        return object : ReminderStageChannel {
            override fun write(bytes: ByteBuffer): Int = channel.write(bytes)
            override fun force(metadata: Boolean) = channel.force(metadata)
            override fun close() = channel.close()
        }
    }

    override fun atomicMove(stage: Path, canonical: Path) {
        Files.move(stage, canonical, StandardCopyOption.ATOMIC_MOVE)
    }
}
