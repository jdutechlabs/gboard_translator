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

        val payload = try {
            JSONObject()
                .put("model", MODEL)
                .put("temperature", 0.2)
                .put("max_tokens", 512)
                .put(
                    "messages",
                    JSONArray()
                        .put(
                            JSONObject().put(
                                "role",
                                "system"
                            ).put("content", systemPrompt(target))
                        )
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
                        val message = when (resp.code) {
                            401, 403 -> "Translation unavailable. Check the API key configuration."
                            429 -> "Translation is busy. Please wait a moment and try again."
                            in 500..599 -> "Translation service is temporarily unavailable."
                            else -> "Translation failed (${resp.code}). Please try again."
                        }
                        callback(null, message)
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

    internal fun systemPrompt(target: String): String {
        val instructions = when (target) {
            "English" ->
                "Translate Hindi, including Hinglish written in Latin letters, into natural, " +
                    "fluent English. Detect the source language automatically."
            "Hinglish" ->
                "Translate into natural, conversational Hinglish: Hindi-English code-switching " +
                    "as commonly spoken in India. For English input, render the meaning in " +
                    "Hinglish; for Hindi or Hinglish input, keep it natural Hinglish. Write all " +
                    "Hindi in Latin/Roman letters only, never Devanagari. Prefer everyday " +
                    "phrasing over word-for-word translation."
            else ->
                "Detect the source language automatically and translate into $target using " +
                    "natural, fluent phrasing."
        }
        return "$instructions Preserve meaning, tone, names, numbers, punctuation, and line " +
            "breaks. If the text is already in the requested output language, keep it in that " +
            "language rather than switching languages. Output only the translation, with no " +
            "quotes, labels, or explanation."
    }
}
