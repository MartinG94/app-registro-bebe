package com.marting94.registrobebe

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.SecureRandom
import java.time.LocalDate
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

internal const val MIN_BACKUP_PASSWORD = 8
internal const val MAX_PHOTO_BYTES = 8 * 1024 * 1024
private const val MAX_ROW_BYTES = 1024 * 1024
private const val MAX_JSON_BYTES = 48 * 1024 * 1024
private const val MAX_EVENTS = 100_000
private const val MAGIC = 0x5242424B // RBBK
private const val VERSION = 9
private const val TAG_BYTES = 16
private val backupJson = Json { encodeDefaults = true }

internal class UnknownBackupVersion : Exception()
internal class InvalidBackupFile : Exception()
internal class BackupTooLarge : Exception()

@Serializable
private data class BackupIndex(val createdAt: Long, val settings: Journal, val count: Int)

internal data class BackupContent(val createdAt: Long, val journal: Journal) {
    val photoCount get() = journal.vaccineCard.size + journal.events.sumOf { it.photoIds.size }
}

// All versions authenticate the index, each event and each JPEG independently. The index fixes
// the record count. An implicit sequence number binds every record to its position in this file.
private class BackupCipher(password: CharArray, private val header: ByteArray) {
    private val key: SecretKeySpec
    private var sequence = 0

    init {
        val spec = PBEKeySpec(password, header.copyOfRange(5, 21), 600_000, 256)
        try {
            val raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            try {
                key = SecretKeySpec(raw, "AES")
            } finally {
                raw.fill(0)
            }
        } finally {
            spec.clearPassword()
        }
    }

    fun process(mode: Int, bytes: ByteArray): ByteArray {
        val nonce = ByteBuffer.allocate(12).put(header, 21, 8).putInt(sequence++).array()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(mode, key, GCMParameterSpec(128, nonce))
        cipher.updateAAD(header)
        return cipher.doFinal(bytes)
    }
}

private fun Journal.checkSettings() {
    require(events.isEmpty())
    require(profile.minMinutes in 1..1440 && profile.maxMinutes in profile.minMinutes..1440)
    require(profile.backupDays in listOf(0, 7, 30))
    if (profile.birth.isNotBlank()) LocalDate.parse(profile.birth) else require(profile.birth.isEmpty())
    require(growthError() == null)
    require(sleep == null || sleep.savedAt != null)
    reference(firstSlot)
    for ((key, choice) in choices) {
        require(choice.feed?.isFeed != false)
        choice.skippedFeed?.let { require(it.key == key && it.from <= it.to) }
        choice.skippedPump?.let { require(it.key == key && it.from <= it.to && it.withPump) }
    }
    timer?.let {
        require(it.runningSince == null && it.side in Kind.BREAST.options && it.segments.isNotEmpty())
        require(it.finish(it.segments.last().end).error(Long.MAX_VALUE) == null)
    }
}

private class BackupChecks {
    private val eventIds = mutableSetOf<String>()
    private val photoIds = mutableSetOf<String>()
    private var jsonBytes = 0

    fun row(size: Int) {
        jsonBytes += size
        if (size > MAX_ROW_BYTES || jsonBytes > MAX_JSON_BYTES) throw BackupTooLarge()
    }

    fun event(item: Care) {
        require(item.id.isNotBlank() && eventIds.add(item.id))
        require(item.error(Long.MAX_VALUE) == null)
        photos(item.photoIds)
    }

    fun photos(ids: List<String>) {
        ids.forEach { require(UUID.fromString(it).toString() == it && photoIds.add(it)) }
    }
}

internal fun Journal.writeBackup(
    output: OutputStream, password: CharArray, createdAt: Long, photo: (String) -> ByteArray
) {
    require(password.size >= MIN_BACKUP_PASSWORD && password.any { !it.isWhitespace() })
    if (events.size > MAX_EVENTS) throw BackupTooLarge()
    require(milkError() == null)
    require(sleepError(createdAt) == null)
    require(medicineError(createdAt) == null)
    require(vaccineError(createdAt) == null)
    require(healthError(createdAt) == null)
    // Only the snapshot is paused. Resuming after a transfer must not count the intervening hours.
    val settings = copy(events = emptyList(), timer = timer?.pause(createdAt), sleep = sleep?.snapshot(createdAt))
    settings.checkSettings()
    val header = ByteBuffer.allocate(29).putInt(MAGIC).put(VERSION.toByte())
        .put(ByteArray(24).also { SecureRandom().nextBytes(it) }).array()
    val cipher = BackupCipher(password, header)
    val out = DataOutputStream(output)
    val checks = BackupChecks()
    out.write(header)
    fun write(bytes: ByteArray) {
        val sealed = cipher.process(Cipher.ENCRYPT_MODE, bytes)
        out.writeInt(sealed.size)
        out.write(sealed)
    }
    fun json(value: String) {
        val bytes = value.encodeToByteArray()
        checks.row(bytes.size)
        write(bytes)
    }
    fun writePhotos(ids: List<String>) {
        ids.forEach {
            val bytes = photo(it)
            if (bytes.size > MAX_PHOTO_BYTES) throw BackupTooLarge()
            require(bytes.isNotEmpty())
            write(bytes)
        }
    }
    checks.photos(vaccineCard)
    json(backupJson.encodeToString(BackupIndex(createdAt, settings, events.size)))
    writePhotos(vaccineCard)
    for (event in events) {
        checks.event(event)
        json(backupJson.encodeToString(event))
        writePhotos(event.photoIds)
    }
    out.flush()
}

// Staged photo IDs are private to this import. The caller commits them only after full validation.
internal fun readBackup(input: InputStream, password: CharArray, stage: (String, ByteArray) -> String): BackupContent {
    val source = DataInputStream(input)
    if (source.readInt() != MAGIC) throw InvalidBackupFile()
    val version = source.readUnsignedByte()
    if (version !in 1..VERSION) throw UnknownBackupVersion()
    // The original version byte is part of the authenticated data, including for 0.1.8 backups.
    val header = ByteBuffer.allocate(29).putInt(MAGIC).put(version.toByte()).array()
    source.readFully(header, 5, 24)
    val cipher = BackupCipher(password, header)
    val checks = BackupChecks()
    fun read(limit: Int): ByteArray {
        val length = source.readInt()
        require(length in (TAG_BYTES + 1)..(limit + TAG_BYTES))
        val bytes = ByteArray(length)
        source.readFully(bytes)
        return cipher.process(Cipher.DECRYPT_MODE, bytes)
    }
    fun json(): String {
        val bytes = read(MAX_ROW_BYTES)
        checks.row(bytes.size)
        return bytes.decodeToString(throwOnInvalidSequence = true)
    }
    val index = backupJson.decodeFromString<BackupIndex>(json())
    require(index.count in 0..MAX_EVENTS && index.createdAt > 0)
    index.settings.checkSettings()
    if (version < 5) require(index.settings.sleep == null && !index.settings.profile.sleepNotice)
    if (version < 6) require(index.settings.treatments.isEmpty())
    if (version < 7) require(index.settings.features == Features())
    if (version < 8) require(index.settings.vaccineCard.isEmpty() && index.settings.vaccinePlans.isEmpty() &&
        Feature.VACCINE in index.settings.features)
    if (version < 9) require(Feature.HEALTH in index.settings.features)
    checks.photos(index.settings.vaccineCard)
    val card = index.settings.vaccineCard.map { id -> stage(id, read(MAX_PHOTO_BYTES)) }
    val records = List(index.count) {
        val event = backupJson.decodeFromString<Care>(json())
        checks.event(event)
        if (version < 4) require(!event.kind.isPediatric && event.additionalPhotos.isEmpty() && event.answer == null)
        if (version < 5) require(event.kind != Kind.SLEEP)
        if (version < 6) require(event.kind != Kind.MEDICINE)
        if (version < 8) require(event.kind != Kind.VACCINE)
        if (version < 9) require(event.kind != Kind.HEALTH)
        event.withPhotos(event.photoIds.map { id -> stage(id, read(MAX_PHOTO_BYTES)) })
    }
    require(source.read() == -1)
    val journal = index.settings.copy(events = records.sortedByDescending { it.start }, vaccineCard = card)
    require(journal.milkError() == null)
    require(journal.sleepError(index.createdAt) == null)
    require(journal.medicineError(index.createdAt) == null)
    require(journal.vaccineError(index.createdAt) == null)
    require(journal.healthError(index.createdAt) == null)
    journal.plan()
    return BackupContent(index.createdAt, journal)
}
