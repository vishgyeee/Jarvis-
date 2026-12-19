package com.jarvis

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Calendar

/**
 * The modern Jarvis control deck: hologram hero, live status cards, 3D action buttons,
 * local feedback summary and the most recent safety-log entries.
 */
class DashboardActivity : Activity() {

    private lateinit var statsRow: LinearLayout
    private lateinit var feedbackPanel: LinearLayout
    private lateinit var activityPanel: TextView
    private lateinit var statusLine: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val context = this
        val animations = AppSettings.areAnimationsEnabled(context)
        val column = JarvisUi.column(context)

        column.addView(JarvisUi.title(context, "J.A.R.V.I.S"))
        column.addView(JarvisUi.caption(context, "CONTROL DECK  •  LOCAL FIRST"))

        val hero = JarvisRadarView(context, animations).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, JarvisUi.dp(context, 210)
            )
        }
        column.addView(hero)

        statusLine = JarvisUi.body(context, "")
        statusLine.setTextColor(Color.WHITE)
        column.addView(statusLine)

        column.addView(JarvisUi.heading(context, "LIVE STATUS"))
        statsRow = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        column.addView(statsRow)

        column.addView(JarvisUi.heading(context, "QUICK ACTIONS"))
        column.addView(JarvisUi.actionButton(context, "ASK JARVIS", "Sawaal, command, voice", animations = animations) {
            startActivity(Intent(context, MainActivity::class.java))
        })
        column.addView(JarvisUi.actionButton(context, "AI ANALYSIS & PREDICTIONS", "Numbers, trends, text insight",
            0xFF59E4B8.toInt(), animations) {
            startActivity(Intent(context, AnalysisActivity::class.java))
        })
        column.addView(JarvisUi.actionButton(context, "SIMULATION SYSTEM", "Savings, EMI, trajectory",
            0xFFB78CFF.toInt(), animations) {
            startActivity(Intent(context, SimulatorActivity::class.java))
        })
        column.addView(JarvisUi.actionButton(context, "ENGINEERING ASSISTANT", "Ohm's law, gears, RC, units",
            0xFFFFC46B.toInt(), animations) {
            startActivity(Intent(context, EngineeringActivity::class.java))
        })
        column.addView(JarvisUi.actionButton(context, "FEATURE SETTINGS", "Personality, learning, 3D UI",
            0xFF7FD8F0.toInt(), animations) {
            startActivity(Intent(context, SettingsActivity::class.java))
        })
        column.addView(JarvisUi.actionButton(context, "ALL TOOLS", "Purane advanced tools", animations = animations) {
            startActivity(Intent(context, AdvancedToolsActivity::class.java))
        })

        column.addView(JarvisUi.heading(context, "FEEDBACK LEARNING"))
        feedbackPanel = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        column.addView(feedbackPanel)

        column.addView(JarvisUi.heading(context, "RECENT ACTIVITY"))
        activityPanel = JarvisUi.body(context, "")
        column.addView(JarvisUi.panel(context).apply { addView(activityPanel) })

        setContentView(JarvisUi.screen(context, column))
        refresh()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val context = this
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
        val profile = Personality.fromIndex(AppSettings.personalityIndex(context))
        val greeting = if (AppSettings.isGreetingEnabled(context)) {
            Personality.greeting(profile, hour, null, day)
        } else {
            "Jarvis ready hai. Bolo kya karna hai."
        }
        statusLine.text = greeting + "\nPersonality: " + profile.label

        statsRow.removeAllViews()
        val memoryCount = LongTermMemory.all(context).size
        val summary = FeedbackStore.summary(context)
        val providerName = AiProviders.name(AiProviders.selected(context))
        val cloud = if (SafetyCenter.isCloudAiAllowed(context)) "ON" else "OFF"
        val stopped = SafetyCenter.isKillSwitchActive(context)

        statsRow.addView(JarvisUi.statCard(
            context, "LOCAL MEMORY", "$memoryCount facts",
            "Encrypted on this device only"
        ))
        statsRow.addView(JarvisUi.gap(context, 8))
        statsRow.addView(JarvisUi.statCard(
            context, "FEEDBACK", if (summary.total == 0) "No ratings" else summary.helpfulPercent.toString() + "% helpful",
            if (summary.total == 0) "Thumbs se sikho" else summary.total.toString() + " ratings stored locally"
        ))
        statsRow.addView(JarvisUi.gap(context, 8))
        statsRow.addView(JarvisUi.statCard(
            context, "CLOUD AI", cloud, providerName + " • " + AiProviders.model(context, AiProviders.selected(context))
        ))
        statsRow.addView(JarvisUi.gap(context, 8))
        statsRow.addView(JarvisUi.statCard(
            context, "SAFETY", if (stopped) "STOPPED" else "ARMED",
            if (stopped) "Emergency stop active" else "Approval gate ready"
        ))

        // Voice language, chosen voice and battery-aware listening state.
        val mode = LanguagePolicy.fromIndex(AppSettings.languageMode(context))
        val voice = AppSettings.voiceName(context)
        val battery = batteryAdvice()
        statsRow.addView(JarvisUi.gap(context, 8))
        statsRow.addView(JarvisUi.statCard(
            context, "VOICE", mode.label + " • " + battery.state.label,
            "Voice: " + voice.ifBlank { "auto (" + VoicePicker.Gender.entries[AppSettings.voiceGender(context)].label + ")" } +
                "\n" + battery.message
        ))

        feedbackPanel.removeAllViews()
        val feedbackCard = JarvisUi.panel(context)
        feedbackCard.addView(JarvisUi.body(context,
            if (summary.total == 0) {
                "Abhi koi rating nahi hai. Main screen par jawab ke baad 👍 / 👎 dabao — " +
                    "sirf local android preferences mein save hota hai, kahin upload nahi hota."
            } else {
                summary.helpfulPercent.toString() + "% jawab helpful lage (" + summary.total + " ratings). " + summary.note
            }
        ))
        feedbackPanel.addView(feedbackCard)
        if (summary.total > 0) {
            feedbackPanel.addView(JarvisUi.plainButton(context, "Clear feedback data") {
                FeedbackStore.clear(context)
                refresh()
                JarvisUi.toast(context, "Feedback data clear ho gaya.")
            })
        }

        val log = SafetyCenter.activityLog(context)
        activityPanel.text = if (log.isEmpty()) {
            "Abhi koi activity record nahi hai."
        } else {
            log.takeLast(6).joinToString("\n")
        }
    }

    private fun batteryAdvice(): BatteryGuard.Advice {
        val manager = getSystemService(android.os.BatteryManager::class.java)
        val percent = try {
            manager?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        } catch (_: Exception) {
            -1
        }
        val charging = try {
            manager?.isCharging() ?: false
        } catch (_: Exception) {
            false
        }
        return BatteryGuard.advise(percent, charging, AppSettings.isBatterySaverEnabled(this))
    }
}
