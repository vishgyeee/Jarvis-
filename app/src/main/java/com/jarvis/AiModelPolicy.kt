package com.jarvis

/**
 * Pure rules for per-task AI settings: provider/model choice, temperature and max tokens.
 *
 * Everything is clamped here so a bad stored value (old version, hand-edited backup, broken
 * import) can never reach a network request.
 */
object AiModelPolicy {
    const val AUTO_PROVIDER = -1
    const val MIN_TOKENS = 64
    const val MAX_TOKENS = 2_000
    const val DEFAULT_TOKENS = 500
    const val TOKEN_STEP = 100
    const val MIN_TEMPERATURE = 0.0f
    const val MAX_TEMPERATURE = 1.0f
    const val DEFAULT_TEMPERATURE = 0.7f
    const val TEMPERATURE_STEP = 0.1f

    /** What the user picked for one task; [provider] == [AUTO_PROVIDER] means "use the global one". */
    data class Selection(
        val provider: Int = AUTO_PROVIDER,
        val model: String = "",
        val temperature: Float = DEFAULT_TEMPERATURE,
        val maxTokens: Int = DEFAULT_TOKENS
    )

    /** The app-wide provider/model from the main screen. */
    data class Defaults(val provider: Int, val model: String)

    /** The resolved values a request actually uses. */
    data class Profile(
        val task: Int,
        val provider: Int,
        val model: String,
        val temperature: Float,
        val maxTokens: Int,
        val autoProvider: Boolean
    )

    fun coerceTemperature(raw: Float): Float {
        if (raw.isNaN()) return DEFAULT_TEMPERATURE
        val clamped = raw.coerceIn(MIN_TEMPERATURE, MAX_TEMPERATURE)
        return Math.round(clamped * 10f) / 10f
    }

    fun coerceTokens(raw: Int): Int = if (raw <= 0) DEFAULT_TOKENS else raw.coerceIn(MIN_TOKENS, MAX_TOKENS)

    /** Only [AUTO_PROVIDER] or a real provider index survives. */
    fun coerceProvider(raw: Int): Int =
        if (raw == AUTO_PROVIDER) AUTO_PROVIDER else AiProviders.normalize(raw)

    fun stepTemperature(current: Float, up: Boolean): Float =
        coerceTemperature(current + if (up) TEMPERATURE_STEP else -TEMPERATURE_STEP)

    fun stepTokens(current: Int, up: Boolean): Int {
        val base = coerceTokens(current)
        val next = base + if (up) TOKEN_STEP else -TOKEN_STEP
        return next.coerceIn(MIN_TOKENS, MAX_TOKENS)
    }

    fun profile(task: Int, selection: Selection, defaults: Defaults): Profile {
        val auto = coerceProvider(selection.provider) == AUTO_PROVIDER
        val provider = if (auto) AiProviders.normalize(defaults.provider) else AiProviders.normalize(selection.provider)
        val model = when {
            selection.model.isNotBlank() -> AiProviders.normalizeModelInput(selection.model)
            auto && defaults.model.isNotBlank() -> AiProviders.normalizeModelInput(defaults.model)
            else -> null
        } ?: AiProviders.defaultModel(provider)
        return Profile(
            task = AiTaskPolicy.normalize(task),
            provider = provider,
            model = model,
            temperature = coerceTemperature(selection.temperature),
            maxTokens = coerceTokens(selection.maxTokens),
            autoProvider = auto
        )
    }

    fun describe(profile: Profile): String =
        AiProviders.name(profile.provider) + " • " + profile.model +
            " • temp " + String.format(java.util.Locale.US, "%.1f", profile.temperature) +
            " • max " + profile.maxTokens + " tokens"

    fun describe(): String =
        "Temperature 0.0-1.0 (kam = sthir, zyada = creative) aur max tokens " +
            MIN_TOKENS + "-" + MAX_TOKENS + " ke beech rehte hain. Provider AUTO par chhodne se " +
            "main screen ka selected provider use hota hai."
}
