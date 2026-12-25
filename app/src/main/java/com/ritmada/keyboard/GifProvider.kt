package com.ritmada.keyboard

import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class GifResult(
    val id: String,
    val title: String,
    val url: String,
    val previewUrl: String
)

object GifProvider {

    private const val ENDPOINT = "https://tenor.googleapis.com/v2/search"

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    fun search(query: String, limit: Int = 12, callback: (List<GifResult>?, String?) -> Unit) {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) {
            callback(emptyList(), null)
            return
        }
        val key = BuildConfig.GIF_KEY
        if (key.isBlank()) {
            callback(null, "GIF key not configured")
            return
        }
        val url = try {
            ENDPOINT.toHttpUrl().newBuilder()
                .addQueryParameter("key", key)
                .addQueryParameter("q", cleanQuery)
                .addQueryParameter("limit", limit.coerceIn(1, 30).toString())
                .addQueryParameter("media_filter", "tinygif,gif")
                .build()
        } catch (e: Exception) {
            callback(null, "GIF search unavailable")
            return
        }
        val request = try {
            Request.Builder().url(url).get().build()
        } catch (e: Exception) {
            callback(null, "GIF search unavailable")
            return
        }
        client.newCall(request).enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                callback(null, "GIF search failed. Check your connection.")
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { resp ->
                    if (!resp.isSuccessful) {
                        callback(null, "GIF search failed (${resp.code})")
                        return
                    }
                    val body = resp.body?.string()
                    if (body.isNullOrEmpty()) {
                        callback(emptyList(), null)
                        return
                    }
                    val results = try {
                        parse(body)
                    } catch (e: Exception) {
                        callback(null, "GIF search failed")
                        return
                    }
                    callback(results, null)
                }
            }
        })
    }

    private fun parse(body: String): List<GifResult> {
        val array = JSONObject(body).optJSONArray("results") ?: return emptyList()
        val result = ArrayList<GifResult>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val formats = item.optJSONObject("media_formats")
            val gif = formats?.optJSONObject("gif")?.optString("url").orEmpty()
            val tiny = formats?.optJSONObject("tinygif")?.optString("url").orEmpty()
            val url = gif.ifBlank { tiny }
            if (url.isBlank()) continue
            result.add(
                GifResult(
                    id = item.optString("id"),
                    title = item.optString("title").ifBlank { item.optString("content_description") },
                    url = url,
                    previewUrl = tiny.ifBlank { url }
                )
            )
        }
        return result
    }
}
