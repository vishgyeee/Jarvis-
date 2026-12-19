package com.jarvis

/**
 * Per-app control policy.
 *
 * The user decides which installed apps Jarvis may open or drive. Banking, UPI and wallet apps are
 * always blocked from automated control, even if they are on the allow-list — the only thing Jarvis
 * will do there is open the app for the user to operate manually.
 */
object AppControlPolicy {
    const val MAX_ALLOWED = 300

    /** Package/name fragments that mean "money app": never auto-controlled. */
    private val sensitiveFragments = listOf(
        "bank", "upi", "paytm", "phonepe", "gpay", "googlepay", "bhim", "wallet", "cred",
        "money", "finance", "broker", "zerodha", "groww", "mutual", "insur", "policybazaar",
        "netbanking", "ibanking", "axis", "hdfc", "icici", "sbi", "kotak", "pnb", "yesbank",
        // Real UPI / payment package fragments: GPay ships as "nbu.paisa.user", wallets as
        // "mobikwik"/"freecharge"/"amazonpay", and "pay" also catches paypal/bharatpe style names.
        "paisa", "paypal", "bharatpe", "mobikwik", "freecharge", "amazonpay", "pay"
    )

    fun normalizePackage(packageName: String): String = packageName.trim().lowercase()

    fun isSensitivePackage(packageName: String): Boolean {
        val clean = normalizePackage(packageName)
        if (clean.isEmpty()) return true
        return sensitiveFragments.any { clean.contains(it) }
    }

    /**
     * [allowAll] = the user trusts every non-sensitive app; otherwise only [allowed] packages pass.
     * Sensitive packages are denied in both modes.
     */
    fun canControl(packageName: String, allowed: Set<String>, allowAll: Boolean): Boolean {
        val clean = normalizePackage(packageName)
        if (clean.isEmpty()) return false
        if (isSensitivePackage(clean)) return false
        return allowAll || clean in allowed.map { normalizePackage(it) }
    }

    fun reason(packageName: String, allowed: Set<String>, allowAll: Boolean): String {
        val clean = normalizePackage(packageName)
        return when {
            clean.isEmpty() -> "package naam khaali hai"
            isSensitivePackage(clean) -> "banking/UPI/wallet app — Jarvis ise khud control nahi karta (sirf aap khud khol sakte ho)"
            canControl(clean, allowed, allowAll) -> "allowed"
            else -> "is app ko aapne allow-list mein nahi rakha"
        }
    }

    /** Adds or removes a package, keeping the list bounded and normalised. */
    fun setAllowed(allowed: Set<String>, packageName: String, allow: Boolean): Set<String> {
        val clean = normalizePackage(packageName)
        if (clean.isEmpty()) return allowed
        val next = if (allow) allowed + clean else allowed - clean
        return if (next.size > MAX_ALLOWED) next.toList().sorted().take(MAX_ALLOWED).toSet() else next
    }

    fun parseAllowed(csv: String?): Set<String> =
        csv.orEmpty().split(",")
            .map { normalizePackage(it) }
            .filter { it.isNotEmpty() }
            .take(MAX_ALLOWED)
            .toSet()

    fun serializeAllowed(allowed: Set<String>): String =
        allowed.map { normalizePackage(it) }.filter { it.isNotEmpty() }.sorted().joinToString(",")
}
