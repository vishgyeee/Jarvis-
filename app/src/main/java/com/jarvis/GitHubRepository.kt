package com.jarvis

import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

/** Read-only public GitHub status for the "GitHub Developer" tool. It never writes, merges or pushes. */
object GitHubRepository {
    data class Item(val number: Int, val title: String, val url: String)
    data class Snapshot(
        val slug: String,
        val latestCommit: String,
        val ci: String,
        val issues: List<Item>,
        val pullRequests: List<Item>
    )

    private val slugPattern = Regex("^[A-Za-z0-9_.-]{1,100}/[A-Za-z0-9_.-]{1,100}$")

    /** Accepts "owner/repo" or a github.com URL (optionally with /tree/branch etc). */
    fun parseSlug(input: String): Pair<String, String>? {
        var text = input.trim()
        text = text.removePrefix("https://").removePrefix("http://").removePrefix("www.")
        text = text.removePrefix("github.com/")
        val parts = text.split('/').filter { it.isNotEmpty() }
        if (parts.size < 2) return null
        val slug = parts[0] + "/" + parts[1].removeSuffix(".git")
        if (!slugPattern.matches(slug)) return null
        return Pair(parts[0], parts[1].removeSuffix(".git"))
    }

    fun fetchSnapshot(input: String): Snapshot {
        val (owner, repo) = parseSlug(input)
            ?: throw IllegalArgumentException("Repo ko owner/repo format mein likho, jaise vishgyeee/Jarvis-")
        val base = "https://api.github.com/repos/$owner/$repo"

        val commits = getArray("$base/commits?per_page=1")
        val first = commits.optJSONObject(0)
        val sha = first?.optString("sha").orEmpty()
        val message = first?.optJSONObject("commit")?.optString("message").orEmpty().lineSequence().firstOrNull().orEmpty()
        val latest = if (sha.isBlank()) "Koi commit nahi mila" else sha.take(7) + " — " + message.take(120)

        val ci = try {
            if (sha.isBlank()) "Unavailable" else summarizeChecks(getObject("$base/commits/$sha/check-runs"))
        } catch (e: Exception) {
            "Unavailable (${e.message ?: "error"})"
        }

        val issues = mutableListOf<Item>()
        val issueJson = getArray("$base/issues?state=open&per_page=15")
        for (i in 0 until issueJson.length()) {
            val item = issueJson.optJSONObject(i) ?: continue
            if (item.has("pull_request")) continue
            issues.add(Item(item.optInt("number"), item.optString("title").take(140), item.optString("html_url")))
        }
        val prs = mutableListOf<Item>()
        val prJson = getArray("$base/pulls?state=open&per_page=10")
        for (i in 0 until prJson.length()) {
            val item = prJson.optJSONObject(i) ?: continue
            prs.add(Item(item.optInt("number"), item.optString("title").take(140), item.optString("html_url")))
        }
        return Snapshot("$owner/$repo", latest, ci, issues, prs)
    }

    private fun summarizeChecks(json: JSONObject): String {
        val runs = json.optJSONArray("check_runs") ?: return "No CI runs reported"
        if (runs.length() == 0) return "No CI runs reported"
        var failed = 0
        var pending = 0
        var passed = 0
        for (i in 0 until runs.length()) {
            val run = runs.optJSONObject(i) ?: continue
            when {
                run.optString("status") != "completed" -> pending++
                run.optString("conclusion") in setOf("success", "neutral", "skipped") -> passed++
                else -> failed++
            }
        }
        return when {
            failed > 0 -> "FAILED ($failed failed, $passed passed, $pending pending)"
            pending > 0 -> "Running ($pending pending, $passed passed)"
            else -> "Passed ($passed checks)"
        }
    }

    private fun get(url: String): String {
        val request = Request.Builder().url(url)
            .header("User-Agent", "JarvisAndroid/1.0")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
            .build()
        AiHttp.client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IllegalStateException(describeHttp(response.code))
            return response.body?.string().orEmpty()
        }
    }

    internal fun describeHttp(code: Int): String = when (code) {
        404 -> "Repo nahi mila ya private hai (HTTP 404). Sirf public repos support hote hain."
        403, 429 -> "GitHub ki free rate limit ho gayi (HTTP $code). Thodi der baad try karo."
        else -> "GitHub ne error diya (HTTP $code)."
    }

    private fun getArray(url: String): JSONArray = JSONArray(get(url).ifBlank { "[]" })
    private fun getObject(url: String): JSONObject = JSONObject(get(url).ifBlank { "{}" })
}
