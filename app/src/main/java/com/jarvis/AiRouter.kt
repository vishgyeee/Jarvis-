package com.jarvis

import android.content.Context

/**
 * Chooses which provider/model a request should use, and what to try if the first one fails.
 *
 * The ordered list is computed from stored keys only — a provider without a key is never tried,
 * so a fallback cannot turn into a pointless network call. Kill-switch and cloud-consent checks
 * stay in [AiClient] / [SafetyCenter].
 */
object AiRouter {

    data class Route(
        val task: Int,
        val profile: AiModelPolicy.Profile,
        val providers: List<Int>
    )

    /**
     * [primary] is always first (even without a key, so the caller can explain what is missing);
     * [fallback] is appended only when it is set, differs, and actually has a key.
     */
    fun plan(primary: Int, fallback: Int, hasKey: (Int) -> Boolean): List<Int> {
        val first = AiProviders.normalize(primary)
        val result = mutableListOf(first)
        if (fallback != AiModelPolicy.AUTO_PROVIDER) {
            val second = AiProviders.normalize(fallback)
            if (second != first && hasKey(second)) result.add(second)
        }
        return result
    }

    fun route(context: Context, task: Int): Route {
        val normalizedTask = AiTaskPolicy.normalize(task)
        val profile = AiModelPolicy.profile(
            task = normalizedTask,
            selection = AiModelStore.selection(context, normalizedTask),
            defaults = AiModelStore.defaults(context)
        )
        val providers = plan(profile.provider, AiModelStore.fallback(context)) { index ->
            AiProviders.hasKey(context, index)
        }
        return Route(normalizedTask, profile, providers)
    }

    /** Model actually used for [provider] inside a route (a per-task model only fits its own provider). */
    fun modelFor(context: Context, route: Route, provider: Int): String =
        if (provider == route.profile.provider) route.profile.model else AiProviders.model(context, provider)

    fun describe(route: Route): String =
        AiModelPolicy.describe(route.profile) +
            if (route.providers.size > 1) " • fallback " + AiProviders.name(route.providers[1]) else ""

    fun describe(): String =
        "Primary provider fail hone par fallback provider try hota hai — sirf tab jab uski API key " +
            "saved ho. Kill switch active ho ya cloud AI consent off ho to koi bhi provider try nahi hota."
}
