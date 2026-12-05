package com.qmdl.android.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream

object MediaStoreExporter {

  private fun sanitizeFileName(raw: String, fallbackExt: String = "mp3"): String {
    val cleaned = raw
      .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
      .trim()
      .trim('.')
    return cleaned.ifEmpty { "qmdl_track_${System.currentTimeMillis()}.$fallbackExt" }
  }

  fun lrcFileNameFor(audioOrBaseName: String): String {
    val safe = sanitizeFileName(audioOrBaseName, "lrc")
    return if (safe.endsWith(".lrc", ignoreCase = true)) {
      safe
    } else {
      val base = safe.substringBeforeLast('.', safe).ifBlank { safe }
      "$base.lrc"
    }
  }

  private fun mimeTypeFor(fileName: String): String =
    when (fileName.substringAfterLast('.', "").lowercase()) {
      "flac" -> "audio/flac"
      "m4a", "mp4" -> "audio/mp4"
      "wav" -> "audio/wav"
      "ogg" -> "audio/ogg"
      else -> "audio/mpeg"
    }

  /**
   * Streaming audio export to system Music/QMDL directory using a 16KB buffer.
   * Avoids loading 50-100MB lossless FLAC files into a single heap ByteArray (prevents OOM).
   */
  suspend fun exportAudioStream(
    context: Context,
    fileName: String,
    input: InputStream,
  ): String = withContext(Dispatchers.IO) {
    val safeName = sanitizeFileName(fileName)
    val mime = mimeTypeFor(safeName)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val values = ContentValues().apply {
        put(MediaStore.Audio.Media.DISPLAY_NAME, safeName)
        put(MediaStore.Audio.Media.MIME_TYPE, mime)
        put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/QMDL")
        put(MediaStore.Audio.Media.IS_MUSIC, 1)
        put(MediaStore.Audio.Media.IS_PENDING, 1)
      }
      val resolver = context.contentResolver
      val uri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
        ?: throw IOException("无法写入系统音乐库")
      try {
        resolver.openOutputStream(uri)?.use { out ->
          input.copyTo(out, bufferSize = 16 * 1024)
          out.flush()
        } ?: throw IOException("无法打开输出流")
        values.clear()
        values.put(MediaStore.Audio.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
      } catch (e: Exception) {
        runCatching { resolver.delete(uri, null, null) }
        throw e
      }
      "Music/QMDL/$safeName"
    } else {
      @Suppress("DEPRECATION")
      val base = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
      val dir = File(base, "QMDL").apply { mkdirs() }
      val target = File(dir, safeName)
      target.outputStream().use { out ->
        input.copyTo(out, bufferSize = 16 * 1024)
        out.flush()
      }
      MediaScannerConnection.scanFile(context, arrayOf(target.absolutePath), arrayOf(mime), null)
      target.absolutePath
    }
  }

  /**
   * Exports a `.lrc` synced lyric file to `Music/QMDL/` right next to the exported audio file.
   * On OEM ROMs that restrict non-audio MediaStore.Files writes inside DIRECTORY_MUSIC,
   * gracefully falls back to `Download/QMDL/` so export always succeeds.
   */
  suspend fun exportLyricText(
    context: Context,
    audioOrLrcName: String,
    lrcText: String,
  ): String = withContext(Dispatchers.IO) {
    val safeName = lrcFileNameFor(audioOrLrcName)
    val bytes = (if (lrcText.endsWith('\n')) lrcText else "$lrcText\n").toByteArray(Charsets.UTF_8)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val resolver = context.contentResolver
      // Prefer Music/QMDL so players auto-discover the companion .lrc next to the audio file
      val musicResult = runCatching {
        val values = ContentValues().apply {
          put(MediaStore.MediaColumns.DISPLAY_NAME, safeName)
          put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
          put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/QMDL")
          put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Files.getContentUri("external"), values)
          ?: throw IOException("MediaStore.Files 拒绝写入 Music/QMDL")
        try {
          resolver.openOutputStream(uri)?.use { it.write(bytes) }
            ?: throw IOException("无法打开歌词输出流")
          values.clear()
          values.put(MediaStore.MediaColumns.IS_PENDING, 0)
          resolver.update(uri, values, null, null)
        } catch (e: Exception) {
          runCatching { resolver.delete(uri, null, null) }
          throw e
        }
        "Music/QMDL/$safeName"
      }
      if (musicResult.isSuccess) return@withContext musicResult.getOrThrow()

      // Fallback to Download/QMDL if the ROM enforces strict audio-only in DIRECTORY_MUSIC
      val dlValues = ContentValues().apply {
        put(MediaStore.Downloads.DISPLAY_NAME, safeName)
        put(MediaStore.Downloads.MIME_TYPE, "text/plain")
        put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/QMDL")
        put(MediaStore.Downloads.IS_PENDING, 1)
      }
      val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, dlValues)
        ?: throw IOException("无法写入系统下载目录")
      try {
        resolver.openOutputStream(uri)?.use { it.write(bytes) }
          ?: throw IOException("无法打开歌词输出流")
        dlValues.clear()
        dlValues.put(MediaStore.Downloads.IS_PENDING, 0)
        resolver.update(uri, dlValues, null, null)
      } catch (e: Exception) {
        runCatching { resolver.delete(uri, null, null) }
        throw e
      }
      "Download/QMDL/$safeName"
    } else {
      @Suppress("DEPRECATION")
      val base = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
      val dir = File(base, "QMDL").apply { mkdirs() }
      val target = File(dir, safeName)
      target.writeBytes(bytes)
      MediaScannerConnection.scanFile(context, arrayOf(target.absolutePath), arrayOf("text/plain"), null)
      target.absolutePath
    }
  }

  suspend fun exportAudioBytes(
    context: Context,
    fileName: String,
    bytes: ByteArray,
  ): String = exportAudioStream(context, fileName, bytes.inputStream())

  suspend fun saveQrToGallery(
    context: Context,
    bytes: ByteArray,
    label: String = "qmdl_login_qr",
  ): String = withContext(Dispatchers.IO) {
    val fileName = sanitizeFileName("${label}_${System.currentTimeMillis()}.png", "png")
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/QMDL")
        put(MediaStore.Images.Media.IS_PENDING, 1)
      }
      val resolver = context.contentResolver
      val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        ?: throw IOException("无法保存到相册")
      try {
        resolver.openOutputStream(uri)?.use { it.write(bytes) }
          ?: throw IOException("无法写入图片")
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
      } catch (e: Exception) {
        runCatching { resolver.delete(uri, null, null) }
        throw e
      }
      "Pictures/QMDL/$fileName"
    } else {
      @Suppress("DEPRECATION")
      val base = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
      val dir = File(base, "QMDL").apply { mkdirs() }
      val target = File(dir, fileName)
      target.writeBytes(bytes)
      MediaScannerConnection.scanFile(context, arrayOf(target.absolutePath), arrayOf("image/png"), null)
      target.absolutePath
    }
  }
}
