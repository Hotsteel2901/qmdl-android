package com.qmdl.android.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.io.InputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class QmdlApiClient(
  val http: OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(12, TimeUnit.SECONDS)
    .readTimeout(45, TimeUnit.SECONDS)
    .writeTimeout(20, TimeUnit.SECONDS)
    .build(),
) {
  private val jsonType = "application/json; charset=utf-8".toMediaType()

  suspend fun health(baseUrl: String): HealthInfo = withContext(Dispatchers.IO) {
    val root = getJson("$baseUrl/api/health")
    val statsObj = root.optJSONObject("stats")
    HealthInfo(
      version = root.optString("version", ""),
      apiVersion = root.optInt("api_version", 1),
      anon = root.optBoolean("anon", false),
      loginAvailable = root.optBoolean("login_available", true),
      loginBlockedReason = root.optNullableString("login_blocked_reason"),
      neteaseLoginAvailable = root.optBoolean("netease_login_available", true),
      neteaseLoginBlockedReason = root.optNullableString("netease_login_blocked_reason"),
      auth = parseQqAuth(root.optJSONObject("auth")),
      neteaseAuth = parseNeteaseAuth(root.optJSONObject("netease_auth")),
      defaultSource = root.optString("default_source", "qq"),
      outDir = root.optString("out_dir", ""),
      bridge = root.optNullableString("bridge"),
      defaultQuality = root.optString("default_quality", "320"),
      mirror = root.optString("mirror", "auto"),
      verify = root.optBoolean("verify", true),
      metadata = root.optBoolean("metadata", true),
      lyrics = root.optBoolean("lyrics", true),
      libraryCount = statsObj?.optInt("library", 0) ?: 0,
    )
  }

  suspend fun verifyAuth(
    baseUrl: String,
    platform: String = "all",
  ): Pair<AuthInfo, NeteaseAuthInfo> = withContext(Dispatchers.IO) {
    val root = postJson("$baseUrl/api/auth/verify", JSONObject().put("platform", platform))
    parseQqAuth(root.optJSONObject("auth")) to parseNeteaseAuth(root.optJSONObject("netease_auth"))
  }

  suspend fun search(
    baseUrl: String,
    query: String,
    source: String = "qq",
    limit: Int = 25,
    page: Int = 1,
  ): SearchResponse = withContext(Dispatchers.IO) {
    val q = URLEncoder.encode(query, "UTF-8")
    val s = URLEncoder.encode(source, "UTF-8")
    val root = getJson("$baseUrl/api/search?q=$q&limit=$limit&page=$page&source=$s")
    val arr = root.optJSONArray("songs") ?: JSONArray()
    val songs = buildList {
      for (i in 0 until arr.length()) {
        add(parseSong(arr.getJSONObject(i)))
      }
    }
    SearchResponse(
      platform = root.optString("platform", source),
      songs = songs,
      page = root.optInt("page", page),
      limit = root.optInt("limit", limit),
      hasMore = root.optBoolean("has_more", songs.size >= limit),
    )
  }

  suspend fun resolveStream(
    baseUrl: String,
    mid: String,
    platform: String = "qq",
    quality: String,
    preview: Boolean,
    noPreview: Boolean,
    mirror: String,
  ): ResolveResult = withContext(Dispatchers.IO) {
    val body = JSONObject().apply {
      put("platform", platform)
      put("mid", mid)
      put("quality", quality)
      put("preview", preview)
      put("no_preview", noPreview)
      put("mirror", mirror)
    }
    val root = postJson("$baseUrl/api/resolve", body)
    ResolveResult(
      platform = root.optString("platform", platform),
      song = parseSong(root.getJSONObject("song")),
      quality = root.optString("quality", quality),
      qualityLabel = root.optString("quality_label", quality),
      source = root.optString("source", ""),
      preview = root.optBoolean("preview", false),
      degraded = root.optBoolean("degraded", false),
      expectedSize = root.optLong("expected_size", 0L),
      url = root.optString("url", ""),
      fileName = root.optString("file_name", ""),
      messages = root.optJSONArray("messages").toStringList(),
    )
  }

  suspend fun songLyric(
    baseUrl: String,
    mid: String,
    platform: String = "qq",
  ): LyricData = withContext(Dispatchers.IO) {
    val encoded = URLEncoder.encode(mid, "UTF-8")
    val src = URLEncoder.encode(platform, "UTF-8")
    parseLyric(getJson("$baseUrl/api/song/$encoded/lyric?source=$src"))
  }

  suspend fun saveRemoteLyric(
    baseUrl: String,
    mid: String,
    platform: String = "qq",
    name: String,
  ): SavedLyricResult = withContext(Dispatchers.IO) {
    val body = JSONObject().apply {
      put("mid", mid)
      put("platform", platform)
      put("name", name)
    }
    val root = postJson("$baseUrl/api/lyric/save", body)
    SavedLyricResult(
      fileName = root.optString("file_name", "$name.lrc"),
      path = root.optString("path", ""),
      lineCount = root.optInt("line_count", 0),
      hasTrans = root.optBoolean("has_trans", false),
    )
  }

  suspend fun jobLyric(baseUrl: String, jobId: Long): LyricData = withContext(Dispatchers.IO) {
    parseLyric(getJson("$baseUrl/api/jobs/$jobId/lyric?format=json"))
  }

  suspend fun libraryLyric(baseUrl: String, fileName: String): LyricData = withContext(Dispatchers.IO) {
    val encoded = URLEncoder.encode(fileName, "UTF-8")
    parseLyric(getJson("$baseUrl/api/library/lyric?name=$encoded&format=json"))
  }

  suspend fun jobs(baseUrl: String): List<JobItem> = withContext(Dispatchers.IO) {
    val root = getJson("$baseUrl/api/jobs")
    val arr = root.optJSONArray("jobs") ?: JSONArray()
    buildList {
      for (i in 0 until arr.length()) {
        add(parseJob(arr.getJSONObject(i)))
      }
    }.sortedByDescending { it.id }
  }

  suspend fun enqueue(
    baseUrl: String,
    songs: List<SongItem>,
    quality: String,
    preview: Boolean,
    noPreview: Boolean,
    mirror: String,
    verify: Boolean,
    metadata: Boolean = true,
    lyrics: Boolean = true,
  ): List<Long> = withContext(Dispatchers.IO) {
    val songsArr = JSONArray()
    songs.forEach { s ->
      songsArr.put(
        JSONObject().apply {
          put("platform", s.platform)
          put("mid", s.mid)
          put("name", s.name)
          put("artist", s.artist)
          put("album_mid", s.albumMid)
          if (!s.coverUrl.isNullOrBlank()) put("cover_url", s.coverUrl)
        },
      )
    }
    val body = JSONObject().apply {
      put("songs", songsArr)
      put("quality", quality)
      put("preview", preview)
      put("no_preview", noPreview)
      put("mirror", mirror)
      put("verify", verify)
      put("metadata", metadata)
      put("lyrics", lyrics)
    }
    val root = postJson("$baseUrl/api/jobs", body)
    val ids = root.optJSONArray("ids") ?: JSONArray()
    buildList {
      for (i in 0 until ids.length()) add(ids.getLong(i))
    }
  }

  suspend fun enqueueRaw(
    baseUrl: String,
    midOrUrl: String,
    platform: String = "auto",
    quality: String,
    preview: Boolean,
    noPreview: Boolean,
    mirror: String,
    verify: Boolean,
    metadata: Boolean = true,
    lyrics: Boolean = true,
  ): List<Long> = withContext(Dispatchers.IO) {
    val body = JSONObject().apply {
      put("platform", platform)
      put("songs", JSONArray().put(midOrUrl))
      put("quality", quality)
      put("preview", preview)
      put("no_preview", noPreview)
      put("mirror", mirror)
      put("verify", verify)
      put("metadata", metadata)
      put("lyrics", lyrics)
    }
    val root = postJson("$baseUrl/api/jobs", body)
    val ids = root.optJSONArray("ids") ?: JSONArray()
    buildList {
      for (i in 0 until ids.length()) add(ids.getLong(i))
    }
  }

  suspend fun cancelJob(baseUrl: String, id: Long) = withContext(Dispatchers.IO) {
    postJson("$baseUrl/api/jobs/$id/cancel", JSONObject())
  }

  suspend fun retryJob(baseUrl: String, id: Long): Long = withContext(Dispatchers.IO) {
    postJson("$baseUrl/api/jobs/$id/retry", JSONObject()).optLong("id", 0L)
  }

  suspend fun deleteJob(baseUrl: String, id: Long) = withContext(Dispatchers.IO) {
    postJson("$baseUrl/api/jobs/$id/delete", JSONObject())
  }

  suspend fun clearFinishedJobs(baseUrl: String): Int = withContext(Dispatchers.IO) {
    postJson("$baseUrl/api/jobs/clear", JSONObject()).optInt("removed", 0)
  }

  suspend fun library(baseUrl: String): LibraryResponse = withContext(Dispatchers.IO) {
    val root = getJson("$baseUrl/api/library")
    val arr = root.optJSONArray("files") ?: JSONArray()
    val files = buildList {
      for (i in 0 until arr.length()) {
        val o = arr.getJSONObject(i)
        add(
          LibraryFile(
            name = o.optString("name", ""),
            title = o.optString("title", ""),
            artist = o.optString("artist", ""),
            album = o.optString("album", ""),
            year = if (o.isNull("year")) null else o.optInt("year").takeIf { it > 0 },
            hasCover = o.optBoolean("has_cover", false),
            hasTags = o.optBoolean("has_tags", false),
            hasLyric = o.optBoolean("has_lyric", false),
            lyricName = o.optNullableString("lyric_name"),
            lyricUrl = o.optNullableString("lyric_url"),
            lyricDownloadUrl = o.optNullableString("lyric_download_url"),
            ext = o.optString("ext", ""),
            size = o.optLong("size", 0L),
            modifiedMs = o.optLong("modified_ms", 0L),
            isPreview = o.optBoolean("is_preview", false),
            url = o.optString("url", ""),
            downloadUrl = o.optString("download_url", ""),
          ),
        )
      }
    }
    LibraryResponse(
      outDir = root.optString("out_dir", ""),
      totalSize = root.optLong("total_size", 0L),
      files = files,
    )
  }

  suspend fun deleteLibraryFile(baseUrl: String, name: String) = withContext(Dispatchers.IO) {
    postJson("$baseUrl/api/library/delete", JSONObject().put("name", name))
  }

  suspend fun updateConfig(
    baseUrl: String,
    outDir: String? = null,
    defaultSource: String? = null,
    defaultQuality: String? = null,
    mirror: String? = null,
    verify: Boolean? = null,
    metadata: Boolean? = null,
    lyrics: Boolean? = null,
    bridge: String? = null,
    updateBridge: Boolean = false,
  ) = withContext(Dispatchers.IO) {
    val body = JSONObject().apply {
      if (outDir != null) put("out_dir", outDir)
      if (defaultSource != null) put("default_source", defaultSource)
      if (defaultQuality != null) put("default_quality", defaultQuality)
      if (mirror != null) put("mirror", mirror)
      if (verify != null) put("verify", verify)
      if (metadata != null) put("metadata", metadata)
      if (lyrics != null) put("lyrics", lyrics)
      if (updateBridge) {
        if (bridge.isNullOrBlank()) put("bridge", JSONObject.NULL)
        else put("bridge", bridge.trim())
      }
    }
    postJson("$baseUrl/api/config", body)
  }

  suspend fun saveCookie(
    baseUrl: String,
    cookie: String,
    platform: String = "qq",
  ): Pair<AuthInfo, NeteaseAuthInfo> = withContext(Dispatchers.IO) {
    val body = JSONObject().apply {
      put("platform", platform)
      put("cookie", cookie)
    }
    val root = postJson("$baseUrl/api/auth/cookie", body)
    parseQqAuth(root.optJSONObject("auth")) to parseNeteaseAuth(root.optJSONObject("netease_auth"))
  }

  suspend fun logout(baseUrl: String, platform: String = "qq") = withContext(Dispatchers.IO) {
    postJson("$baseUrl/api/auth/logout", JSONObject().put("platform", platform))
  }

  suspend fun startLogin(baseUrl: String, kind: String) = withContext(Dispatchers.IO) {
    postJson("$baseUrl/api/login/start", JSONObject().put("kind", kind))
  }

  suspend fun cancelLogin(baseUrl: String) = withContext(Dispatchers.IO) {
    postJson("$baseUrl/api/login/cancel", JSONObject())
  }

  suspend fun loginStatus(baseUrl: String): LoginStatus = withContext(Dispatchers.IO) {
    val root = getJson("$baseUrl/api/login/status")
    val qr = root.optJSONObject("qr")
    LoginStatus(
      running = root.optBoolean("running", false),
      success = root.optBoolean("success", false),
      kind = root.optNullableString("kind"),
      canceled = root.optBoolean("canceled", false),
      error = root.optNullableString("error"),
      lines = root.optJSONArray("lines").toStringList(),
      qrUrl = qr?.optNullableString("url"),
    )
  }

  suspend fun downloadBytes(url: String): ByteArray = withContext(Dispatchers.IO) {
    val req = Request.Builder().url(url).get().build()
    http.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
      resp.body?.bytes() ?: throw IOException("空响应")
    }
  }

  suspend fun <T> streamTo(url: String, consumer: suspend (InputStream) -> T): T = withContext(Dispatchers.IO) {
    val req = Request.Builder().url(url).get().build()
    http.newCall(req).execute().use { resp ->
      if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
      val body = resp.body ?: throw IOException("空响应")
      body.byteStream().use { input ->
        consumer(input)
      }
    }
  }

  private fun getJson(url: String): JSONObject {
    val req = Request.Builder().url(url).get().build()
    return executeJson(req)
  }

  private fun postJson(url: String, body: JSONObject): JSONObject {
    val req = Request.Builder()
      .url(url)
      .post(body.toString().toRequestBody(jsonType))
      .build()
    return executeJson(req)
  }

  private fun executeJson(req: Request): JSONObject {
    http.newCall(req).execute().use { resp ->
      val text = resp.body?.string().orEmpty()
      val obj = try {
        JSONObject(text)
      } catch (_: Exception) {
        if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
        throw IOException("服务端返回非 JSON 数据")
      }
      if (!resp.isSuccessful || !obj.optBoolean("ok", true)) {
        val msg = obj.optString("error").ifBlank { "HTTP ${resp.code}" }
        throw IOException(msg)
      }
      return obj
    }
  }

  companion object {
    internal fun parseQqAuth(o: JSONObject?): AuthInfo = AuthInfo(
      loggedIn = o?.optBoolean("logged_in", false) ?: false,
      uin = o?.optString("uin", "") ?: "",
      source = o?.optString("source", "匿名") ?: "匿名",
      verifyStatus = o?.optString("verify_status", "anonymous") ?: "anonymous",
      nick = o?.optString("nick", "") ?: "",
      vipType = o?.optInt("vip_type", 0) ?: 0,
      vipLabel = o?.optString("vip_label", "") ?: "",
      verifyMessage = o?.optString("verify_message", "") ?: "",
      error = o?.optNullableString("error"),
    )

    internal fun parseNeteaseAuth(o: JSONObject?): NeteaseAuthInfo = NeteaseAuthInfo(
      loggedIn = o?.optBoolean("logged_in", false) ?: false,
      source = o?.optString("source", "匿名") ?: "匿名",
      verifyStatus = o?.optString("verify_status", "anonymous") ?: "anonymous",
      uid = o?.optLong("uid", 0L) ?: 0L,
      nickname = o?.optString("nickname", "") ?: "",
      vipType = o?.optInt("vip_type", 0) ?: 0,
      vipLabel = o?.optString("vip_label", "") ?: "",
      verifyMessage = o?.optString("verify_message", "") ?: "",
      error = o?.optNullableString("error"),
    )

    internal fun parseSong(o: JSONObject): SongItem = SongItem(
      platform = o.optString("platform", "qq"),
      mid = o.optString("songmid", o.optString("mid", "")),
      mediaMid = o.optString("media_mid", ""),
      name = o.optString("name", ""),
      subtitle = o.optString("subtitle", ""),
      artist = o.optString("artist", ""),
      album = o.optString("album", ""),
      albumMid = o.optString("album_mid", ""),
      releaseDate = o.optString("release_date", ""),
      year = if (o.isNull("year")) null else o.optInt("year").takeIf { it > 0 },
      trackNumber = if (o.isNull("track_number")) null else o.optInt("track_number").takeIf { it > 0 },
      discNumber = if (o.isNull("disc_number")) null else o.optInt("disc_number").takeIf { it > 0 },
      coverUrl = o.optNullableString("cover_url"),
      remoteCoverUrl = o.optNullableString("remote_cover_url"),
      duration = o.optLong("duration", 0L),
      durationText = o.optString("duration_text", "00:00"),
      size128 = o.optLong("size_128", 0L),
      size320 = o.optLong("size_320", 0L),
      sizeFlac = o.optLong("size_flac", 0L),
      qualityFlags = o.optString("quality_flags", "-"),
      fee = o.optInt("fee", 0),
      playable = o.optBoolean("playable", true),
      maxLevel = o.optString("max_level", ""),
    )

    internal fun parseJob(o: JSONObject): JobItem = JobItem(
      id = o.optLong("id", 0L),
      platform = o.optString("platform", "qq"),
      mid = o.optString("mid", ""),
      name = o.optString("name", ""),
      artist = o.optString("artist", ""),
      albumMid = o.optString("album_mid", ""),
      coverUrl = o.optNullableString("cover_url"),
      requestedQuality = o.optString("requested_quality", "320"),
      quality = o.optString("quality", "320"),
      qualityLabel = o.optString("quality_label", "320k MP3"),
      preview = o.optBoolean("preview", false),
      status = o.optString("status", "queued"),
      stage = o.optString("stage", ""),
      source = o.optString("source", ""),
      downloaded = o.optLong("downloaded", 0L),
      total = o.optLong("total", 0L),
      speed = o.optDouble("speed", 0.0),
      path = o.optNullableString("path"),
      fileName = o.optNullableString("file_name"),
      url = o.optNullableString("url"),
      error = o.optNullableString("error"),
      verified = if (o.isNull("verified")) null else o.optDouble("verified"),
      metadataWritten = o.optBoolean("metadata_written", false),
      lyricFileName = o.optNullableString("lyric_file_name"),
      lyricLines = o.optInt("lyric_lines", 0),
      lyricUrl = o.optNullableString("lyric_url"),
      messages = o.optJSONArray("messages").toStringList(),
      elapsed = o.optDouble("elapsed", 0.0),
    )

    internal fun parseLyric(o: JSONObject): LyricData {
      val arr = o.optJSONArray("lines") ?: JSONArray()
      val lines = buildList(arr.length()) {
        for (i in 0 until arr.length()) {
          val lo = arr.getJSONObject(i)
          add(
            LyricLine(
              timeMs = lo.optLong("time_ms", 0L),
              time = lo.optString("time", ""),
              text = lo.optString("text", ""),
              trans = lo.optNullableString("trans"),
            ),
          )
        }
      }
      return LyricData(
        mid = o.optString("mid", ""),
        platform = o.optString("platform", "qq"),
        hasLyric = o.optBoolean("has_lyric", lines.isNotEmpty()),
        hasTrans = o.optBoolean("has_trans", lines.any { !it.trans.isNullOrBlank() }),
        lineCount = o.optInt("line_count", lines.size),
        lrc = o.optString("lrc", ""),
        lines = lines,
      )
    }
  }
}

private fun JSONObject.optNullableString(key: String): String? =
  if (isNull(key)) null else optString(key).takeIf { it.isNotEmpty() }

private fun JSONArray?.toStringList(): List<String> {
  if (this == null) return emptyList()
  return buildList {
    for (i in 0 until length()) {
      add(optString(i))
    }
  }
}
