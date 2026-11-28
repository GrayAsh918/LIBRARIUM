package com.librarium.app.core.backup

import com.librarium.app.domain.model.DomainError
import com.librarium.app.domain.model.DomainException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object BackupZipper {

    fun write(
        output: OutputStream,
        manifestBytes: ByteArray,
        dataBytes: ByteArray,
        coverFiles: Map<String, ByteArray>,
    ) {
        val zip = ZipOutputStream(output.buffered())
        zip.use { stream ->
            stream.putNextEntry(ZipEntry(BackupCodec.MANIFEST_FILE))
            stream.write(manifestBytes)
            stream.closeEntry()

            stream.putNextEntry(ZipEntry(BackupCodec.DATA_FILE))
            stream.write(dataBytes)
            stream.closeEntry()

            coverFiles.forEach { (path, bytes) ->
                stream.putNextEntry(ZipEntry(path))
                stream.write(bytes)
                stream.closeEntry()
            }
        }
    }

    fun read(input: InputStream): ParsedBackup {
        var manifestBytes: ByteArray? = null
        var dataBytes: ByteArray? = null
        val covers = mutableMapOf<String, ByteArray>()
        var totalCoverBytes = 0L

        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                try {
                    if (entry.isDirectory) continue
                    val name = entry.name
                    if (name.contains("..") || name.startsWith("/") || name.startsWith("\\")) {
                        throw invalid("Unsafe entry path: $name")
                    }
                    when {
                        name == BackupCodec.MANIFEST_FILE ->
                            manifestBytes = readLimited(zip, BackupCodec.maxManifestBytes(), name)
                        name == BackupCodec.DATA_FILE ->
                            dataBytes = readLimited(zip, BackupCodec.maxDataBytes(), name)
                        name.startsWith(BackupCodec.COVERS_PREFIX) -> {
                            val bytes = readLimited(zip, MAX_COVER_BYTES, name)
                            totalCoverBytes += bytes.size
                            if (totalCoverBytes > BackupCodec.maxTotalCoverBytes()) {
                                throw invalid("Backup covers are too large")
                            }
                            covers[name] = bytes
                        }
                        else -> Unit
                    }
                } finally {
                    zip.closeEntry()
                }
            }
        }

        val manifest = parseManifest(manifestBytes ?: throw invalid("manifest.json is missing"))
        val dataRaw = dataBytes ?: throw invalid("data.json is missing")
        if (manifest.formatVersion > BackupCodec.FORMAT_VERSION) {
            throw DomainException(DomainError.BACKUP_UNSUPPORTED_VERSION, "Backup version is not supported")
        }
        if (BackupCodec.sha256(dataRaw) != manifest.dataSha256) {
            throw invalid("Backup data checksum mismatch")
        }
        val data = BackupCodec.decode(dataRaw)
        if (data.formatVersion > BackupCodec.FORMAT_VERSION) {
            throw DomainException(DomainError.BACKUP_UNSUPPORTED_VERSION, "Backup data version is not supported")
        }
        verifyCounts(manifest, data)
        return ParsedBackup(manifest = manifest, data = data, coverFiles = covers)
    }

    private fun parseManifest(bytes: ByteArray): BackupManifest =
        runCatching { BackupCodec.json.decodeFromString(BackupManifest.serializer(), bytes.decodeToString()) }
            .getOrElse { throw invalid("Cannot parse manifest.json") }

    private fun verifyCounts(manifest: BackupManifest, data: BackupData) {
        fun expected(key: String) = manifest.counts[key]
        if (expected("works") != null && expected("works") != data.works.size) {
            throw invalid("Works count mismatch")
        }
        if (expected("readingRecords") != null && expected("readingRecords") != data.readingRecords.size) {
            throw invalid("Reading records count mismatch")
        }
        if (expected("covers") != null && expected("covers") != data.covers.size) {
            throw invalid("Covers count mismatch")
        }
    }

    private fun readLimited(input: InputStream, limit: Int, entryName: String): ByteArray {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read <= 0) break
            total += read
            if (total > limit) throw invalid("Entry is too large: $entryName")
            output.write(buffer, 0, read)
        }
        return output.toByteArray()
    }

    private fun invalid(message: String): DomainException =
        DomainException(DomainError.BACKUP_INVALID, message)

    private const val MAX_COVER_BYTES = 24 * 1024 * 1024
}
