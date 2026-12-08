package com.jarvis

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Bounded public-source research helper.
 * It fetches Wikipedia search snippets only; it does not claim broad web coverage
 * or independent-source verification.
 */
object ResearchRepository {
    data class Source(
        val title: String,
        val snippet: String,
        val url: String
    )

    data class Result(
        val question: String,
        val sources: List<Source>,
        val notice: String
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(25, TimeUnit.SECONDS)
        .build()

    fun search(question: String): Result {
        val clean = question.trim().replace(Regex("\\s+"), " ").take(300)
        require(clean.isNotBlank()) { "Research question is empty." }

        val encoded = URLEncoder.encode(clean, "UTF-8")
        val searchUrl = "https://en.wikipedia.org/w/api.php?action=query&list=search&srsearch=$encoded&srlimit=5&format=json&utf8=1"
        val searchJson = getJson(searchUrl)
        val searchItems = searchJson.optJSONObject("query")
            ?.optJSONArray("search") ?: throw IllegalStateException("Search results were unavailable.")

        val titles = (0 until searchItems.length()).mapNotNull { index ->
            searchItems.optJSONObject(index)?.optString("title")?.takeIf { it.isNotBlank() }
        }.distinct().take(5)

        if (titles.isEmpty()) {
            return Result(clean, emptyList(), "No matching Wikipedia pages were found.")
        }

        val titleParam = URLEncoder.encode(titles.joinToString("|"), "UTF-8")
        val detailUrl = "https://en.wikipedia.org/w/api.php?action=query&prop=extracts&exintro=1&explaintext=1&exchars=900&redirects=1&titles=$titleParam&format=json"
        val detailJson = getJson(detailUrl)
        val pages = detailJson.optJSONObject("query")?.optJSONObject("pages")
            ?: throw IllegalStateException("Source details were unavailable.")

        val sources = mutableListOf<Source>()
        val iterator = pages.keys()
        while (iterator.hasNext() && sources.size < 5) {
            val page = pages.optJSONObject(iterator.next()) ?: continue
            val title = page.optString("title").takeIf { it.isNotBlank() } ?: continue
            val snippet = page.optString("extract").trim().take(900)
            val pageTitle = URLEncoder.encode(title.replace(' ', '_'), "UTF-8")
            sources.add(Source(title, snippet.ifBlank { "No introductory summary available." },
                "https://en.wikipedia.org/wiki/$pageTitle"))
        }

        return Result(
            clean,
            sources,
            "Sources are Wikipedia pages only. Review each page and its references; this is not a complete web survey or independent verification."
        )
    }

    private fun getJson(url: String): JSONObject {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "JarvisAndroidResearch/1.0 (personal research assistant)")
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException("Research service returned HTTP ${response.code}.")
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) throw IllegalStateException("Research service returned an empty response.")
            return JSONObject(body)
        }
    }
}
