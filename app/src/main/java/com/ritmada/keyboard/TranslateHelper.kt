package com.ritmada.keyboard

import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

object TranslateHelper {

    private const val ENDPOINT = "https://api.groq.com/openai/v1/chat/completions"
    private const val MODEL = "openai/gpt-oss-120b"
    private val JSON = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    fun translate(text: String, target: String, callback: (String?, String?) -> Unit) {
        if (text.isBlank()) {
            callback(null, "Nothing to translate")
            return
        }
        val key = BuildConfig.GROQ_KEY
        if (key.isBlank()) {
            callback(null, "Translation unavailable: GROQ_KEY is not configured.")
            return
        }

        val systemPrompt = "Translate into $target. Hinglish is Hindi written in Latin script — " +
            "translate the meaning naturally. If already in $target, translate to English. " +
            "Output ONLY the translation, no quotes, no explanation."

        val payload = try {
            JSONObject()
                .put("model", MODEL)
                .put("temperature", 0.2)
                .put("max_tokens", 512)
                .put(
                    "messages",
                    JSONArray()
                        .put(JSONObject().put("role", "system").put("content", systemPrompt))
                        .put(JSONObject().put("role", "user").put("content", text))
                )
                .toString()
        } catch (e: Exception) {
            callback(null, "Translation failed")
            return
        }

        val request = try {
            Request.Builder()
                .url(ENDPOINT)
                .header("Authorization", "Bearer $key")
                .post(payload.toRequestBody(JSON))
                .build()
        } catch (e: Exception) {
            callback(null, "Translation failed")
            return
        }

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                callback(null, "Translation failed. Check your connection.")
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    if (!resp.isSuccessful) {
                        callback(null, "Translation failed (${resp.code})")
                        return
                    }
                    val body = resp.body?.string()
                    if (body.isNullOrEmpty()) {
                        callback(null, "Empty translation response")
                        return
                    }
                    val out = try {
                        JSONObject(body)
                            .optJSONArray("choices")
                            ?.optJSONObject(0)
                            ?.optJSONObject("message")
                            ?.optString("content")
                            ?.trim()
                    } catch (e: Exception) {
                        null
                    }
                    if (out.isNullOrEmpty()) {
                        callback(null, "Translation failed")
                    } else {
                        callback(out, null)
                    }
                }
            }
        })
    }
}
