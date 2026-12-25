package com.ritmada.translatorime

import android.util.Log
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

object TranslatorApi {

    private const val TAG = "TranslatorApi"
    private const val ENDPOINT = "https://api.groq.com/openai/v1/chat/completions"
    private const val MODEL = "openai/gpt-oss-120b"
    private val JSON = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    fun translate(text: String, target: String, callback: (String?) -> Unit) {
        val key = BuildConfig.GROQ_KEY
        if (key.isBlank()) {
            Log.w(TAG, "GROQ_KEY is not set; rebuild with -PGROQ_KEY=...")
            callback(null)
            return
        }

        val systemPrompt = "Translate into $target. Hinglish is Hindi written in Latin script — " +
            "translate the meaning naturally. If already in target, translate to English. " +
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
            callback(null)
            return
        }

        val request = try {
            Request.Builder()
                .url(ENDPOINT)
                .header("Authorization", "Bearer $key")
                .post(payload.toRequestBody(JSON))
                .build()
        } catch (e: Exception) {
            callback(null)
            return
        }

        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                callback(null)
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    if (!resp.isSuccessful) {
                        callback(null)
                        return
                    }
                    val body = resp.body?.string()
                    if (body.isNullOrEmpty()) {
                        callback(null)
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
                    if (out.isNullOrEmpty()) callback(null) else callback(out)
                }
            }
        })
    }
}
