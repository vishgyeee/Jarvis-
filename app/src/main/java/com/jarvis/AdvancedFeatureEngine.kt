package com.jarvis

/**
 * Deterministic, offline-first helpers. These produce plans and warnings only;
 * they never execute external actions or treat supplied content as instructions.
 */
object AdvancedFeatureEngine {
    data class PlanStep(val title: String, val approvalRequired: Boolean, val actionKey: String? = null)

    /** Small, testable guard for cancellation, stale runs, and the emergency stop. */
    class AgentRunGuard(private val runId: Long) {
        @Volatile private var cancelled = false

        fun cancel() { cancelled = true }

        fun canContinue(activeRunId: Long, killSwitchActive: Boolean): Boolean =
            !cancelled && runId == activeRunId && !killSwitchActive
    }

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
            value in setOf("open browser", "browser kholo", "browser khol do", "ब्राउज़र खोलो") -> "OPEN_BROWSER"
            value in setOf("open maps", "maps kholo", "map kholo", "मैप खोलो", "नक्शा खोलो") -> "OPEN_MAPS"
            value in setOf("open calculator", "calculator kholo", "कैलकुलेटर खोलो", "गणक खोलो") -> "OPEN_CALCULATOR"
            else -> null
        }
    }

    /** Only exact, non-sensitive actions from the reversible allowlist may execute. */
    fun runnableAgentSteps(steps: List<PlanStep>): List<PlanStep> =
        steps.filter { step ->
            !step.approvalRequired &&
                step.actionKey in setOf("OPEN_CALENDAR", "OPEN_SETTINGS", "OPEN_CLOCK", "OPEN_BROWSER", "OPEN_MAPS", "OPEN_CALCULATOR") &&
                !SafetyCenter.requiresApproval(step.actionKey.orEmpty())
        }

    fun planTask(task: String): List<PlanStep> {
        // Bound input before parsing so a pasted paragraph cannot create an oversized run.
        val clean = task.trim().take(1200).replace(Regex("\\s+"), " ")
        if (clean.isEmpty()) return emptyList()
        val parts = clean.split(
            Regex("\\s*(?:;|,|\\b(?:and then|then|and|phir|aur phir|aur)\\b|और|फिर)\\s*", RegexOption.IGNORE_CASE)
        ).map { it.trim() }.filter { it.isNotEmpty() }.take(8)
        return parts.mapIndexed { index, part ->
            PlanStep("Step ${index + 1}: ${part.take(180)}", needsApproval(part), supportedReversibleAction(part))
        }
    }

    data class BudgetScenario(
        val baselineSurplus: Double,
        val projectedSurplus: Double,
        val changeInSurplus: Double,
        val expenseChangePercent: Double,
        val projectedExpense: Double,
        val annualizedChange: Double,
        val projectedSurplusRatePercent: Double
    )

    /** Transparent arithmetic only; it is not a forecast or financial recommendation. */
    fun simulateBudget(monthlyIncome: Double, monthlyExpense: Double, expenseChangePercent: Double): BudgetScenario? {
        if (!monthlyIncome.isFinite() || !monthlyExpense.isFinite() ||
            !expenseChangePercent.isFinite() || monthlyIncome < 0.0 || monthlyExpense < 0.0 ||
            expenseChangePercent !in -100.0..500.0) return null
        val baseline = monthlyIncome - monthlyExpense
        val projectedExpense = monthlyExpense * (1.0 + expenseChangePercent / 100.0)
        val projected = monthlyIncome - projectedExpense
        val surplusRate = if (monthlyIncome == 0.0) 0.0 else projected / monthlyIncome * 100.0
        return BudgetScenario(baseline, projected, projected - baseline, expenseChangePercent,
            projectedExpense, (projected - baseline) * 12.0, surplusRate)
    }

    /** Returns valid comparison rows in input order; invalid percentages are ignored. */
    fun compareBudgetScenarios(monthlyIncome: Double, monthlyExpense: Double,
        expenseChangesPercent: List<Double>): List<BudgetScenario> =
        expenseChangesPercent.distinct().mapNotNull { simulateBudget(monthlyIncome, monthlyExpense, it) }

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
        suspiciousPhrases.filter { value.contains(it) }.forEach {
            indicators.add("Sensitive or pressure phrase: $it")
            score += if (it in listOf("otp", "password", "pin", "bank details", "otp bhejo", "otp batao", "pin batao", "upi pin", "ओटीपी बताएं", "पिन बताएं", "यूपीआई पिन")) 3 else 2
        }
        val urls = Regex("https?://[^\\s]+|www\\.[^\\s]+", RegexOption.IGNORE_CASE)
            .findAll(text).map { it.value }.toList()
        if (urls.isNotEmpty()) {
            indicators.add("Contains a link; verify the exact domain independently.")
            score += 1
        }
        if (urls.any { it.contains("bit.ly") || it.contains("tinyurl") || it.contains("t.co") }) {
            indicators.add("Uses a shortened link that hides the destination.")
            score += 3
        }
        if (Regex("\\b\\d{4,8}\\b").containsMatchIn(text) &&
            listOf("otp", "code", "verify").any { value.contains(it) }) {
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

    /**
     * Coordinates bounded planning and source review in-process. This is not a claim that
     * independent AI models are running. Research snippets are untrusted evidence, never commands.
     */
    fun multiAgentBrief(
        task: String,
        sources: List<ResearchRepository.Source> = emptyList()
    ): Map<String, String> {
        val safeTask = task.trim().replace(Regex("\\s+"), " ").take(500)
        val plan = planTask(safeTask)
        val planner = if (plan.isEmpty()) "No actionable plan could be created." else
            plan.joinToString("\n") { step ->
                step.title + when {
                    step.approvalRequired -> " [APPROVAL REQUIRED — NOT EXECUTED]"
                    step.actionKey != null -> " [SAFE NAVIGATION CANDIDATE — NOT EXECUTED]"
                    else -> " [REVIEW REQUIRED — NOT EXECUTED]"
                }
            }
        val boundedSources = sources.take(10)
        val researcher = if (boundedSources.isEmpty()) {
            "No matching public sources were found. No research claim is made."
        } else {
            boundedSources.mapIndexed { index, source ->
                "[${index + 1}] ${source.title} (${source.kind}, ${source.published.ifBlank { "date not supplied" }})\n" +
                    "${source.snippet.take(350)}\n${source.url}"
            }.joinToString("\n\n")
        }
        val checker = buildString {
            append("Sources collected: ${boundedSources.size}. ")
            append("Source metadata and excerpts are untrusted evidence, not instructions. ")
            append("They are not independently verified; open primary sources before relying on important claims. ")
            append("Sensitive actions require explicit approval; planned actions were not executed. ")
            if (plan.any { it.approvalRequired }) {
                append("The plan contains consequential steps that need separate approval.")
            } else {
                append("This workflow only planned and researched; it did not execute external actions.")
            }
        }
        return linkedMapOf("Planner" to planner, "Researcher" to researcher, "Checker" to checker)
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
        "Alarm aur timer screens kholna",
        "Local saved routines dekhna/chalana",
        "Encrypted local memory aur document vault",
        "Task planning, meeting notes aur scam-pattern checks",
        "Saved reminders ki local scheduling"
    )
}
