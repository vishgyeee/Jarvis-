package com.jarvis

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.CalendarContract
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * The Jarvis control deck.
 *
 * Everything on this screen is built from [DashboardWidgets], so widgets can be hidden,
 * re-ordered and reached by voice ("dashboard kholo", "aaj ke tasks dikhao").
 * Data shown is read from the device (calendar, battery, network, storage) or from local
 * Jarvis state; sections that still need an integration say so instead of faking data.
 */
class DashboardActivity : Activity() {

    companion object {
        const val EXTRA_SECTION = "section"
        private const val REQUEST_CALENDAR = 21
    }

    private lateinit var scrollRoot: ScrollView
    private lateinit var widgetBox: LinearLayout
    private lateinit var statusLine: TextView
    private lateinit var liveLine: TextView
    private lateinit var themeButton: Jarvis3DButton
    private val sectionViews = mutableMapOf<String, View>()
    private var pendingSection: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        JarvisUi.applyTheme(AppSettings.isDarkTheme(this))
        val context = this
        val animations = AppSettings.areAnimationsEnabled(context)
        val column = JarvisUi.column(context)

        column.addView(JarvisUi.title(context, "J.A.R.V.I.S"))
        column.addView(JarvisUi.caption(context, "CONTROL DECK  •  LOCAL FIRST"))

        val hero = JarvisRadarView(context, animations).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, JarvisUi.dp(context, 190)
            )
        }
        column.addView(hero)

        liveLine = JarvisUi.body(context, "")
        column.addView(liveLine)

        statusLine = JarvisUi.body(context, "")
        column.addView(statusLine)

        val controls = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        themeButton = JarvisUi.actionButton(context, themeLabel(), "Dark / light", JarvisUi.ACCENT, animations) {
            AppSettings.setDarkTheme(context, !AppSettings.isDarkTheme(context))
            // Palette change needs a rebuild of the whole screen.
            recreate()
        }
        controls.addView(themeButton, LinearLayout.LayoutParams(0, JarvisUi.dp(context, 58), 1f))
        val customize = JarvisUi.actionButton(context, "WIDGETS", "Add / remove / reorder", JarvisUi.ACCENT_SOFT, animations) {
            showCustomize()
        }
        controls.addView(customize, LinearLayout.LayoutParams(0, JarvisUi.dp(context, 58), 1f))
        column.addView(controls)

        widgetBox = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        column.addView(widgetBox)

        val page = JarvisUi.screen(context, column)
        scrollRoot = page as? ScrollView ?: ScrollView(context)
        setContentView(page)

        pendingSection = intent?.getStringExtra(EXTRA_SECTION)
        rebuildWidgets()
        refreshHeader()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingSection = intent?.getStringExtra(EXTRA_SECTION)
        rebuildWidgets()
    }

    override fun onResume() {
        super.onResume()
        rebuildWidgets()
        refreshHeader()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CALENDAR) {
            val granted = grantResults.isNotEmpty() &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED
            JarvisUi.toast(
                this,
                if (granted) "Calendar permission mil gayi." else "Calendar permission nahi mili, Boss."
            )
            rebuildWidgets()
        }
    }

    private fun themeLabel(): String = if (AppSettings.isDarkTheme(this)) "THEME: DARK" else "THEME: LIGHT"

    private fun refreshHeader() {
        val context = this
        val now = Calendar.getInstance()
        val profile = Personality.fromIndex(AppSettings.personalityIndex(context))
        statusLine.text = if (AppSettings.isGreetingEnabled(context)) {
            Personality.greeting(profile, now.get(Calendar.HOUR_OF_DAY), null, now.get(Calendar.DAY_OF_YEAR))
        } else {
            "Jarvis ready hai. Bolo kya karna hai."
        }

        val stopped = SafetyCenter.isKillSwitchActive(context)
        val listening = JarvisService.isRunning
        val state = when {
            stopped -> "STOPPED (emergency stop)"
            listening -> "LISTENING (background voice on)"
            else -> "IDLE (mic se bolo ya button dabao)"
        }
        val cloud = if (SafetyCenter.isCloudAiAllowed(context)) "cloud AI ON" else "cloud AI OFF"
        liveLine.text = "Jarvis: " + state + " • " + cloud + " • " + profile.label
    }

    // ---------------------------------------------------------------- widgets

    private fun rebuildWidgets() {
        widgetBox.removeAllViews()
        sectionViews.clear()
        val context = this
        val order = AppSettings.widgetOrder(context)
        val hidden = AppSettings.hiddenWidgets(context)
        val visible = DashboardWidgets.visibleInOrder(order, hidden)

        if (visible.isEmpty()) {
            widgetBox.addView(JarvisUi.panel(context).apply {
                addView(JarvisUi.body(context, "Saare widgets hidden hain. WIDGETS button se kam se kam ek on karo."))
            })
        }
        visible.forEach { widget ->
            val view = when (widget) {
                DashboardWidgets.Widget.TASKS -> tasksWidget()
                DashboardWidgets.Widget.CALENDAR -> calendarWidget()
                DashboardWidgets.Widget.EMAIL -> emailWidget()
                DashboardWidgets.Widget.WEATHER -> weatherWidget()
                DashboardWidgets.Widget.SYSTEM -> systemWidget()
                DashboardWidgets.Widget.JARVIS -> jarvisWidget()
                DashboardWidgets.Widget.VOICE -> voiceWidget()
                DashboardWidgets.Widget.ACTIONS -> actionsWidget()
                DashboardWidgets.Widget.FEEDBACK -> feedbackWidget()
                DashboardWidgets.Widget.ACTIVITY -> activityWidget()
            }
            sectionViews[widget.section] = view
            widgetBox.addView(view)
            widgetBox.addView(JarvisUi.gap(context, 6))
        }
        revealPendingSection()
    }

    private fun widgetCard(title: String): LinearLayout {
        val context = this
        return JarvisUi.panel(context).apply {
            addView(JarvisUi.heading(context, title))
        }
    }

    private fun tasksWidget(): LinearLayout {
        val context = this
        val card = widgetCard("AAJ KE TASKS / REMINDERS")
        val reminders = readReminders()
        if (reminders.isEmpty()) {
            card.addView(JarvisUi.body(context, "Koi reminder scheduled nahi hai. Bolo: \"10 minute baad paani peena reminder lagao\"."))
        } else {
            val text = StringBuilder()
            reminders.take(6).forEach { (at, message) ->
                text.appendLine(formatWhen(at) + " — " + message)
            }
            card.addView(JarvisUi.body(context, text.toString().trim()))
        }
        card.addView(JarvisUi.plainButton(context, "Naya reminder (voice)") {
            startActivity(Intent(context, MainActivity::class.java))
        })
        return card
    }

    private fun readReminders(): List<Pair<Long, String>> {
        return try {
            val prefs = EncryptedSharedPreferences.create(
                this, "jarvis_secure",
                MasterKey.Builder(this).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
            val array = JSONArray(prefs.getString("scheduled_reminders", "[]") ?: "[]")
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val at = item.optLong("at", 0L)
                val message = item.optString("message", "").ifBlank { "Reminder" }
                at to message
            }.sortedBy { it.first }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun formatWhen(millis: Long): String = try {
        SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()).format(Date(millis))
    } catch (_: Exception) {
        "?"
    }

    private fun calendarWidget(): LinearLayout {
        val context = this
        val card = widgetCard("CALENDAR (AAJ)")
        if (!CalendarReader.hasPermission(context)) {
            card.addView(JarvisUi.body(context,
                "Calendar padhne ke liye READ_CALENDAR permission chahiye. Jarvis sirf aaj ke events " +
                    "padhta hai, kuch bhejta nahi."
            ))
            card.addView(JarvisUi.plainButton(context, "Calendar permission do") {
                requestPermissions(arrayOf(Manifest.permission.READ_CALENDAR), REQUEST_CALENDAR)
            })
            return card
        }
        val events = CalendarReader.today(context)
        card.addView(JarvisUi.body(context,
            if (events.isEmpty()) "Aaj koi event nahi hai."
            else events.joinToString("\n") { CalendarReader.describe(it) }
        ))
        card.addView(JarvisUi.plainButton(context, "Calendar app kholo") {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, CalendarContract.CONTENT_URI))
            } catch (_: Exception) {
                JarvisUi.toast(context, "Calendar app nahi mila.")
            }
        })
        return card
    }

    private fun emailWidget(): LinearLayout {
        val context = this
        val card = widgetCard("EMAIL / GMAIL")
        val snapshot = GmailAuth.snapshot(context)
        card.addView(JarvisUi.body(context, when {
            !snapshot.clientIdSaved ->
                "Gmail connect nahi hai. Aapke apne Google Cloud OAuth client ID se connect hota hai — " +
                    "bina uske main emails nahi padh sakta, isliye yahan jhoothi unread list nahi dikhata."
            !snapshot.connected ->
                "Client ID saved hai. Gmail connect karke OAuth consent do, phir unread yahan dikhega."
            else ->
                "Unread: " + snapshot.unread + " • " +
                    (snapshot.account.ifBlank { "connected" }) +
                    (if (snapshot.latest.isEmpty()) "" else "\n" + snapshot.latest.joinToString("\n"))
        }))
        card.addView(JarvisUi.plainButton(
            context,
            if (snapshot.connected) "GMAIL SCREEN" else "GMAIL SETUP"
        ) {
            startActivity(Intent(context, GmailActivity::class.java))
        })
        if (snapshot.connected) {
            card.addView(JarvisUi.plainButton(context, "SYNC NOW") { syncGmailWidget() })
        }
        return card
    }

    private fun syncGmailWidget() {
        JarvisUi.toast(this, "Inbox sync ho rahi hai…")
        Thread {
            try {
                GmailClient.sync(this)
                runOnUiThread { rebuildWidgets() }
            } catch (error: Exception) {
                runOnUiThread { JarvisUi.toast(this, error.message ?: "Sync fail ho gaya.") }
            }
        }.start()
    }

    private fun weatherWidget(): LinearLayout {
        val context = this
        val card = widgetCard("WEATHER")
        card.addView(JarvisUi.body(context,
            "Live weather ke liye ek weather provider (Step 12 integrations) chahiye. Abhi Google " +
                "weather khol deta hoon — koi fake temperature nahi dikhata."
        ))
        card.addView(JarvisUi.plainButton(context, "Weather kholo") {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(
                    "https://www.google.com/search?q=" + Uri.encode("weather")
                )))
            } catch (_: Exception) {
                JarvisUi.toast(context, "Browser nahi mila.")
            }
        })
        return card
    }

    private fun systemWidget(): LinearLayout {
        val context = this
        val card = widgetCard("SYSTEM STATUS")
        val status = SystemStatus.read(context)
        card.addView(JarvisUi.body(context,
            "Battery: " + (if (status.batteryPercent >= 0) status.batteryPercent.toString() + "%" else "unknown") +
                (if (status.charging) " (charging)" else "") +
                "\nNetwork: " + status.networkLabel + (if (status.online) " • online" else " • offline") +
                "\nStorage: " + SystemStatus.formatGb(status.freeStorageGb) + " GB free of " +
                SystemStatus.formatGb(status.totalStorageGb) + " GB"
        ))
        return card
    }

    private fun jarvisWidget(): LinearLayout {
        val context = this
        val card = widgetCard("JARVIS LIVE STATUS")
        val stopped = SafetyCenter.isKillSwitchActive(context)
        val listing = JarvisService.isRunning
        card.addView(JarvisUi.body(context,
            "State: " + when {
                stopped -> "STOPPED (emergency stop active)"
                listing -> "LISTENING (background voice service running)"
                else -> "IDLE"
            } +
                "\nBackground service: " + if (listing) "on" else "off" +
                "\nCloud AI consent: " + if (SafetyCenter.isCloudAiAllowed(context)) "ON" else "OFF" +
                "\nProvider: " + AiProviders.name(AiProviders.selected(context))
        ))
        return card
    }

    private fun voiceWidget(): LinearLayout {
        val context = this
        val card = widgetCard("VOICE & LANGUAGE")
        val mode = LanguagePolicy.fromIndex(AppSettings.languageMode(context))
        val voice = AppSettings.voiceName(context)
        val advice = BatteryGuard.advise(
            batteryPercent(), isCharging(), AppSettings.isBatterySaverEnabled(context)
        )
        card.addView(JarvisUi.body(context,
            "Language: " + mode.label +
                "\nVoice: " + voice.ifBlank {
                    "auto (" + VoicePicker.Gender.entries[AppSettings.voiceGender(context)].label + ")"
                } +
                "\nBattery: " + advice.message
        ))
        card.addView(JarvisUi.plainButton(context, "Voice settings") {
            startActivity(Intent(context, SettingsActivity::class.java))
        })
        return card
    }

    private fun actionsWidget(): LinearLayout {
        val context = this
        val animations = AppSettings.areAnimationsEnabled(context)
        val card = widgetCard("QUICK ACTIONS")
        card.addView(JarvisUi.actionButton(context, "ASK JARVIS", "Sawaal, command, voice", animations = animations) {
            startActivity(Intent(context, MainActivity::class.java))
        })
        if (SettingsBridge.isModuleEnabled(context, SettingsBridge.MODULE_ANALYSIS)) {
            card.addView(JarvisUi.actionButton(context, "AI ANALYSIS & PREDICTIONS", "Numbers, trends, text insight",
                0xFF59E4B8.toInt(), animations) {
                startActivity(Intent(context, AnalysisActivity::class.java))
            })
        }
        if (SettingsBridge.isModuleEnabled(context, SettingsBridge.MODULE_SIMULATION)) {
            card.addView(JarvisUi.actionButton(context, "SIMULATION SYSTEM", "Savings, EMI, trajectory",
                0xFFB78CFF.toInt(), animations) {
                startActivity(Intent(context, SimulatorActivity::class.java))
            })
        }
        if (SettingsBridge.isModuleEnabled(context, SettingsBridge.MODULE_ENGINEERING)) {
            card.addView(JarvisUi.actionButton(context, "ENGINEERING ASSISTANT", "Ohm's law, gears, RC, units",
                0xFFFFC46B.toInt(), animations) {
                startActivity(Intent(context, EngineeringActivity::class.java))
            })
        }
        card.addView(JarvisUi.actionButton(context, "FEATURE SETTINGS", "Personality, voice, learning",
            0xFF7FD8F0.toInt(), animations) {
            startActivity(Intent(context, SettingsActivity::class.java))
        })
        if (SettingsBridge.isModuleEnabled(context, SettingsBridge.MODULE_TOOLS)) {
            card.addView(JarvisUi.actionButton(context, "ALL TOOLS", "Advanced tools", animations = animations) {
                startActivity(Intent(context, AdvancedToolsActivity::class.java))
            })
        }
        val hiddenModules = SettingsBridge.moduleKeys().count { !SettingsBridge.isModuleEnabled(context, it) }
        if (hiddenModules > 0) {
            card.addView(JarvisUi.body(context,
                hiddenModules.toString() + " module Settings se off hai — wahan se on kar sakte ho."))
        }
        return card
    }

    private fun feedbackWidget(): LinearLayout {
        val context = this
        val card = widgetCard("FEEDBACK LEARNING")
        val summary = FeedbackStore.summary(context)
        card.addView(JarvisUi.body(context,
            if (summary.total == 0) {
                "Abhi koi rating nahi. Chat screen par jawab ke baad 👍 / 👎 dabao — data phone par hi rehta hai."
            } else {
                summary.helpfulPercent.toString() + "% helpful (" + summary.total + " ratings). " + summary.note
            }
        ))
        if (summary.total > 0) {
            card.addView(JarvisUi.plainButton(context, "Feedback data clear karo") {
                FeedbackStore.clear(context)
                rebuildWidgets()
            })
        }
        return card
    }

    private fun activityWidget(): LinearLayout {
        val context = this
        val card = widgetCard("RECENT ACTIVITY")
        val log = SafetyCenter.activityLog(context)
        card.addView(JarvisUi.body(context,
            if (log.isEmpty()) "Abhi koi activity record nahi hai." else log.takeLast(6).joinToString("\n")
        ))
        return card
    }

    // ------------------------------------------------------------ customise

    private fun showCustomize() {
        val context = this
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(JarvisUi.dp(context, 12), JarvisUi.dp(context, 8), JarvisUi.dp(context, 12), JarvisUi.dp(context, 8))
        }
        val dialog = AlertDialog.Builder(context)
            .setTitle("Dashboard widgets")
            .setView(ScrollView(context).apply { addView(column) })
            .setNegativeButton("CLOSE", null)
            .create()

        fun render() {
            column.removeAllViews()
            val order = AppSettings.widgetOrder(context)
            val hidden = AppSettings.hiddenWidgets(context)
            order.forEach { widget ->
                val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
                val check = CheckBox(context).apply {
                    text = widget.label
                    textSize = 13f
                    setTextColor(JarvisUi.TEXT)
                    isChecked = widget !in hidden
                    setOnCheckedChangeListener { _, checked ->
                        AppSettings.setHiddenWidgets(
                            context,
                            DashboardWidgets.setVisible(widget, checked, AppSettings.hiddenWidgets(context), order)
                        )
                        rebuildWidgets()
                    }
                }
                row.addView(check, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                row.addView(JarvisUi.plainButton(context, "↑") {
                    AppSettings.setWidgetOrder(context, DashboardWidgets.move(order, widget, up = true))
                    render()
                    rebuildWidgets()
                })
                row.addView(JarvisUi.plainButton(context, "↓") {
                    AppSettings.setWidgetOrder(context, DashboardWidgets.move(order, widget, up = false))
                    render()
                    rebuildWidgets()
                })
                column.addView(row)
            }
            column.addView(JarvisUi.plainButton(context, "Default layout par reset karo") {
                AppSettings.resetDashboardLayout(context)
                render()
                rebuildWidgets()
            })
        }

        render()
        dialog.setOnShowListener { Jarvis3DStyle.styleDialog(dialog) }
        dialog.show()
    }

    // ----------------------------------------------------------- section nav

    private fun revealPendingSection() {
        val section = pendingSection ?: return
        pendingSection = null
        val target = sectionViews[section]
        if (target == null) {
            val widget = DashboardWidgets.fromSection(section)
            if (widget != null) {
                JarvisUi.toast(this, widget.label + " widget abhi hidden hai. WIDGETS se on karo.")
            }
            return
        }
        scrollRoot.post {
            scrollRoot.smoothScrollTo(0, target.top)
        }
    }

    private fun batteryPercent(): Int = try {
        getSystemService(android.os.BatteryManager::class.java)
            ?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
    } catch (_: Exception) {
        -1
    }

    private fun isCharging(): Boolean = try {
        getSystemService(android.os.BatteryManager::class.java)?.isCharging() ?: false
    } catch (_: Exception) {
        false
    }
}
