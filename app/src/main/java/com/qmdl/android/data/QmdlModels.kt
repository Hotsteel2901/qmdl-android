package com.qmdl.android.data

enum class MusicSource(val slug: String, val label: String, val shortLabel: String) {
  QQ("qq", "QQ 音乐", "QQ"),
  NETEASE("netease", "网易云音乐", "网易");

  companion object {
    fun fromSlug(slug: String?): MusicSource =
      when (slug?.trim()?.lowercase()) {
        "netease", "163", "wy", "wangyi" -> NETEASE
        else -> QQ
      }
  }
}

enum class QualityOption(val slug: String, val label: String, val shortLabel: String) {
  MP3_128("128", "128k MP3", "128k"),
  MP3_320("320", "320k MP3", "320k"),
  FLAC("flac", "FLAC 无损", "FLAC");

  companion object {
    fun fromSlug(slug: String?): QualityOption =
      entries.firstOrNull { it.slug.equals(slug, ignoreCase = true) } ?: MP3_320
  }
}

enum class MirrorOption(val slug: String, val label: String) {
  AUTO("auto", "自动 (Auto)"),
  MIGU("migu", "咪咕音乐"),
  KUWO("kuwo", "酷我音乐"),
  NETEASE("netease", "网易云音乐"),
  OFF("off", "关闭镜像");

  companion object {
    fun fromSlug(slug: String?): MirrorOption =
      entries.firstOrNull { it.slug.equals(slug, ignoreCase = true) } ?: AUTO
  }
}

enum class ThemeMode(val key: String, val label: String) {
  SYSTEM("system", "跟随系统"),
  DARK("dark", "深色"),
  LIGHT("light", "浅色");

  companion object {
    fun fromKey(key: String?): ThemeMode =
      entries.firstOrNull { it.key == key } ?: SYSTEM
  }
}

enum class LiquidGlassMode(val code: Int, val label: String) {
  FULL(0, "完整折射"),
  LITE(1, "轻量性能"),
  OFF(2, "纯净平面");

  companion object {
    fun fromCode(code: Int): LiquidGlassMode =
      entries.firstOrNull { it.code == code } ?: FULL
  }
}

data class AuthInfo(
  val loggedIn: Boolean = false,
  val uin: String = "",
  val source: String = "匿名",
  val verifyStatus: String = "anonymous",
  val nick: String = "",
  val vipType: Int = 0,
  val vipLabel: String = "",
  val verifyMessage: String = "",
  val error: String? = null,
) {
  val isInvalid: Boolean get() = loggedIn && verifyStatus == "invalid"
  val displayName: String
    get() = when {
      !loggedIn -> "QQ 匿名"
      isInvalid -> "QQ 票据失效"
      nick.isNotBlank() && vipLabel.isNotBlank() -> "$nick · $vipLabel"
      nick.isNotBlank() -> nick
      vipLabel.isNotBlank() -> "QQ · $vipLabel"
      uin.isNotBlank() -> "QQ · $uin"
      else -> "QQ 已登录"
    }
}

data class NeteaseAuthInfo(
  val loggedIn: Boolean = false,
  val source: String = "匿名",
  val verifyStatus: String = "anonymous",
  val uid: Long = 0L,
  val nickname: String = "",
  val vipType: Int = 0,
  val vipLabel: String = "",
  val verifyMessage: String = "",
  val error: String? = null,
) {
  val isInvalid: Boolean get() = loggedIn && verifyStatus == "invalid"
  val displayName: String
    get() = when {
      !loggedIn -> "网易匿名"
      isInvalid -> "网易票据失效"
      nickname.isNotBlank() && vipLabel.isNotBlank() -> "$nickname · $vipLabel"
      nickname.isNotBlank() -> nickname
      vipLabel.isNotBlank() -> "网易 · $vipLabel"
      else -> "网易已登录"
    }
}

data class HealthInfo(
  val version: String = "",
  val apiVersion: Int = 1,
  val anon: Boolean = false,
  val loginAvailable: Boolean = true,
  val loginBlockedReason: String? = null,
  val neteaseLoginAvailable: Boolean = true,
  val neteaseLoginBlockedReason: String? = null,
  val auth: AuthInfo = AuthInfo(),
  val neteaseAuth: NeteaseAuthInfo = NeteaseAuthInfo(),
  val defaultSource: String = "qq",
  val outDir: String = "",
  val bridge: String? = null,
  val defaultQuality: String = "320",
  val mirror: String = "auto",
  val verify: Boolean = true,
  val metadata: Boolean = true,
  val lyrics: Boolean = true,
  val libraryCount: Int = 0,
)

data class SongItem(
  val platform: String = "qq",
  val mid: String,
  val mediaMid: String,
  val name: String,
  val subtitle: String = "",
  val artist: String,
  val album: String,
  val albumMid: String,
  val releaseDate: String = "",
  val year: Int? = null,
  val trackNumber: Int? = null,
  val discNumber: Int? = null,
  val coverUrl: String?,
  val remoteCoverUrl: String?,
  val duration: Long,
  val durationText: String,
  val size128: Long,
  val size320: Long,
  val sizeFlac: Long,
  val qualityFlags: String,
  val fee: Int = 0,
  val playable: Boolean = true,
  val maxLevel: String = "",
) {
  val isNetease: Boolean get() = platform.equals("netease", ignoreCase = true)

  val bestBadge: String
    get() = when {
      sizeFlac > 0 || qualityFlags.contains("FLAC") -> "FLAC"
      size320 > 0 || qualityFlags.contains("320") -> "320k"
      size128 > 0 || qualityFlags.contains("128") -> "128k"
      else -> "-"
    }

  fun resolvedCover(baseUrl: String): String? {
    val cleanBase = baseUrl.trimEnd('/')
    return when {
      !coverUrl.isNullOrBlank() && coverUrl.startsWith("/") -> "$cleanBase$coverUrl"
      !coverUrl.isNullOrBlank() -> coverUrl
      !remoteCoverUrl.isNullOrBlank() -> remoteCoverUrl
      else -> null
    }
  }
}

data class SearchResponse(
  val platform: String = "qq",
  val songs: List<SongItem>,
  val page: Int,
  val limit: Int,
  val hasMore: Boolean,
)

data class LyricLine(
  val timeMs: Long,
  val time: String,
  val text: String,
  val trans: String? = null,
)

data class LyricData(
  val mid: String = "",
  val platform: String = "qq",
  val hasLyric: Boolean = false,
  val hasTrans: Boolean = false,
  val lineCount: Int = 0,
  val lrc: String = "",
  val lines: List<LyricLine> = emptyList(),
)

data class SavedLyricResult(
  val fileName: String,
  val path: String,
  val lineCount: Int,
  val hasTrans: Boolean,
)

data class JobItem(
  val id: Long,
  val platform: String = "qq",
  val mid: String,
  val name: String,
  val artist: String,
  val albumMid: String,
  val coverUrl: String?,
  val requestedQuality: String,
  val quality: String,
  val qualityLabel: String,
  val preview: Boolean,
  val status: String,
  val stage: String,
  val source: String,
  val downloaded: Long,
  val total: Long,
  val speed: Double,
  val path: String?,
  val fileName: String?,
  val url: String?,
  val error: String?,
  val verified: Double?,
  val metadataWritten: Boolean = false,
  val lyricFileName: String? = null,
  val lyricLines: Int = 0,
  val lyricUrl: String? = null,
  val messages: List<String>,
  val elapsed: Double,
) {
  val isNetease: Boolean get() = platform.equals("netease", ignoreCase = true)

  val isActive: Boolean
    get() = status in setOf("queued", "resolving", "downloading", "verifying")

  val canCancel: Boolean
    get() = status in setOf("queued", "resolving", "downloading")

  val canRetry: Boolean
    get() = status == "failed" || status == "cancelled"

  val progressRatio: Float?
    get() = when {
      total > 0 -> (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
      status == "done" -> 1f
      else -> null
    }

  fun resolvedCover(baseUrl: String): String? {
    val cleanBase = baseUrl.trimEnd('/')
    return when {
      !coverUrl.isNullOrBlank() && coverUrl.startsWith("/") -> "$cleanBase$coverUrl"
      !coverUrl.isNullOrBlank() -> coverUrl
      else -> null
    }
  }

  fun statusText(): String = when (status) {
    "queued" -> "等待中"
    "resolving" -> "解析中"
    "downloading" -> "下载中"
    "verifying" -> "校验中"
    "done" -> "已完成"
    "failed" -> "失败"
    "cancelled" -> "已取消"
    else -> status
  }
}

data class LibraryFile(
  val name: String,
  val title: String,
  val artist: String,
  val album: String = "",
  val year: Int? = null,
  val hasCover: Boolean = false,
  val hasTags: Boolean = false,
  val hasLyric: Boolean = false,
  val lyricName: String? = null,
  val lyricUrl: String? = null,
  val lyricDownloadUrl: String? = null,
  val ext: String,
  val size: Long,
  val modifiedMs: Long,
  val isPreview: Boolean,
  val url: String,
  val downloadUrl: String,
) {
  fun fullStreamUrl(baseUrl: String): String =
    if (url.startsWith("/")) "${baseUrl.trimEnd('/')}$url" else url
}

data class LibraryResponse(
  val outDir: String,
  val totalSize: Long,
  val files: List<LibraryFile>,
)

data class ResolveResult(
  val platform: String = "qq",
  val song: SongItem,
  val quality: String,
  val qualityLabel: String,
  val source: String,
  val preview: Boolean,
  val degraded: Boolean,
  val expectedSize: Long,
  val url: String,
  val fileName: String,
  val messages: List<String>,
)

data class LoginStatus(
  val running: Boolean = false,
  val success: Boolean = false,
  val kind: String? = null,
  val canceled: Boolean = false,
  val error: String? = null,
  val lines: List<String> = emptyList(),
  val qrUrl: String? = null,
) {
  fun fullQrUrl(baseUrl: String): String? =
    qrUrl?.let { if (it.startsWith("/")) "${baseUrl.trimEnd('/')}$it" else it }
}

fun formatBytes(bytes: Long): String {
  if (bytes < 1024L) return "$bytes B"
  val units = arrayOf("KB", "MB", "GB", "TB")
  var value = bytes.toDouble()
  var idx = -1
  while (value >= 1024.0 && idx < units.lastIndex) {
    value /= 1024.0
    idx++
  }
  return when {
    value >= 100.0 -> String.format("%.0f %s", value, units[idx])
    value >= 10.0 -> String.format("%.1f %s", value, units[idx])
    else -> String.format("%.2f %s", value, units[idx])
  }
}

fun formatDuration(ms: Long): String {
  if (ms <= 0L) return "0:00"
  val totalSec = ms / 1000L
  val min = totalSec / 60L
  val sec = totalSec % 60L
  return String.format("%d:%02d", min, sec)
}

fun formatSpeed(bytesPerSec: Double): String {
  if (bytesPerSec <= 1.0) return ""
  return "${formatBytes(bytesPerSec.toLong())}/s"
}

fun formatMillis(ms: Long): String {
  if (ms <= 0L) return "0:00"
  val sec = ms / 1000L
  val m = sec / 60L
  val s = sec % 60L
  return String.format("%d:%02d", m, s)
}
