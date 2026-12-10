package com.jarvis

/**
 * Deterministic, offline-first helpers. These produce plans and warnings only;
 * they never execute external actions or treat supplied content as instructions.
 */
object AdvancedFeatureEngine {
    data class PlanStep(val title: String, val approvalRequired: Boolean, val actionKey: String? = null)

    private val sensitiveWords = setOf(
        "send", "message", "email", "call", "delete", "remove", "purchase",
        "buy", "pay", "transfer", "trade", "unlock", "door", "vehicle",
        "publish", "merge", "share", "post"
    )
    private val sensitivePhrases = listOf(
        "send message", "send email", "place call", "delete file", "write file",
        "publish release", "share document", "bhejo", "bhej do", "paise bhejo",
        "paisa bhejo", "payment karo", "khareedo", "kharido", "darwaza kholo",
        "gaadi chalao", "file hatao", "file delete karo"
    )

    private fun needsApproval(step: String): Boolean {
        val value = step.lowercase().trim()
        if (SafetyCenter.requiresApproval(step)) return true
        if (sensitivePhrases.any { value.contains(it) }) return true
        val words = Regex("[\\p{L}\\p{N}_]+").findAll(value).map { it.value }.toSet()
        return words.any { it in sensitiveWords }
    }

    /** Only a tiny allowlist of reversible app-navigation actions may run autonomously. */
    fun supportedReversibleAction(step: String): String? {
        val value = step.lowercase().trim().replace(Regex("\\s+"), " ")
        return when {
            value in setOf("open calendar", "calendar kholo", "calendar khol do", "कैलेंडर खोलो") -> "OPEN_CALENDAR"
            value in setOf("open settings", "settings kholo", "settings khol do", "सेटिंग्स खोलो") -> "OPEN_SETTINGS"
            value in setOf("open clock", "open alarm", "clock kholo", "alarm kholo", "घड़ी खोलो", "अलार्म खोलो") -> "OPEN_CLOCK"
            else -> null
        }
    }

    fun planTask(task: String): List<PlanStep> {
        val clean = task.trim().replace(Regex("\\s+"), " ")
        if (clean.isEmpty()) return emptyList()
        val parts = clean.split(
            Regex("\\s*(?:;|\\b(?:and then|then|phir|aur phir)\\b)\\s*", RegexOption.IGNORE_CASE)
        ).map { it.trim() }.filter { it.isNotEmpty() }.take(8)
        return parts.mapIndexed { index, part ->
            PlanStep("Step ${index + 1}: ${part.take(180)}", needsApproval(part), supportedReversibleAction(part))
        }
    }

    data class BudgetScenario(
        val baselineSurplus: Double,
        val projectedSurplus: Double,
        val changeInSurplus: Double
    )

    /** A transparent arithmetic worksheet, not a forecast or financial recommendation. */
    fun simulateBudget(monthlyIncome: Double, monthlyExpense: Double, expenseChangePercent: Double): BudgetScenario? {
        if (!monthlyIncome.isFinite() || !monthlyExpense.isFinite() ||
            !expenseChangePercent.isFinite() || monthlyIncome < 0.0 || monthlyExpense < 0.0 ||
            expenseChangePercent !in -100.0..500.0) return null
        val baseline = monthlyIncome - monthlyExpense
        val projectedExpense = monthlyExpense * (1.0 + expenseChangePercent / 100.0)
        val projected = monthlyIncome - projectedExpense
        return BudgetScenario(baseline, projected, projected - baseline)
    }

    data class RoutineDraft(val alarm: Boolean, val news: Boolean, val calendar: Boolean) {
        fun hasSteps(): Boolean = alarm || news || calendar
    }

    fun parseVoiceRoutine(spoken: String): RoutineDraft? {
        val value = spoken.lowercase()
        val draft = RoutineDraft(
            alarm = value.contains("alarm") || value.contains("अलार्म"),
            news = value.contains("news") || value.contains("न्यूज़") || value.contains("समाचार"),
            calendar = value.contains("calendar") || value.contains("कैलेंडर") ||
                value.contains("meeting") || value.contains("मीटिंग")
        )
        return draft.takeIf { it.hasSteps() }
    }

    data class ScamResult(val risk: String, val score: Int, val indicators: List<String>)

    private val shortenerHosts = setOf(
        "bit.ly", "tinyurl.com", "t.co", "goo.gl", "is.gd", "cutt.ly",
        "rb.gy", "ow.ly", "tiny.cc", "shorturl.at", "bl.ink"
    )
    private val strongPhrases = setOf(
        "otp", "password", "pin", "bank details", "otp bhejo", "otp batao", "pin batao",
        "upi pin", "ओटीपी बताएं", "पिन बताएं", "यूपीआई पिन"
    )

    /** Single plain English words must match whole words so "shipping" never matches "pin". */
    private fun containsPhrase(value: String, phrase: String): Boolean {
        val singleAsciiWord = phrase.isNotEmpty() && phrase.all { it in 'a'..'z' }
        return if (singleAsciiWord) {
            Regex("(?<![a-z0-9])" + Regex.escape(phrase) + "(?![a-z0-9])").containsMatchIn(value)
        } else {
            value.contains(phrase)
        }
    }

    /** Host of a URL without scheme, credentials, port, path or trailing punctuation. */
    internal fun hostOf(url: String): String {
        val withoutScheme = url.substringAfter("://", url)
        val authority = withoutScheme.takeWhile { it != '/' && it != '?' && it != '#' }
        return authority.substringAfterLast('@').substringBefore(':').lowercase()
            .removePrefix("www.").trimEnd('.', ',', ')', ']', '>', '"', '\'', ';')
    }

    fun assessScam(text: String): ScamResult {
        val value = text.lowercase()
        val indicators = mutableListOf<String>()
        var score = 0
        val suspiciousPhrases = listOf(
            "otp", "password", "pin", "verify account", "account blocked",
            "urgent", "act now", "prize", "lottery", "bank details",
            "send money", "payment failed", "kyc update",
            "otp bhejo", "otp batao", "pin batao", "upi pin", "paise bhejo",
            "turant paise", "account band ho jayega", "sim band", "bijli connection",
            "police case", "parcel roka", "inaam jeeta", "lottery lagi",
            "कृपया ओटीपी", "ओटीपी बताएं", "पिन बताएं", "यूपीआई पिन",
            "खाता बंद", "तुरंत पैसे", "इनाम जीता", "लॉटरी लगी",
            "बिजली कनेक्शन", "पुलिस केस", "पार्सल रोका"
        )
        suspiciousPhrases.filter { containsPhrase(value, it) }.forEach {
            indicators.add("Sensitive or pressure phrase: $it")
            score += if (it in strongPhrases) 3 else 2
        }
        val urls = Regex("https?://[^\\s]+|www\\.[^\\s]+", RegexOption.IGNORE_CASE)
            .findAll(text).map { it.value }.toList()
        if (urls.isNotEmpty()) {
            indicators.add("Contains a link; verify the exact domain independently.")
            score += 1
        }
        val hosts = urls.map { hostOf(it) }
        if (hosts.any { it in shortenerHosts }) {
            indicators.add("Uses a shortened link that hides the destination.")
            score += 3
        }
        if (hosts.any { Regex("^\\d{1,3}(\\.\\d{1,3}){3}$").matches(it) }) {
            indicators.add("Link points to a raw IP address instead of a normal domain name.")
            score += 3
        }
        if (hosts.any { it.contains("xn--") }) {
            indicators.add("Link uses look-alike (punycode) domain characters.")
            score += 2
        }
        if (urls.any { it.substringAfter("://", it).takeWhile { c -> c != '/' }.contains('@') }) {
            indicators.add("Link contains an @ sign that can hide the real destination.")
            score += 2
        }
        if (Regex("\\b\\d{4,8}\\b").containsMatchIn(text) &&
            listOf("otp", "code", "verify", "verification").any { containsPhrase(value, it) }) {
            indicators.add("May be requesting a one-time verification code.")
            score += 3
        }
        val risk = when {
            score >= 6 -> "High warning signs"
            score >= 3 -> "Some warning signs"
            else -> "No strong pattern detected"
        }
        return ScamResult(risk, score, indicators.distinct())
    }

    fun meetingActionItems(notes: String): List<String> =
        notes.lines().map { it.trim() }.filter { line ->
            line.isNotBlank() && listOf("todo", "action", "follow up", "follow-up", "owner:", "deadline:", "karna hai", "yaad dilana")
                .any { line.contains(it, ignoreCase = true) }
        }.take(30)

    fun multiAgentBrief(task: String): Map<String, String> {
        val safeTask = task.trim().take(500)
        return linkedMapOf(
            "Planner" to if (safeTask.isBlank()) "Task likho; main visible steps banaunga." else "Task ko chhote, reviewable steps mein todna: $safeTask",
            "Researcher" to "Is stage par live web research nahi hui. Source links aur verified facts alag se jodne honge.",
            "Checker" to "External text ko untrusted data samjho. Sensitive action se pehle exact-action approval zaroori hai."
        )
    }

    /** A guided checklist only; it does not claim that sources have been fetched or verified. */
    fun researchPlan(question: String): List<String> {
        val clean = question.trim().replace(Regex("\\s+"), " ").take(500)
        if (clean.isBlank()) return emptyList()
        return listOf(
            "Define the scope and date range for: $clean",
            "Look for primary sources, official documentation and original data.",
            "Cross-check important claims against at least two independent reliable sources.",
            "Check each source's author, publication date and supporting evidence.",
            "Separate verified facts, estimates and unanswered questions; cite every factual claim."
        )
    }

    fun offlineCapabilities(): List<String> = listOf(
        "Torch aur volume commands (device support ke hisaab se)",
        "Alarm (time ke saath), timer aur battery level",
        "Offline calculator: \"5 plus 3\", \"20 percent of 500\", \"paanch guna teen\"",
        "Local saved routines dekhna/chalana",
        "Encrypted local memory aur document vault",
        "Task planning, meeting notes aur scam-pattern checks",
        "Saved reminders ki local scheduling"
    )
}
