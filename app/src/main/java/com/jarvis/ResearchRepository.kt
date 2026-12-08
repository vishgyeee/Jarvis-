package com.jarvis

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Bounded public-source research helper.
 * It fetches bounded Wikipedia summaries and Crossref scholarly records.
 * It does not claim broad web coverage or independent-source verification.
 */
object ResearchRepository {
    data class Source(
        val title: String,
        val snippet: String,
        val url: String,
        val kind: String,
        val published: String
    )

    data class Result(
        val question: String,
        val sources: List<Source>,
        val notice: String,
        val wikiCount: Int,
        val paperCount: Int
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
            val papers = searchCrossref(clean)
            return Result(clean, papers, "Wikipedia returned no pages. Scholarly metadata is from Crossref; abstracts may be unavailable.", 0, papers.size)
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
                "https://en.wikipedia.org/wiki/$pageTitle", "Wikipedia", ""))
        }

        val papers = searchCrossref(clean)
        val combined = (sources + papers).take(10)
        return Result(
            clean,
            combined,
            "Results combine Wikipedia pages and Crossref scholarly metadata. This is a source finder, not an AI-written conclusion. Open sources, read the full material and verify claims before relying on them.",
            sources.size,
            papers.size
        )
    }

    private fun searchCrossref(question: String): List<Source> {
        return try {
            val encoded = URLEncoder.encode(question, "UTF-8")
            val json = getJson("https://api.crossref.org/works?query.bibliographic=$encoded&rows=5&select=title,author,published,DOI,URL,publisher,abstract")
            val items = json.optJSONObject("message")?.optJSONArray("items") ?: return emptyList()
            (0 until items.length()).mapNotNull { index ->
                val item = items.optJSONObject(index) ?: return@mapNotNull null
                val title = item.optJSONArray("title")?.optString(0)?.trim().orEmpty()
                if (title.isBlank()) return@mapNotNull null
                val abstract = item.optString("abstract").replace(Regex("<[^>]*>"), " ")
                    .replace(Regex("\\s+"), " ").trim().take(1200)
                val doi = item.optString("DOI").takeIf { it.isNotBlank() }
                val url = doi?.let { "https://doi.org/$it" }
                    ?: item.optString("URL").takeIf { it.startsWith("https://") }
                    ?: return@mapNotNull null
                val dateParts = item.optJSONObject("published")?.optJSONArray("date-parts")
                    ?.optJSONArray(0)
                val year = dateParts?.optInt(0, 0)?.takeIf { it > 0 }?.toString().orEmpty()
                Source(title, abstract.ifBlank { "Abstract not supplied by Crossref; open the publication link." },
                    url, "Crossref scholarly record", year)
            }
        } catch (_: Exception) {
            emptyList()
        }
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
