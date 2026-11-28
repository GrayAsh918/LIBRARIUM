package com.librarium.app.core.images

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.librarium.app.domain.model.CoverDraft
import com.librarium.app.domain.model.DomainError
import com.librarium.app.domain.model.DomainException
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

/**
 * App-owned cover files. Every imported or downloaded cover is re-encoded into a normalized
 * medium image plus a grid thumbnail, so the UI never depends on remote URLs.
 */
@Singleton
class CoverStorage @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {

    private val coversDir: File
        get() = File(context.filesDir, DIR_NAME).apply { if (!exists()) mkdirs() }

    fun absolutePath(relativePath: String?): String? {
        val file = resolve(relativePath) ?: return null
        return if (file.exists()) file.absolutePath else null
    }

    fun readBytes(relativePath: String?): ByteArray? {
        val file = resolve(relativePath) ?: return null
        return if (file.exists()) runCatching { file.readBytes() }.getOrNull() else null
    }

    suspend fun importFromUri(uri: Uri): CoverDraft = withContext(Dispatchers.IO) {
        val input = runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()
            ?: throw DomainException(DomainError.IO_ERROR, "Cannot open selected image")
        input.use { decodeAndStore(it, sourceProvider = null, sourceUrl = null) }
    }

    suspend fun importFromBytes(
        bytes: ByteArray,
        sourceProvider: String?,
        sourceUrl: String?,
    ): CoverDraft = withContext(Dispatchers.IO) {
        decodeAndStore(ByteArrayInputStream(bytes), sourceProvider, sourceUrl)
    }

    suspend fun deleteFiles(vararg relativePaths: String?) = withContext(Dispatchers.IO) {
        relativePaths.filterNotNull().forEach { path ->
            resolve(path)?.delete()
        }
    }

    /**
     * Stores already-normalized image bytes (used when restoring a backup archive).
     * Returns the new relative paths for the medium image and the optional thumbnail.
     */
    suspend fun storeImported(medium: ByteArray, thumbnail: ByteArray?): Pair<String, String?> =
        withContext(Dispatchers.IO) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(medium, 0, medium.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                throw DomainException(DomainError.BACKUP_INVALID, "Cover in backup is not a valid image")
            }
            val id = UUID.randomUUID().toString()
            writeAtomically(File(coversDir, "$id.jpg"), medium)
            val thumbName = thumbnail?.let { bytes ->
                writeAtomically(File(coversDir, "${id}_thumb.jpg"), bytes)
                "$DIR_NAME/${id}_thumb.jpg"
            }
            "$DIR_NAME/$id.jpg" to thumbName
        }

    private fun resolve(relativePath: String?): File? {
        if (relativePath.isNullOrBlank()) return null
        if (relativePath.startsWith("/") || relativePath.contains("..")) return null
        val file = File(context.filesDir, relativePath)
        val root = coversDir.canonicalFile
        val canonical = runCatching { file.canonicalFile }.getOrNull() ?: return null
        return if (canonical.path.startsWith(root.path + File.separator)) canonical else null
    }

    private fun decodeAndStore(input: InputStream, sourceProvider: String?, sourceUrl: String?): CoverDraft {
        val bytes = input.readBytes()
        if (bytes.isEmpty()) throw DomainException(DomainError.IO_ERROR, "Image is empty")

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw DomainException(DomainError.IO_ERROR, "Unsupported image")
        }

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, MAX_SOURCE_SIZE)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            ?: throw DomainException(DomainError.IO_ERROR, "Cannot decode image")

        val medium = scaleDown(decoded, MAX_MEDIUM_SIZE)
        val thumbnail = scaleDown(decoded, THUMBNAIL_WIDTH)
        if (medium !== decoded) decoded.recycle()

        val id = UUID.randomUUID().toString()
        val mediumBytes = medium.toJpegBytes()
        val thumbnailBytes = thumbnail.toJpegBytes()
        val mediumWidth = medium.width
        val mediumHeight = medium.height
        if (thumbnail !== medium) thumbnail.recycle()
        medium.recycle()

        val mediumName = "$id.jpg"
        val thumbName = "${id}_thumb.jpg"
        writeAtomically(File(coversDir, mediumName), mediumBytes)
        writeAtomically(File(coversDir, thumbName), thumbnailBytes)

        return CoverDraft(
            relativePath = "$DIR_NAME/$mediumName",
            thumbnailRelativePath = "$DIR_NAME/$thumbName",
            mimeType = "image/jpeg",
            width = mediumWidth,
            height = mediumHeight,
            sha256 = mediumBytes.sha256(),
            sourceProvider = sourceProvider,
            sourceUrl = sourceUrl,
        )
    }

    private fun sampleSize(width: Int, height: Int, maxSize: Int): Int {
        var sample = 1
        while (width / (sample * 2) >= maxSize || height / (sample * 2) >= maxSize) {
            sample *= 2
        }
        return sample
    }

    private fun scaleDown(source: Bitmap, maxDimension: Int): Bitmap {
        val currentMax = max(source.width, source.height)
        if (currentMax <= maxDimension) return source
        val ratio = maxDimension.toFloat() / currentMax.toFloat()
        val width = (source.width * ratio).toInt().coerceAtLeast(1)
        val height = (source.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, width, height, true)
    }

    private fun Bitmap.toJpegBytes(): ByteArray {
        val output = ByteArrayOutputStream()
        compress(Bitmap.CompressFormat.JPEG, 88, output)
        return output.toByteArray()
    }

    private fun writeAtomically(target: File, bytes: ByteArray) {
        val temp = File(target.parentFile, "${target.name}.tmp")
        temp.writeBytes(bytes)
        if (!temp.renameTo(target)) {
            target.delete()
            if (!temp.renameTo(target)) {
                temp.delete()
                throw DomainException(DomainError.IO_ERROR, "Cannot store cover file")
            }
        }
    }

    private fun ByteArray.sha256(): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(this)
        return digest.joinToString("") { "%02x".format(it) }
    }

    private companion object {
        const val DIR_NAME = "covers"
        const val MAX_SOURCE_SIZE = 2048
        const val MAX_MEDIUM_SIZE = 1200
        const val THUMBNAIL_WIDTH = 360
    }
}
