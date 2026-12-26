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
    private const val MIN_OUTPUT_TOKENS = 1024
    private const val MAX_OUTPUT_TOKENS = 8192
    private const val PRESERVATION =
        "Preserve meaning, tone, names, numbers, punctuation, and line breaks."
    private const val NO_REVERSE_TRANSLATION =
        "If the text is already in the requested output language, keep it in that " +
            "language rather than switching languages."
    private const val OUTPUT_ONLY =
        "Output only the translation, with no quotes, labels, or explanation."

    private val JSON = "application/json; charset=utf-8".toMediaType()

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    internal data class TranslationResult(val text: String?, val error: String?)

    fun translate(text: String, target: String, callback: (String?, String?) -> Unit) {
        translate(text, TranslationLanguages.DETECT, target, callback)
    }

    fun translate(
        text: String,
        source: String,
        target: String,
        callback: (String?, String?) -> Unit
    ) {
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
                .put("max_tokens", maxTokensFor(text))
                .put(
                    "messages",
                    JSONArray()
                        .put(
                            JSONObject().put(
                                "role",
                                "system"
                            ).put("content", systemPrompt(source, target))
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
                    val body = try {
                        resp.body?.string()
                    } catch (e: IOException) {
                        callback(null, "Translation failed. Check your connection.")
                        return
                    }
                    val result = parseResponse(body)
                    callback(result.text, result.error)
                }
            }
        })
    }

    internal fun parseResponse(body: String?): TranslationResult {
        if (body.isNullOrEmpty()) {
            return TranslationResult(null, "Empty translation response")
        }
        val root = try {
            JSONObject(body)
        } catch (e: Exception) {
            return TranslationResult(null, "Translation failed")
        }
        val choice = root.optJSONArray("choices")?.optJSONObject(0)
            ?: return TranslationResult(null, "Translation failed")
        val finishReason = choice.optString("finish_reason", "")
        if (finishReason.equals("length", ignoreCase = true) ||
            finishReason.equals("max_tokens", ignoreCase = true)
        ) {
            return TranslationResult(
                null,
                "Translation was cut off because the text is too long. " +
                    "Try translating a shorter section."
            )
        }
        val content = choice.optJSONObject("message")?.optString("content")
        val out = content?.trim()
        return if (out.isNullOrEmpty()) {
            TranslationResult(null, "Translation failed")
        } else {
            TranslationResult(out, null)
        }
    }

    internal fun maxTokensFor(text: String): Int {
        return (text.length / 2 + 512).coerceIn(MIN_OUTPUT_TOKENS, MAX_OUTPUT_TOKENS)
    }

    internal fun systemPrompt(target: String): String {
        return systemPrompt(TranslationLanguages.DETECT, target)
    }

    internal fun systemPrompt(source: String, target: String): String {
        val normalizedSource = TranslationLanguages.normalizeSource(source)
        val normalizedTarget = TranslationLanguages.normalizeTarget(target)
        if (normalizedSource == normalizedTarget) {
            return "The input is already $normalizedTarget. Keep it in $normalizedTarget " +
                "rather than switching languages. $PRESERVATION $OUTPUT_ONLY"
        }
        val sourceInstruction = if (normalizedSource == TranslationLanguages.DETECT) {
            "Detect the source language automatically."
        } else {
            "The source language is $normalizedSource. Translate the input from " +
                "$normalizedSource into $normalizedTarget."
        }
        val instructions = when (normalizedTarget) {
            TranslationLanguages.ENGLISH ->
                "Translate Hindi, including Hinglish written in Latin letters, into natural, " +
                    "fluent English."
            TranslationLanguages.HINGLISH ->
                "Translate into natural, conversational Hinglish: Hindi-English code-switching " +
                    "as commonly spoken in India. For English input, render the meaning in " +
                    "Hinglish; for Hindi or Hinglish input, keep it natural Hinglish. Write all " +
                    "Hindi in Latin/Roman letters only, never Devanagari. Prefer everyday " +
                    "phrasing over word-for-word translation."
            else ->
                "Translate into $normalizedTarget using natural, fluent phrasing."
        }
        return "$sourceInstruction $instructions $PRESERVATION $NO_REVERSE_TRANSLATION " +
            OUTPUT_ONLY
    }
}
