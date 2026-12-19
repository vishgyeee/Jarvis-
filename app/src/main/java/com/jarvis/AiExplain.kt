package com.jarvis

import android.app.Activity
import android.widget.LinearLayout

/**
 * "Explain this result with AI" block shared by the analysis, engineering and simulation screens.
 *
 * It is the real call-site for the per-task AI settings: each screen asks with its own task id, so
 * the model/temperature chosen for that task is what actually answers. Nothing is sent without
 * cloud-AI consent, an API key, and the kill switch being off.
 */
object AiExplain {

    fun attach(
        activity: Activity,
        column: LinearLayout,
        task: Int,
        label: String,
        result: () -> String
    ) {
        column.addView(JarvisUi.heading(activity, "AI SE SAMJHAO"))
        column.addView(JarvisUi.body(activity,
            "Optional: upar wala on-device result cloud AI se simple Hinglish mein samjhwao. " +
                "Iske liye Cloud AI consent aur API key chahiye — result ka text provider ko jayega. " +
                "Ye tab hi chalta hai jab aap button dabao."
        ))
        column.addView(JarvisUi.actionButton(
            activity,
            label,
            AiTaskPolicy.label(task) + " ka model use hoga",
            JarvisUi.ACCENT_SOFT
        ) {
            explain(activity, task, result())
        })
    }

    private fun explain(activity: Activity, task: Int, resultText: String) {
        val text = resultText.trim()
        if (text.isEmpty() || text.length < 12) {
            JarvisUi.toast(activity, "Pehle koi calculation chalao, phir AI se samjhao.")
            return
        }
        if (SafetyCenter.isKillSwitchActive(activity)) {
            JarvisUi.toast(activity, "Emergency stop active hai. Jab tak reset na karo, cloud AI band hai.")
            return
        }
        if (!SafetyCenter.isCloudAiAllowed(activity)) {
            SafetyCenter.record(activity, "AI_EXPLAIN_BLOCKED_NO_CLOUD_CONSENT")
            JarvisUi.toast(activity, "Cloud AI permission OFF hai. Main screen par consent ON karo.")
            return
        }
        val route = AiRouter.route(activity, task)
        if (!AiProviders.hasKey(activity, route.providers.first())) {
            JarvisUi.toast(activity, AiProviders.name(route.providers.first()) + " ki API key saved nahi hai.")
            return
        }
        val prompt = "Ye on-device result hai:\n" + text.take(2_500) +
            "\n\nIsko simple Hinglish mein 4-5 short points mein samjhao: kya matlab nikla, kaun si " +
            "assumption lagayi gayi, kya limit hai, aur user aage kya kar sakta hai. Naye numbers ya " +
            "facts invent mat karo; jo result mein nahi hai use na batao."
        SafetyCenter.record(activity, "AI_EXPLAIN_REQUESTED")
        val activityRef = activity
        Thread {
            try {
                val reply = AiClient.ask(activityRef, prompt, emptyList(), null, task)
                activityRef.runOnUiThread {
                    JarvisUi.dialog(activityRef, "AI explanation", reply.take(4_000))
                }
            } catch (error: Exception) {
                val message = error.message ?: "AI se jawab nahi mila."
                activityRef.runOnUiThread { JarvisUi.toast(activityRef, message) }
            }
        }.start()
    }
}
