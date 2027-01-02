package app.xenon.android.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import app.xenon.android.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.URLEncoder
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.roundToInt

class SupabaseClient(
    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .build()
) {
    val baseUrl: String = BuildConfig.SUPABASE_URL.trimEnd('/')
    val apiKey: String = BuildConfig.SUPABASE_PUBLISHABLE_KEY
    private val giphyKey: String = BuildConfig.GIPHY_API_KEY
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val usernameRegex = Regex("^[a-z0-9_.]{3,20}$")

    suspend fun signInOrCreateWithUsername(rawUsername: String, password: String): Result<AuthSession> =
        withContext(Dispatchers.IO) {
            runCatching {
                val displayName = rawUsername.trim().removePrefix("@").trim()
                val cleanUser = displayName.lowercase()
                require(usernameRegex.matches(cleanUser)) {
                    "Username must be 3–20 characters (letters, numbers, . or _)."
                }
                require(password.length >= 6) {
                    "Password must be at least 6 characters."
                }
                val syntheticEmail = "$cleanUser@xenon.app"

                // Step 1: Try signing in first
                val loginBody = JSONObject()
                    .put("email", syntheticEmail)
                    .put("password", password)
                    .toString()
                    .toRequestBody(jsonMedia)
                val loginReq = Request.Builder()
                    .url("$baseUrl/auth/v1/token?grant_type=password")
                    .addHeader("apikey", apiKey)
                    .addHeader("Content-Type", "application/json")
                    .post(loginBody)
                    .build()

                val loginFailureText: String
                http.newCall(loginReq).execute().use { resp ->
                    val text = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        return@runCatching parseAuthSession(JSONObject(text))
                    }
                    loginFailureText = text
                    val lower = text.lowercase()
                    val isCredsError = resp.code == 400 && (
                        lower.contains("invalid_credentials") ||
                            lower.contains("invalid login credentials")
                        )
                    if (!isCredsError) {
                        error(extractError(text))
                    }
                }

                // Step 2: Could be a brand-new username OR an existing username with a wrong password.
                // Attempt signup; Supabase rejects duplicates (wrong password) with user_already_exists or empty identities.
                val meta = JSONObject()
                    .put("username", cleanUser)
                    .put("full_name", displayName)
                val signupBody = JSONObject()
                    .put("email", syntheticEmail)
                    .put("password", password)
                    .put("data", meta)
                    .toString()
                    .toRequestBody(jsonMedia)
                val signupReq = Request.Builder()
                    .url("$baseUrl/auth/v1/signup")
                    .addHeader("apikey", apiKey)
                    .addHeader("Content-Type", "application/json")
                    .post(signupBody)
                    .build()

                http.newCall(signupReq).execute().use { resp ->
                    val text = resp.body?.string().orEmpty()
                    val lower = text.lowercase()
                    if (resp.isSuccessful) {
                        val json = JSONObject(text)
                        if (json.has("access_token") && !json.isNull("access_token")) {
                            return@runCatching parseAuthSession(json)
                        }
                        // When "Confirm email" is ON, Supabase returns an obfuscated user with empty identities for existing accounts.
                        val identities = json.optJSONArray("identities")
                            ?: json.optJSONObject("user")?.optJSONArray("identities")
                        if (identities != null && identities.length() == 0) {
                            error("Wrong password for @$cleanUser.")
                        }
                        error("Email confirmation is still enabled in Supabase. Turn off 'Confirm email' under Authentication → Sign In / Providers → Email.")
                    }
                    if (resp.code == 422 || lower.contains("already_exists") || lower.contains("already registered")) {
                        error("Wrong password for @$cleanUser.")
                    }
                    val errMsg = extractError(text).ifBlank { extractError(loginFailureText) }
                    error(errMsg)
                }
            }
        }

    suspend fun refreshSession(refreshToken: String): Result<AuthSession> = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject()
                .put("refresh_token", refreshToken)
                .toString()
                .toRequestBody(jsonMedia)
            val req = Request.Builder()
                .url("$baseUrl/auth/v1/token?grant_type=refresh_token")
                .addHeader("apikey", apiKey)
                .addHeader("Content-Type", "application/json")
                .post(body)
                .build()
            http.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Session expired (${resp.code})")
                parseAuthSession(JSONObject(text))
            }
        }
    }

    suspend fun signOut(accessToken: String) = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("$baseUrl/auth/v1/logout")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .post("".toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().close()
        }
    }

    suspend fun updateAuthCredentials(
        accessToken: String,
        newUsername: String?,
        newPassword: String?
    ): Result<String?> = withContext(Dispatchers.IO) {
        runCatching {
            val body = JSONObject()
            if (!newUsername.isNullOrBlank()) {
                val cleanUser = newUsername.trim().removePrefix("@").lowercase()
                require(usernameRegex.matches(cleanUser)) {
                    "Username must be 3–20 characters (letters, numbers, or _)."
                }
                body.put("email", "$cleanUser@xenon.app")
                body.put("data", JSONObject().put("username", cleanUser))
            }
            if (!newPassword.isNullOrBlank()) {
                require(newPassword.length >= 6) {
                    "Password must be at least 6 characters."
                }
                body.put("password", newPassword)
            }
            require(body.length() > 0) { "Enter a new username or password." }

            val req = Request.Builder()
                .url("$baseUrl/auth/v1/user")
                .addHeader("apikey", apiKey)
                .addHeader("Authorization", "Bearer $accessToken")
                .addHeader("Content-Type", "application/json")
                .put(body.toString().toRequestBody(jsonMedia))
                .build()

            http.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val lower = text.lowercase()
                    val emailBlocked = (resp.code == 400 && lower.contains("email") && lower.contains("invalid")) ||
                        resp.code == 429 || lower.contains("rate limit")
                    if (emailBlocked && body.has("email")) {
                        // Fallback for legacy invalid emails or Supabase free-tier email rate limits
                        body.remove("email")
                        if (body.length() > 0) {
                            val retryReq = Request.Builder()
                                .url("$baseUrl/auth/v1/user")
                                .addHeader("apikey", apiKey)
                                .addHeader("Authorization", "Bearer $accessToken")
                                .addHeader("Content-Type", "application/json")
                                .put(body.toString().toRequestBody(jsonMedia))
                                .build()
                            http.newCall(retryReq).execute().use { r2 ->
                                val t2 = r2.body?.string().orEmpty()
                                if (!r2.isSuccessful) {
                                    error("HTTP ${r2.code}: ${extractError(t2)}")
                                }
                                return@runCatching null
                            }
                        }
                        return@runCatching null
                    }
                    if (resp.code == 422 || lower.contains("already") || lower.contains("exists")) {
                        error("That username is already taken.")
                    }
                    error("HTTP ${resp.code}: ${extractError(text)}")
                }
                val json = try { JSONObject(text) } catch (_: Exception) { JSONObject() }
                // If Supabase queued an email change instead of applying immediately, warn clearly
                val newEmailPending = json.optString("new_email").takeIf { it.isNotBlank() && it != "null" }
                if (!newUsername.isNullOrBlank() && newEmailPending != null) {
                    "pending:$newEmailPending"
                } else {
                    json.optString("email").takeIf { it.isNotBlank() && it != "null" }
                }
            }
        }
    }

    private fun parseAuthSession(j: JSONObject): AuthSession {
        val access = j.getString("access_token")
        val refresh = j.getString("refresh_token")
        val expiresAt = if (j.has("expires_at")) {
            j.optLong("expires_at", 0L)
        } else {
            (System.currentTimeMillis() / 1000L) + j.optLong("expires_in", 3600L)
        }
        val user = j.optJSONObject("user") ?: JSONObject()
        val meta = user.optJSONObject("user_metadata") ?: JSONObject()
        val fullName = meta.optString("full_name").ifBlank { meta.optString("name") }.takeIf { it.isNotBlank() }
        val avatar = meta.optString("avatar_url").ifBlank { meta.optString("picture") }.takeIf { it.isNotBlank() }
        return AuthSession(
            accessToken = access,
            refreshToken = refresh,
            expiresAtEpochSec = expiresAt,
            userId = user.getString("id"),
            email = user.optString("email").takeIf { it.isNotBlank() },
            fullName = fullName,
            avatarUrl = avatar
        )
    }

    private fun authedRequest(url: String, token: String): Request.Builder =
        Request.Builder()
            .url(url)
            .addHeader("apikey", apiKey)
            .addHeader("Authorization", "Bearer $token")

    suspend fun getOrCreateProfile(session: AuthSession): Result<UserProfile> = withContext(Dispatchers.IO) {
        runCatching {
            val existing = fetchProfileById(session.accessToken, session.userId)
            if (existing != null) return@runCatching existing

            val displayName = session.fullName
                ?: session.email?.substringBefore("@")
                ?: "Xenon User"
            val baseUser = (session.email?.substringBefore("@") ?: displayName)
                .replace(Regex("[^a-zA-Z0-9_]"), "")
                .lowercase()
                .take(18)
                .ifBlank { "user" }
            val candidates = listOf(baseUser, "$baseUser${(100..998).random()}")
            var lastErr: Exception? = null
            for (uname in candidates) {
                try {
                    val payload = JSONObject().apply {
                        put("id", session.userId)
                        put("real_name", displayName)
                        put("username", uname)
                        if (session.avatarUrl != null) put("avatar_url", session.avatarUrl)
                    }
                    val req = authedRequest("$baseUrl/rest/v1/profiles", session.accessToken)
                        .addHeader("Content-Type", "application/json")
                        .addHeader("Prefer", "resolution=merge-duplicates,return=representation")
                        .post(payload.toString().toRequestBody(jsonMedia))
                        .build()
                    http.newCall(req).execute().use { resp ->
                        val text = resp.body?.string().orEmpty()
                        if (resp.isSuccessful) {
                            val arr = JSONArray(text)
                            if (arr.length() > 0) return@runCatching UserProfile.fromJson(arr.getJSONObject(0))
                        } else {
                            lastErr = IllegalStateException(extractError(text))
                        }
                    }
                } catch (e: Exception) {
                    lastErr = e
                }
            }
            throw (lastErr ?: IllegalStateException("Could not create Xenon profile"))
        }
    }

    suspend fun fetchProfileById(token: String, id: String): UserProfile? = withContext(Dispatchers.IO) {
        val encId = URLEncoder.encode(id, "UTF-8")
        val req = authedRequest("$baseUrl/rest/v1/profiles?select=*&id=eq.$encId&limit=1", token)
            .get()
            .build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@withContext null
            val arr = JSONArray(resp.body?.string().orEmpty())
            if (arr.length() == 0) null else UserProfile.fromJson(arr.getJSONObject(0))
        }
    }

    suspend fun fetchAllProfiles(token: String): Result<List<UserProfile>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authedRequest("$baseUrl/rest/v1/profiles?select=*", token).get().build()
            http.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Failed loading profiles: ${extractError(text)}")
                val arr = JSONArray(text)
                List(arr.length()) { UserProfile.fromJson(arr.getJSONObject(it)) }
            }
        }
    }

    suspend fun updateProfile(token: String, userId: String, updates: JSONObject): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val encId = URLEncoder.encode(userId, "UTF-8")
            val req = authedRequest("$baseUrl/rest/v1/profiles?id=eq.$encId", token)
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "return=minimal")
                .patch(updates.toString().toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Profile update failed: ${extractError(resp.body?.string().orEmpty())}")
            }
        }
    }

    suspend fun fetchRecentMessages(token: String): Result<List<MessageItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val select = URLEncoder.encode("*,profiles(real_name,username,avatar_url,is_admin,bio)", "UTF-8")
            val url = "$baseUrl/rest/v1/messages?select=$select&order=created_at.desc&limit=500"
            val req = authedRequest(url, token).get().build()
            http.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: ${extractError(text)}")
                val arr = JSONArray(text)
                List(arr.length()) { MessageItem.fromJson(arr.getJSONObject(it)) }.reversed()
            }
        }
    }

    suspend fun fetchRecentMessagesFallback(token: String): Result<List<MessageItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$baseUrl/rest/v1/messages?select=*&order=created_at.desc&limit=500"
            val req = authedRequest(url, token).get().build()
            http.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}: ${extractError(text)}")
                val arr = JSONArray(text)
                List(arr.length()) { MessageItem.fromJson(arr.getJSONObject(it)) }.reversed()
            }
        }
    }

    suspend fun insertMessage(
        token: String,
        senderId: String,
        receiverId: String?,
        content: String,
        replyToId: String? = null,
        mediaUrl: String? = null,
        mediaType: String? = null
    ): Result<MessageItem?> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("sender_id", senderId)
                put("receiver_id", receiverId ?: JSONObject.NULL)
                put("content", content)
                if (replyToId != null) put("reply_to_id", replyToId)
                if (mediaUrl != null) put("media_url", mediaUrl)
                if (mediaType != null) put("media_type", mediaType)
            }
            val select = URLEncoder.encode("*,profiles(real_name,username,avatar_url,is_admin,bio)", "UTF-8")
            val req = authedRequest("$baseUrl/rest/v1/messages?select=$select", token)
                .addHeader("Content-Type", "application/json")
                .addHeader("Prefer", "return=representation")
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Send failed: ${extractError(text)}")
                val arr = JSONArray(text)
                if (arr.length() > 0) MessageItem.fromJson(arr.getJSONObject(0)) else null
            }
        }
    }

    suspend fun updateMessageContent(token: String, messageId: String, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val encId = URLEncoder.encode(messageId, "UTF-8")
            val payload = JSONObject().put("content", content)
            val req = authedRequest("$baseUrl/rest/v1/messages?id=eq.$encId", token)
                .addHeader("Content-Type", "application/json")
                .patch(payload.toString().toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Edit failed: ${extractError(resp.body?.string().orEmpty())}")
            }
        }
    }

    suspend fun updateMessageReactions(
        token: String,
        messageId: String,
        reactions: Map<String, List<String>>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val encId = URLEncoder.encode(messageId, "UTF-8")
            val rJson = JSONObject()
            reactions.forEach { (k, ids) ->
                if (ids.isNotEmpty()) rJson.put(k, JSONArray(ids))
            }
            val payload = JSONObject().put("reactions", rJson)
            val req = authedRequest("$baseUrl/rest/v1/messages?id=eq.$encId", token)
                .addHeader("Content-Type", "application/json")
                .patch(payload.toString().toRequestBody(jsonMedia))
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Reaction update failed: ${extractError(resp.body?.string().orEmpty())}")
            }
        }
    }

    suspend fun deleteMessage(token: String, messageId: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val encId = URLEncoder.encode(messageId, "UTF-8")
            val req = authedRequest("$baseUrl/rest/v1/messages?id=eq.$encId", token)
                .delete()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Delete failed: ${extractError(resp.body?.string().orEmpty())}")
            }
        }
    }

    suspend fun uploadAttachment(
        token: String,
        objectPath: String,
        bytes: ByteArray,
        mimeType: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val safePath = objectPath.split("/").joinToString("/") { URLEncoder.encode(it, "UTF-8") }
            val cleanMime = mimeType.ifBlank { "application/octet-stream" }
            val req = authedRequest("$baseUrl/storage/v1/object/attachments/$safePath", token)
                .addHeader("x-upsert", "true")
                .addHeader("cache-control", "3600")
                .post(bytes.toRequestBody(cleanMime.toMediaType()))
                .build()
            http.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Upload failed (${resp.code}): ${extractError(text)}")
                "$baseUrl/storage/v1/object/public/attachments/$objectPath"
            }
        }
    }

    suspend fun uploadAttachmentFile(
        token: String,
        objectPath: String,
        file: java.io.File,
        mimeType: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (!file.exists() || file.length() <= 0L) error("Selected file is empty or unreadable")
            val cleanMime = mimeType.ifBlank { "application/octet-stream" }
            val safePath = objectPath.split("/").joinToString("/") { URLEncoder.encode(it, "UTF-8") }
            val fileBody = object : okhttp3.RequestBody() {
                override fun contentType() = cleanMime.toMediaType()
                override fun contentLength(): Long = file.length()
                override fun writeTo(sink: okio.BufferedSink) {
                    java.io.FileInputStream(file).use { input ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            sink.write(buffer, 0, read)
                        }
                    }
                }
            }
            val req = authedRequest("$baseUrl/storage/v1/object/attachments/$safePath", token)
                .addHeader("x-upsert", "true")
                .addHeader("cache-control", "3600")
                .post(fileBody)
                .build()
            http.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Upload failed (${resp.code}): ${extractError(text)}")
                "$baseUrl/storage/v1/object/public/attachments/$objectPath"
            }
        }
    }

    /**
     * Copies a content:// URI into a temporary local file in a single stream pass
     * so low-RAM devices (e.g. Android 7–9) never hit double-open URI failures or
     * unknown-length chunked transfer rejections from Supabase Storage.
     */
    fun copyUriToTempFile(
        cacheDir: java.io.File,
        contentResolver: android.content.ContentResolver,
        uri: Uri,
        ext: String
    ): java.io.File {
        val dir = java.io.File(cacheDir, "uploads").apply { mkdirs() }
        val tmp = java.io.File(dir, "tmp_${System.currentTimeMillis()}_${(1000..9999).random()}.$ext")
        val input = contentResolver.openInputStream(uri)
            ?: error("Could not read selected file")
        input.use { src ->
            java.io.FileOutputStream(tmp).use { dst ->
                val buffer = ByteArray(16 * 1024)
                var total = 0L
                while (true) {
                    val read = src.read(buffer)
                    if (read <= 0) break
                    dst.write(buffer, 0, read)
                    total += read
                    if (total > 104_857_600L) {
                        tmp.delete()
                        error("File exceeds 100 MB limit")
                    }
                }
                dst.flush()
            }
        }
        if (tmp.length() <= 0L) {
            tmp.delete()
            error("Selected file is empty")
        }
        return tmp
    }

    fun compressImageFile(
        file: java.io.File,
        maxDim: Int,
        quality: Int,
        preferRgb565: Boolean
    ): ByteArray? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (max(bounds.outWidth / sample, bounds.outHeight / sample) > maxDim * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = if (preferRgb565) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
            }
            var decoded = BitmapFactory.decodeFile(file.absolutePath, opts)
            if (decoded == null && preferRgb565) {
                // Fallback to ARGB_8888 if RGB_565 fails on an unusual PNG/WebP/HEIC
                opts.inPreferredConfig = Bitmap.Config.ARGB_8888
                decoded = BitmapFactory.decodeFile(file.absolutePath, opts)
            }
            if (decoded == null) return null

            val largest = max(decoded.width, decoded.height)
            val scaled = if (largest > maxDim) {
                val scale = maxDim.toFloat() / largest
                Bitmap.createScaledBitmap(
                    decoded,
                    max(1, (decoded.width * scale).roundToInt()),
                    max(1, (decoded.height * scale).roundToInt()),
                    true
                )
            } else {
                decoded
            }
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
            if (scaled !== decoded) scaled.recycle()
            decoded.recycle()
            out.toByteArray().takeIf { it.isNotEmpty() }
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun fetchGifs(query: String): List<GiphyItem> = withContext(Dispatchers.IO) {
        if (giphyKey.isBlank()) return@withContext emptyList()
        runCatching {
            val url = if (query.isBlank()) {
                "https://api.giphy.com/v1/gifs/trending?api_key=$giphyKey&limit=24"
            } else {
                "https://api.giphy.com/v1/gifs/search?api_key=$giphyKey&q=${URLEncoder.encode(query, "UTF-8")}&limit=24"
            }
            val req = Request.Builder().url(url).get().build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use emptyList()
                val data = JSONObject(resp.body?.string().orEmpty()).optJSONArray("data") ?: return@use emptyList()
                buildList {
                    for (i in 0 until data.length()) {
                        val item = data.getJSONObject(i)
                        val imgs = item.optJSONObject("images") ?: continue
                        val small = imgs.optJSONObject("fixed_height_small")?.optString("url").orEmpty()
                        val full = imgs.optJSONObject("fixed_height")?.optString("url").orEmpty()
                        if (full.isNotBlank()) {
                            add(GiphyItem(item.optString("id"), small.ifBlank { full }, full))
                        }
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun extractError(body: String): String = try {
        val j = JSONObject(body)
        j.optString("msg").ifBlank {
            j.optString("message").ifBlank {
                j.optString("error_description").ifBlank {
                    j.optString("error").ifBlank { body.take(140) }
                }
            }
        }
    } catch (_: Exception) {
        body.take(140).ifBlank { "Unknown error" }
    }
}
