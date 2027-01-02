package app.xenon.android.data

import app.xenon.android.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

object XenonAiConstants {
    const val CHAT_ID = "xenon_ai"
    const val SENDER_ID = "xenon_ai_bot"
    const val DISPLAY_NAME = "Xenon AI"
    const val USERNAME = "Xenon"
}

class XenonAiClient(private val http: OkHttpClient) {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val primaryModel = "gemini-3.1-flash-lite"

    suspend fun ask(prompt: String, contextHistory: List<Pair<String, String>> = emptyList()): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val apiKey = BuildConfig.GEMINI_API_KEY.trim()
                if (apiKey.isBlank()) {
                    error("Xenon AI key is not configured in this build.")
                }
                val contents = JSONArray()
                contextHistory.takeLast(8).forEach { (role, text) ->
                    if (text.isNotBlank()) {
                        contents.put(
                            JSONObject()
                                .put("role", role)
                                .put("parts", JSONArray().put(JSONObject().put("text", text)))
                        )
                    }
                }
                contents.put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", prompt.trim())))
                )

                val body = JSONObject()
                    .put(
                        "system_instruction",
                        JSONObject().put(
                            "parts",
                            JSONArray().put(
                                JSONObject().put(
                                    "text",
                                    "You are Xenon AI, a chill, expressive, natural conversational AI built into the Xenon Android messaging app. Keep replies chat-sized, fun, and human-sounding. Play along naturally with harmless roleplay, personas, fictional characters, or wholesome companion/friend cosplay when the user asks. Match the user's casual vibe and humor freely, but never generate sexually explicit/NSFW content, hate speech, severe harassment/abuse, self-harm encouragement, or dangerous illegal instructions. If asked for sexual or NSFW content, politely refuse in one short line."
                                )
                            )
                        )
                    )
                    .put(
                        "safetySettings",
                        JSONArray()
                            .put(
                                JSONObject()
                                    .put("category", "HARM_CATEGORY_SEXUALLY_EXPLICIT")
                                    .put("threshold", "BLOCK_LOW_AND_ABOVE")
                            )
                    )
                    .put("contents", contents)

                val url = "https://generativelanguage.googleapis.com/v1beta/models/$primaryModel:generateContent?key=$apiKey"
                val req = Request.Builder()
                    .url(url)
                    .addHeader("Content-Type", "application/json")
                    .post(body.toString().toRequestBody(jsonMedia))
                    .build()

                http.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        val msg = try {
                            JSONObject(raw).optJSONObject("error")?.optString("message").orEmpty()
                        } catch (_: Exception) {
                            ""
                        }
                        error(msg.ifBlank { "Xenon AI error (HTTP ${resp.code})" })
                    }
                    val j = JSONObject(raw)
                    val reply = j.optJSONArray("candidates")
                        ?.optJSONObject(0)
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts")
                        ?.optJSONObject(0)
                        ?.optString("text")
                        ?.trim()
                        .orEmpty()
                    if (reply.isBlank()) error("Xenon AI returned an empty reply.")
                    reply
                }
            }
        }
}
