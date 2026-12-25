package io.github.c2k27.dms.core.crypto

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.security.SecureRandom

data class SanitizedFileOutput(
    val sanitizedTempFile: File,
    val sanitizationCode: String
)

object MetadataSanitizer {

    private val EXIF_TAGS_TO_SCRUB = listOf(
        ExifInterface.TAG_DATETIME,
        ExifInterface.TAG_DATETIME_DIGITIZED,
        ExifInterface.TAG_DATETIME_ORIGINAL,
        ExifInterface.TAG_SUBSEC_TIME,
        ExifInterface.TAG_SUBSEC_TIME_DIGITIZED,
        ExifInterface.TAG_SUBSEC_TIME_ORIGINAL,
        ExifInterface.TAG_OFFSET_TIME,
        ExifInterface.TAG_OFFSET_TIME_DIGITIZED,
        ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
        ExifInterface.TAG_GPS_LATITUDE,
        ExifInterface.TAG_GPS_LATITUDE_REF,
        ExifInterface.TAG_GPS_LONGITUDE,
        ExifInterface.TAG_GPS_LONGITUDE_REF,
        ExifInterface.TAG_GPS_ALTITUDE,
        ExifInterface.TAG_GPS_ALTITUDE_REF,
        ExifInterface.TAG_GPS_TIMESTAMP,
        ExifInterface.TAG_GPS_DATESTAMP,
        ExifInterface.TAG_GPS_PROCESSING_METHOD,
        ExifInterface.TAG_GPS_AREA_INFORMATION,
        ExifInterface.TAG_GPS_IMG_DIRECTION,
        ExifInterface.TAG_GPS_SPEED,
        ExifInterface.TAG_MAKE,
        ExifInterface.TAG_MODEL,
        ExifInterface.TAG_SOFTWARE,
        ExifInterface.TAG_ARTIST,
        ExifInterface.TAG_COPYRIGHT,
        ExifInterface.TAG_USER_COMMENT,
        ExifInterface.TAG_IMAGE_DESCRIPTION,
        ExifInterface.TAG_IMAGE_UNIQUE_ID,
        ExifInterface.TAG_CAMERA_OWNER_NAME,
        ExifInterface.TAG_BODY_SERIAL_NUMBER,
        ExifInterface.TAG_LENS_MAKE,
        ExifInterface.TAG_LENS_MODEL,
        ExifInterface.TAG_LENS_SERIAL_NUMBER,
        ExifInterface.TAG_MAKER_NOTE,
        ExifInterface.TAG_XMP
    )

    private val PDF_METADATA_KEYS = listOf(
        "/Author", "/Creator", "/Producer", "/CreationDate", "/ModDate", "/Title", "/Subject", "/Keywords"
    )

    fun sanitizeToTempFile(
        context: Context,
        inputStream: InputStream,
        mimeType: String
    ): SanitizedFileOutput {
        val workDir = File(context.cacheDir, "dms_scrub").apply { mkdirs() }
        val randomName = randomHex(16)
        val rawTemp = File(workDir, "$randomName.raw")

        FileOutputStream(rawTemp).use { out ->
            inputStream.copyTo(out, bufferSize = 16 * 1024)
        }

        val lowerMime = mimeType.lowercase()
        return when {
            lowerMime.startsWith("image/") -> sanitizeImage(rawTemp, workDir, randomName, lowerMime)
            lowerMime == "application/pdf" -> sanitizePdf(rawTemp, workDir, randomName)
            lowerMime.startsWith("video/") -> sanitizeVideoContainer(rawTemp, workDir, randomName)
            else -> SanitizedFileOutput(
                sanitizedTempFile = rawTemp,
                sanitizationCode = "STREAM_COPIED_NO_FS_META"
            )
        }
    }

    private fun sanitizeImage(
        rawTemp: File,
        workDir: File,
        randomName: String,
        mimeType: String
    ): SanitizedFileOutput {
        val cleanFile = File(workDir, "$randomName.clean")
        return try {

            try {
                val exif = ExifInterface(rawTemp.absolutePath)
                EXIF_TAGS_TO_SCRUB.forEach { tag ->
                    exif.setAttribute(tag, null)
                }
                exif.saveAttributes()
            } catch (_: Exception) {

            }

            val bitmap = BitmapFactory.decodeFile(rawTemp.absolutePath)
            if (bitmap != null) {
                val format = when {
                    mimeType.contains("png") -> Bitmap.CompressFormat.PNG
                    mimeType.contains("webp") && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> Bitmap.CompressFormat.WEBP_LOSSLESS
                    mimeType.contains("webp") -> Bitmap.CompressFormat.PNG
                    else -> Bitmap.CompressFormat.JPEG
                }
                val quality = if (format == Bitmap.CompressFormat.JPEG) 95 else 100
                FileOutputStream(cleanFile).use { fos ->
                    bitmap.compress(format, quality, fos)
                }
                bitmap.recycle()
                overwriteAndDelete(rawTemp)
                SanitizedFileOutput(cleanFile, "EXIF_GPS_REENCODED")
            } else {

                SanitizedFileOutput(rawTemp, "EXIF_SCRUBBED")
            }
        } catch (_: Exception) {
            if (cleanFile.exists()) overwriteAndDelete(cleanFile)
            SanitizedFileOutput(rawTemp, "EXIF_SCRUBBED")
        }
    }

    private fun sanitizePdf(
        rawTemp: File,
        workDir: File,
        randomName: String
    ): SanitizedFileOutput {
        val cleanFile = File(workDir, "$randomName.clean")
        return try {
            val bytes = rawTemp.readBytes()
            val scrubbed = scrubPdfInfoStrings(bytes)
            cleanFile.writeBytes(scrubbed)
            overwriteAndDelete(rawTemp)
            SanitizedFileOutput(cleanFile, "PDF_METADATA_SCRUBBED")
        } catch (_: Exception) {
            if (cleanFile.exists()) overwriteAndDelete(cleanFile)
            SanitizedFileOutput(rawTemp, "STREAM_COPIED_NO_FS_META")
        }
    }

    internal fun scrubPdfInfoStrings(source: ByteArray): ByteArray {
        val copy = source.copyOf()
        val latin = String(copy, Charsets.ISO_8859_1)
        for (key in PDF_METADATA_KEYS) {
            var searchFrom = 0
            while (true) {
                val idx = latin.indexOf(key, searchFrom)
                if (idx < 0) break
                var cursor = idx + key.length
                while (cursor < copy.size && (copy[cursor] == ' '.code.toByte() || copy[cursor] == '\t'.code.toByte())) {
                    cursor++
                }
                if (cursor < copy.size && copy[cursor] == '('.code.toByte()) {
                    cursor++
                    var depth = 1
                    while (cursor < copy.size && depth > 0) {
                        val b = copy[cursor].toInt().toChar()
                        if (b == '\\' && cursor + 1 < copy.size) {
                            copy[cursor] = ' '.code.toByte()
                            copy[cursor + 1] = ' '.code.toByte()
                            cursor += 2
                            continue
                        }
                        if (b == '(') depth++
                        else if (b == ')') {
                            depth--
                            if (depth == 0) break
                        }
                        copy[cursor] = ' '.code.toByte()
                        cursor++
                    }
                }
                searchFrom = idx + key.length
            }
        }
        return copy
    }

    private fun sanitizeVideoContainer(
        rawTemp: File,
        workDir: File,
        randomName: String
    ): SanitizedFileOutput {
        val cleanFile = File(workDir, "$randomName.clean")
        return try {
            val bytes = rawTemp.readBytes()
            val scrubbed = scrubIsoBmffUserDataBoxes(bytes)
            cleanFile.writeBytes(scrubbed)
            overwriteAndDelete(rawTemp)
            SanitizedFileOutput(cleanFile, "VIDEO_META_BOX_SCRUBBED")
        } catch (_: Exception) {
            if (cleanFile.exists()) overwriteAndDelete(cleanFile)
            SanitizedFileOutput(rawTemp, "STREAM_COPIED_NO_FS_META")
        }
    }

    internal fun scrubIsoBmffUserDataBoxes(source: ByteArray): ByteArray {
        val copy = source.copyOf()
        var offset = 0
        while (offset + 8 <= copy.size) {
            val boxSize = ((copy[offset].toInt() and 0xFF) shl 24) or
                ((copy[offset + 1].toInt() and 0xFF) shl 16) or
                ((copy[offset + 2].toInt() and 0xFF) shl 8) or
                (copy[offset + 3].toInt() and 0xFF)
            if (boxSize < 8 || offset + boxSize > copy.size) break
            val type = String(copy, offset + 4, 4, Charsets.US_ASCII)
            if (type == "udta" || type == "meta") {

                copy[offset + 4] = 'f'.code.toByte()
                copy[offset + 5] = 'r'.code.toByte()
                copy[offset + 6] = 'e'.code.toByte()
                copy[offset + 7] = 'e'.code.toByte()
                for (i in (offset + 8) until (offset + boxSize)) {
                    copy[i] = 0
                }
            }
            offset += boxSize
        }
        return copy
    }

    fun randomHex(byteCount: Int): String {
        val bytes = ByteArray(byteCount).also { SecureRandom().nextBytes(it) }
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun overwriteAndDelete(file: File) {
        try {
            if (file.exists() && file.isFile) {
                val len = file.length().coerceAtMost(128 * 1024L).toInt()
                if (len > 0) {
                    val noise = ByteArray(len).also { SecureRandom().nextBytes(it) }
                    file.outputStream().use { it.write(noise) }
                }
            }
        } catch (_: Exception) {
        } finally {
            file.delete()
        }
    }
}
