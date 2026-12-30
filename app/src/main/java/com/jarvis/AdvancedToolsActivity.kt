package com.jarvis

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.net.NetworkInterface

class AdvancedToolsActivity : Activity() {
    private lateinit var status: TextView
    private val agentHandler = Handler(Looper.getMainLooper())
    private var agentRunToken = 0
    private var activeAgentGuard: AdvancedFeatureEngine.AgentRunGuard? = null
    private var waitingForAgentReturn = false
    private var pendingAgentContinuation: (() -> Unit)? = null
    private val pickDocument = 71
    private val requestVoiceRoutine = 72

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 36, 28, 28)
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        status = TextView(this).apply { text = "Jarvis Features & Tools — one unified feature list"; textSize = 18f }
        content.addView(status)
        addButton(content, "Long-term memory: add / view / delete") { memoryMenu() }
        addButton(content, "Digital Twin: profile & what-if simulation") { digitalTwin() }
        addButton(content, "Autonomous Agent: plan, run safe steps, or cancel") { taskPlanner() }
        addButton(content, "Multi-Agent Team: planner / researcher / checker") { multiAgent() }
        addButton(content, "Meeting Copilot: notes & action items") { meetingCopilot() }
        addButton(content, "Document Vault: import encrypted text file") { chooseDocument() }
        addButton(content, "Document Vault: search / open / delete") { vaultMenu() }
        addButton(content, "Scam & Phishing Guard: check text/link") { scamGuard() }
        addButton(content, "Deep Research: open web search") { research() }
        addButton(content, "Self-Healing: run local diagnostics") { diagnostics() }
        addButton(content, "Screen preview & exact-action approved tap") { screenControls() }
        addButton(content, "Screen understanding settings") {
            startActivity(Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        addButton(content, "GitHub Developer: open project (read-only)") {
            startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/vishgyeee/Jarvis-")))
        }
        addButton(content, "Local Privacy Center: data & cloud consent") { privacyCenter() }
        addButton(content, "Offline Mode: show available local tools") {
            showText("Offline tools", AdvancedFeatureEngine.offlineCapabilities().joinToString("\n• ", "• "))
        }
        addButton(content, "Voice-print security status") {
            showText("Voice security", "Voice-print matching is not enabled. Voice alone must never approve sensitive actions. Use Android device authentication for sensitive approvals.")
        }
        addButton(content, "Voice Workflow Builder: speak a routine") { startVoiceRoutineDraft() }
        addButton(content, "Quiet Hours: toggle 22:00–07:00") { quietHoursMenu() }
        addButton(content, "Customize Quiet Hours") { customizeQuietHours() }
        addButton(content, "Clear activity log") {
            AlertDialog.Builder(this).setMessage("Clear the local activity log?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Clear") { _, _ ->
                    SafetyCenter.clearActivityLog(this)
                    showText("Activity log", "Local activity log cleared.")
                }.showJarvis3D()
        }
        addButton(content, "Proactive Alerts: reminder status") {
            showText("Proactive alerts", "Local voice reminders and reboot recovery are enabled in code. Android battery rules and notification permission affect delivery.")
        }
        addButton(content, "Hinglish Voice status") {
            showText("Voice", "Hindi/English selection and speech interruption are available. True streaming Hinglish recognition and a low-power wake-word model are not implemented yet.")
        }
        addButton(content, "Safety Approval Gate: review protected actions") { safetyApprovalGate() }
        addButton(content, "Emergency Kill Switch: ON / OFF") { killSwitchMenu() }
        addButton(content, "View Activity Log") {
            showText("Activity log", SafetyCenter.activityLog(this).ifEmpty { listOf("No events yet") }.joinToString("\n"))
        }
        addButton(content, "Close") { finish() }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        Jarvis3DStyle.apply(root)
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        if (waitingForAgentReturn) {
            waitingForAgentReturn = false
            val continuation = pendingAgentContinuation
            pendingAgentContinuation = null
            if (continuation != null) {
                // Give the user time to see the running dialog and press Stop before another app opens.
                agentHandler.postDelayed({ continuation.invoke() }, 1800L)
            }
        }
    }

    private fun privacyCenter() {
        val cloudAllowed = SafetyCenter.isCloudAiAllowed(this)
        val memoryCount = LongTermMemory.all(this).size
        val documents = DocumentVault.list(this)
        val summary = "Local data on this device:\n" +
            "• Long-term memory facts: $memoryCount\n" +
            "• Encrypted vault documents: ${documents.size}\n" +
            "• Activity log entries: ${SafetyCenter.activityLog(this).size}\n" +
            "• Cloud AI sharing: ${if (cloudAllowed) "ON (consented)" else "OFF (default)"}\n\n" +
            "Memory, vault and profile data stay local unless you explicitly export or share them. " +
            "Cloud AI consent only controls provider requests; it does not mean other phone apps are monitored." +
            "\n\nVoice privacy: speech-to-text uses Android's configured speech-recognition service. Depending on your phone and provider, audio may be processed online. The Cloud AI switch does not control that speech-recognition service. Turn off Jarvis voice listening or revoke microphone permission when you do not want it listening."
        AlertDialog.Builder(this).setTitle("Local Privacy Center")
            .setMessage(summary)
            .setNeutralButton("Export summary") { _, _ ->
                val export = buildString {
                    appendLine("Jarvis local data export — metadata and memory only")
                    appendLine("Cloud AI consent: ${if (cloudAllowed) "ON" else "OFF"}")
                    appendLine()
                    appendLine("Long-term memory:")
                    LongTermMemory.all(this@AdvancedToolsActivity).forEach { appendLine("- $it") }
                    appendLine()
                    appendLine("Encrypted vault index (document contents not included):")
                    documents.forEach { appendLine("- ${it.name} (${it.size} bytes)") }
                }
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("Jarvis local data export", export))
                SafetyCenter.record(this, "LOCAL_PRIVACY_EXPORT_COPIED")
                Toast.makeText(this, "Memory and vault index copied. Handle clipboard carefully.", Toast.LENGTH_LONG).show()
            }
            .setNegativeButton("Close", null)
            .setPositiveButton(if (cloudAllowed) "Turn cloud AI OFF" else "Allow cloud AI") { _, _ ->
                val newValue = !cloudAllowed
                if (newValue) {
                    AlertDialog.Builder(this).setTitle("Allow cloud AI?")
                        .setMessage("Your prompts may be sent to the configured AI provider for a response. Do not include passwords, OTPs or private documents. You can turn this off later.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("I agree") { _, _ ->
                            SafetyCenter.setCloudAiAllowed(this, true)
                            showText("Cloud AI consent", "Cloud AI is ON. You can switch it OFF in Privacy Center.")
                        }.showJarvis3D()
                } else {
                    SafetyCenter.setCloudAiAllowed(this, false)
                    showText("Cloud AI consent", "Cloud AI is OFF. Online AI requests are blocked by the consent setting.")
                }
            }.showJarvis3D()
    }

    private fun startVoiceRoutineDraft() {
        val speech = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT,
                "Routine bolo: alarm, news ya calendar")
        }
        try {
            startActivityForResult(speech, requestVoiceRoutine)
        } catch (_: Exception) {
            showText("Voice workflow", "Is phone par speech recognition available nahi hai. Main screen se routine manually banao.")
        }
    }

    private fun reviewVoiceRoutine(spoken: String) {
        val draft = AdvancedFeatureEngine.parseVoiceRoutine(spoken)
        if (draft == null) {
            showText("Routine preview", "Supported steps nahi mile. Alarm, news ya calendar ka naam lekar dobara bolo.")
            return
        }
        val steps = listOfNotNull(
            if (draft.alarm) "Alarm list kholna" else null,
            if (draft.news) "Google News kholna" else null,
            if (draft.calendar) "Calendar planning draft kholna" else null
        )
        val nameInput = EditText(this).apply { hint = "Routine ka naam"; setText("Voice Routine") }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(this@AdvancedToolsActivity).apply {
                text = "Suni gayi command: $spoken\n\nPreview:\n• " + steps.joinToString("\n• ")
            })
            addView(nameInput)
        }
        AlertDialog.Builder(this).setTitle("Review voice routine")
            .setView(layout)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save routine") { _, _ ->
                val name = nameInput.text.toString().trim().take(60)
                if (name.isBlank()) {
                    showText("Not saved", "Routine ka naam likho.")
                    return@setPositiveButton
                }
                saveVoiceRoutine(name, draft.alarm, draft.news, draft.calendar)
            }.showJarvis3D()
    }

    private fun saveVoiceRoutine(name: String, alarm: Boolean, news: Boolean, calendar: Boolean) {
        val prefs = EncryptedSharedPreferences.create(
            this, "jarvis_secure",
            MasterKey.Builder(this).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
        val routines = try { org.json.JSONArray(prefs.getString("custom_routines", "[]") ?: "[]") }
            catch (_: Exception) { org.json.JSONArray() }
        val item = org.json.JSONObject().put("name", name)
            .put("alarm", alarm).put("news", news).put("calendar", calendar)
        var replaced = false
        for (i in 0 until routines.length()) {
            if (routines.optJSONObject(i)?.optString("name")?.equals(name, true) == true) {
                routines.put(i, item)
                replaced = true
                break
            }
        }
        if (!replaced) routines.put(item)
        prefs.edit().putString("custom_routines", routines.toString()).apply()
        SafetyCenter.record(this, "VOICE_WORKFLOW_SAVED")
        showText("Routine saved", "$name save ho gayi. Voice command se ise baad mein chala sakte ho. Calendar sirf draft kholega; save aap khud karoge.")
    }

    private fun killSwitchMenu() {
        val active = SafetyCenter.isKillSwitchActive(this)
        val title = if (active) "Emergency stop is ACTIVE" else "Turn on Emergency Kill Switch?"
        val message = if (active) {
            "Jarvis voice listening and command handling are blocked. Turning it off will only re-enable the app; it will not restart listening automatically."
        } else {
            "This stops Jarvis background voice listening and blocks command/cloud execution until you turn it off. Pending one-time approvals are cleared."
        }
        AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setNegativeButton("Cancel", null)
            .setPositiveButton(if (active) "Turn OFF" else "Turn ON") { _, _ ->
                SafetyCenter.setKillSwitch(this, !active)
                if (!active) {
                    stopService(Intent(this, JarvisService::class.java))
                    showText("Emergency stop", "Kill Switch ON. Voice service stopped. Turn it OFF manually to use Jarvis again.")
                } else {
                    showText("Emergency stop", "Kill Switch OFF. Jarvis is enabled, but background listening will not start automatically.")
                }
            }.showJarvis3D()
    }

    private fun addButton(parent: LinearLayout, label: String, action: () -> Unit) {
        parent.addView(Button(this).apply {
            text = label
            setOnClickListener { action() }
            Jarvis3DStyle.styleButton(this)
        })
    }

    private fun showText(title: String, message: String) {
        AlertDialog.Builder(this).setTitle(title).setMessage(message)
            .setPositiveButton("OK", null).showJarvis3D()
    }

    private fun prompt(title: String, hint: String, action: (String) -> Unit) {
        val input = EditText(this).apply { this.hint = hint }
        AlertDialog.Builder(this).setTitle(title).setView(input)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Continue") { _, _ -> action(input.text.toString()) }.showJarvis3D()
    }

    private fun memoryMenu() {
        val facts = LongTermMemory.all(this)
        val labels = facts.mapIndexed { i, fact -> "${i + 1}. $fact" }.toMutableList()
        labels.add("Add a memory")
        labels.add("Export memories to clipboard")
        labels.add("Import memories from text")
        labels.add("Set memory retention limit (" + LongTermMemory.retentionLimit(this) + " items)")
        labels.add("Clear all memories")
        AlertDialog.Builder(this).setTitle("Encrypted local memory")
            .setItems(labels.toTypedArray()) { _, index ->
                when {
                    index < facts.size -> AlertDialog.Builder(this)
                        .setTitle("Saved memory")
                        .setMessage(facts[index])
                        .setNegativeButton("Close", null)
                        .setNeutralButton("Edit") { _, _ ->
                            val input = EditText(this).apply { setText(facts[index]) }
                            AlertDialog.Builder(this).setTitle("Edit memory").setView(input)
                                .setNegativeButton("Cancel", null)
                                .setPositiveButton("Save") { _, _ ->
                                    val saved = LongTermMemory.update(this, index, input.text.toString())
                                    Toast.makeText(this, if (saved) "Memory updated" else "Invalid or duplicate memory", Toast.LENGTH_SHORT).show()
                                    memoryMenu()
                                }.showJarvis3D()
                        }
                        .setPositiveButton("Delete") { _, _ -> LongTermMemory.remove(this, index); memoryMenu() }.showJarvis3D()
                    index == facts.size -> prompt("Add memory", "Only add a fact you want saved") {
                        val added = LongTermMemory.add(this, it)
                        Toast.makeText(this, if (added) "Memory saved" else "Empty/already saved", Toast.LENGTH_SHORT).show()
                        memoryMenu()
                    }
                    index == facts.size + 1 -> {
                        val export = LongTermMemory.exportText(this)
                        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Jarvis memories", export))
                        Toast.makeText(this, "Memories copied. Clipboard may be visible to other apps.", Toast.LENGTH_LONG).show()
                        SafetyCenter.record(this, "LONG_TERM_MEMORY_EXPORTED")
                    }
                    index == facts.size + 2 -> {
                        val input = EditText(this).apply {
                            hint = "Paste one memory per line"
                            minLines = 4
                            gravity = android.view.Gravity.TOP
                        }
                        AlertDialog.Builder(this).setTitle("Import memories")
                            .setMessage("Only import text you trust. Duplicate entries are skipped; your selected limit of " + LongTermMemory.retentionLimit(this) + " memories is enforced.")
                            .setView(input)
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("Import") { _, _ ->
                                val added = LongTermMemory.importText(this, input.text.toString())
                                Toast.makeText(this, "$added new memory item(s) imported.", Toast.LENGTH_LONG).show()
                                memoryMenu()
                            }.showJarvis3D()
                    }
                    index == facts.size + 3 -> {
                        val limits = LongTermMemoryPolicy.RETENTION_LIMITS
                        val current = LongTermMemory.retentionLimit(this)
                        AlertDialog.Builder(this).setTitle("Memory retention limit")
                            .setSingleChoiceItems(limits.map { "$it memories" }.toTypedArray(),
                                limits.indexOf(current).coerceAtLeast(0)) { dialog, selected ->
                                val saved = LongTermMemory.setRetentionLimit(this, limits[selected])
                                dialog.dismiss()
                                Toast.makeText(this,
                                    if (saved) "Memory limit set to ${limits[selected]}" else "Could not update memory limit",
                                    Toast.LENGTH_SHORT).show()
                                memoryMenu()
                            }
                            .setNegativeButton("Cancel", null).showJarvis3D()
                    }
                    else -> AlertDialog.Builder(this).setMessage("Delete all saved long-term memories?")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Delete") { _, _ -> LongTermMemory.clear(this); Toast.makeText(this, "Memory cleared", Toast.LENGTH_SHORT).show(); memoryMenu() }.showJarvis3D()
                }
            }.setNegativeButton("Close", null).showJarvis3D()
    }
    private fun safetyApprovalGate() {
        val message = "Jarvis uses a deny-by-default gate for sensitive actions.\n\n" +
            "Approval required: messages, SMS/WhatsApp/email, calls, delete/share/upload, permissions, purchases/payments/transfers, trades, door/vehicle control, GitHub merge/publish, shell execution and screen taps.\n\n" +
            "The supported exact-action confirmation currently applies to a visible screen-label tap: Jarvis previews the screen, shows the exact label, asks for confirmation, then uses a short-lived one-time approval. Voice-triggered taps stay blocked.\n\n" +
            "Other sensitive actions are not silently executed; where a dedicated confirmation flow is not implemented, they remain blocked or open only a draft."
        AlertDialog.Builder(this).setTitle("Safety Approval Gate")
            .setMessage(message)
            .setNegativeButton("Close", null)
            .setPositiveButton("Review exact screen action") { _, _ -> screenControls() }
            .showJarvis3D()
        SafetyCenter.record(this, "SAFETY_GATE_STATUS_VIEWED")
    }

    private fun digitalTwin() {
        val prefs = EncryptedSharedPreferences.create(
            this, "jarvis_secure",
            MasterKey.Builder(this).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
        val profile = EditText(this).apply {
            hint = "Your own goals/preferences (optional)"
            setText(prefs.getString("profile", ""))
        }
        val income = EditText(this).apply {
            hint = "Monthly income (₹)"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val expense = EditText(this).apply {
            hint = "Monthly expenses (₹)"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val change = EditText(this).apply {
            hint = "Expense change (%) e.g. 10 or -5"
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_SIGNED or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val question = EditText(this).apply { hint = "What-if question (optional)" }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(profile); addView(income); addView(expense); addView(change); addView(question)
        }
        AlertDialog.Builder(this).setTitle("Digital Twin — budget scenario")
            .setMessage("Profile stays on this device. The calculation is simple arithmetic, not a prediction or financial advice.")
            .setView(layout).setNegativeButton("Cancel", null)
            .setPositiveButton("Save & calculate") { _, _ ->
                prefs.edit().putString("profile", profile.text.toString().take(1000)).apply()
                val result = AdvancedFeatureEngine.simulateBudget(
                    income.text.toString().toDoubleOrNull() ?: Double.NaN,
                    expense.text.toString().toDoubleOrNull() ?: Double.NaN,
                    change.text.toString().toDoubleOrNull() ?: Double.NaN
                )
                if (result == null) {
                    showText("Scenario not calculated", "Valid numbers are required. Expense change must be between -100% and 500%.")
                } else {
                    val comparisons = AdvancedFeatureEngine.compareBudgetScenarios(
                        income.text.toString().toDoubleOrNull() ?: Double.NaN,
                        expense.text.toString().toDoubleOrNull() ?: Double.NaN,
                        listOf(-10.0, 0.0, change.text.toString().toDoubleOrNull() ?: Double.NaN, 10.0)
                    )
                    val comparisonText = comparisons.joinToString("\n") {
                        "${it.expenseChangePercent}% expense change → monthly surplus ₹${"%.2f".format(it.projectedSurplus)}"
                    }
                    val answer = "Baseline monthly surplus: ₹${"%.2f".format(result.baselineSurplus)}\n" +
                        "Surplus after expense change: ₹${"%.2f".format(result.projectedSurplus)}\n" +
                        "Monthly difference: ₹${"%.2f".format(result.changeInSurplus)}\n" +
                        "Annualized difference: ₹${"%.2f".format(result.annualizedChange)}\n" +
                        "Projected surplus rate: ${"%.1f".format(result.projectedSurplusRatePercent)}% of income\n\n" +
                        "Comparison scenarios:\n${comparisonText}\n\n" +
                        "Assumption: income stays unchanged and only expenses change by the percentage entered. " +
                        "This is a transparent what-if calculation, not a forecast or recommendation.\n\n${question.text}"
                    showText("Digital Twin — scenario result", answer)
                }
                SafetyCenter.record(this, "DIGITAL_TWIN_BUDGET_SCENARIO")
            }.showJarvis3D()
    }

    private fun taskPlanner() {
        prompt("Autonomous Agent", "Try: open calendar then send message then open settings") { task ->
            val steps = AdvancedFeatureEngine.planTask(task)
            if (steps.isEmpty()) {
                showText("Autonomous Agent", "Task likho.")
                return@prompt
            }
            val safeSteps = AdvancedFeatureEngine.runnableAgentSteps(steps)
            val skippedCount = steps.size - safeSteps.size
            val details = steps.joinToString("\n") { step ->
                step.title + when {
                    safeSteps.contains(step) -> " [SAFE — WILL RUN]"
                    step.approvalRequired -> " [BLOCKED — APPROVAL REQUIRED]"
                    else -> " [UNSUPPORTED — SKIPPED]"
                }
            } + "\n\nSupported actions: open Calendar, Settings, Clock, Browser, Maps, and Calculator. Jarvis opens one app at a time; return to Jarvis before the next step. Sensitive and unknown actions are never run."
            AlertDialog.Builder(this)
                .setTitle("Review agent plan")
                .setMessage(details)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(if (safeSteps.isEmpty()) "Close" else "Run safe steps") { _, _ ->
                    if (safeSteps.isNotEmpty()) executeAgentSteps(safeSteps, skippedCount)
                }
                .showJarvis3D()
            SafetyCenter.record(this, "AGENT_PLAN_PREVIEW")
        }
    }

    private fun executeAgentSteps(steps: List<AdvancedFeatureEngine.PlanStep>, skipped: Int) {
        if (SafetyCenter.isKillSwitchActive(this)) {
            showText("Agent stopped", "Emergency Kill Switch active hai.")
            return
        }
        val token = ++agentRunToken
        val guard = AdvancedFeatureEngine.AgentRunGuard(token.toLong())
        activeAgentGuard = guard
        var index = 0
        var completed = 0
        val progress = TextView(this).apply { text = "Agent shuru ho raha hai..." }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Autonomous Agent running")
            .setView(progress)
            .setNegativeButton("Stop agent", null)
            .create()
        dialog.setOnShowListener {
            Jarvis3DStyle.styleDialog(dialog)
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener {
                guard.cancel()
                agentRunToken++
                agentHandler.removeCallbacksAndMessages(null)
                waitingForAgentReturn = false
                pendingAgentContinuation = null
                activeAgentGuard = null
                SafetyCenter.record(this, "AGENT_RUN_CANCELLED_BY_USER")
                dialog.dismiss()
                showText("Agent cancelled", "$completed safe step(s) complete hue. Baaki steps rok diye.")
            }
        }
        dialog.setCanceledOnTouchOutside(false)
        dialog.setOnCancelListener {
            if (agentRunToken == token) {
                guard.cancel()
                agentRunToken++
                agentHandler.removeCallbacksAndMessages(null)
                waitingForAgentReturn = false
                pendingAgentContinuation = null
                activeAgentGuard = null
                SafetyCenter.record(this, "AGENT_RUN_CANCELLED")
            }
        }
        dialog.show()

        fun runNext() {
            if (!dialog.isShowing) return
            val killSwitchActive = SafetyCenter.isKillSwitchActive(this)
            if (!guard.canContinue(agentRunToken.toLong(), killSwitchActive)) {
                guard.cancel()
                agentRunToken++
                waitingForAgentReturn = false
                pendingAgentContinuation = null
                activeAgentGuard = null
                SafetyCenter.record(this, if (killSwitchActive) "AGENT_RUN_STOPPED_BY_KILL_SWITCH" else "AGENT_RUN_STOPPED_STALE")
                dialog.dismiss()
                showText("Agent stopped", if (killSwitchActive) {
                    "$completed safe step(s) complete hue. Kill Switch active ho gaya."
                } else {
                    "$completed safe step(s) complete hue. Run cancel ya replace ho gaya."
                })
                return
            }
            if (index >= steps.size) {
                SafetyCenter.record(this, "AGENT_SAFE_TASK_COMPLETED")
                activeAgentGuard = null
                waitingForAgentReturn = false
                pendingAgentContinuation = null
                dialog.dismiss()
                showText("Agent complete", "$completed safe step(s) complete hue. $skipped sensitive/unsupported step(s) execute nahi kiye gaye.")
                return
            }
            val step = steps[index++]
            val intent = when (step.actionKey) {
                "OPEN_CALENDAR" -> Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)
                "OPEN_SETTINGS" -> Intent(android.provider.Settings.ACTION_SETTINGS)
                "OPEN_CLOCK" -> Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS)
                "OPEN_BROWSER" -> Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com"))
                "OPEN_MAPS" -> Intent(Intent.ACTION_VIEW, android.net.Uri.parse("geo:0,0?q=nearby places"))
                "OPEN_CALCULATOR" -> Intent(Intent.ACTION_MAIN).addCategory("android.intent.category.APP_CALCULATOR")
                else -> null
            }
            try {
                if (intent == null || step.approvalRequired ||
                    SafetyCenter.requiresApproval(step.actionKey.orEmpty())) {
                    SafetyCenter.record(this, "AGENT_STEP_BLOCKED_POLICY")
                    progress.text = "Blocked an action by policy. Moving to the next safe step..."
                    agentHandler.postDelayed({ runNext() }, 650L)
                } else {
                    waitingForAgentReturn = true
                    startActivity(intent)
                    completed++
                    SafetyCenter.record(this, "AGENT_SAFE_ACTION_${step.actionKey}")
                    progress.text = "Opened ${step.title}. Return to Jarvis to continue; tap Stop to cancel."
                    pendingAgentContinuation = { runNext() }
                }
            } catch (_: Exception) {
                waitingForAgentReturn = false
                pendingAgentContinuation = null
                SafetyCenter.record(this, "AGENT_SAFE_ACTION_FAILED")
                progress.text = "Could not open ${step.title}. Skipping to the next step..."
                agentHandler.postDelayed({ runNext() }, 650L)
            }
        }
        SafetyCenter.record(this, "AGENT_SAFE_TASK_STARTED")
        agentHandler.post { runNext() }
    }

    override fun onDestroy() {
        activeAgentGuard?.cancel()
        activeAgentGuard = null
        waitingForAgentReturn = false
        pendingAgentContinuation = null
        agentRunToken++
        agentHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun multiAgent() {
        prompt("Multi-Agent Team", "What should the team analyze?") { task ->
            val cleanTask = task.trim().take(300)
            if (cleanTask.isBlank()) {
                showText("Multi-Agent Team", "Pehle task ya research question likho.")
                return@prompt
            }
            val plan = AdvancedFeatureEngine.planTask(cleanTask)
            val preview = if (plan.isEmpty()) "Research question: $cleanTask" else
                plan.joinToString("\n") { step ->
                    step.title + if (step.approvalRequired) " [approval needed; not executed]" else " [planning only]"
                }
            AlertDialog.Builder(this)
                .setTitle("Review coordinated team plan")
                .setMessage(
                    "Planner: task ko bounded steps mein todhega.\n\n$preview\n\n" +
                        "Researcher: public Wikipedia aur Crossref records search karega.\n" +
                        "Checker: sources, uncertainty aur approval boundaries review karega.\n\n" +
                        "Research query internet par bheji jayegi. Koi phone action ya external action execute nahi hoga."
                )
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Start team") { _, _ ->
                    if (SafetyCenter.isKillSwitchActive(this)) {
                        showText("Multi-Agent Team blocked", "Emergency Stop active hai.")
                        return@setPositiveButton
                    }
                    SafetyCenter.record(this, "MULTI_AGENT_RESEARCH_STARTED")
                    status.text = "Multi-Agent Team: collecting public sources…"
                    Thread {
                        try {
                            val research = ResearchRepository.search(cleanTask)
                            val roles = AdvancedFeatureEngine.multiAgentBrief(cleanTask, research.sources)
                            val report = roles.entries.joinToString("\n\n") { "${it.key}:\n${it.value}" } +
                                "\n\nThis is one in-app orchestrated workflow, not three independent AI models."
                            runOnUiThread {
                                showResearchResults(research, report)
                                SafetyCenter.record(this, "MULTI_AGENT_RESEARCH_COMPLETED")
                            }
                        } catch (error: Exception) {
                            runOnUiThread {
                                val roles = AdvancedFeatureEngine.multiAgentBrief(cleanTask, emptyList())
                                showText(
                                    "Team research unavailable",
                                    roles.entries.joinToString("\n\n") { "${it.key}:\n${it.value}" } +
                                        "\n\nResearch error: ${error.message ?: "network or source unavailable"}"
                                )
                                SafetyCenter.record(this, "MULTI_AGENT_RESEARCH_FAILED")
                            }
                        }
                    }.start()
                }
                .showJarvis3D()
        }
    }

    private fun meetingCopilot() {
        prompt("Meeting notes", "Paste your notes; recording is not started") { notes ->
            val actions = AdvancedFeatureEngine.meetingActionItems(notes)
            showText("Meeting action items", if (actions.isEmpty()) "No obvious action items found.\n\nNotes are not uploaded." else actions.joinToString("\n• ", "• "))
            SafetyCenter.record(this, "MEETING_NOTES_PROCESSED")
        }
    }

    private fun scamGuard() {
        prompt("Scam / phishing check", "Paste suspicious message or URL; it will not be opened") { text ->
            val result = AdvancedFeatureEngine.assessScam(text)
            val indicators = result.indicators.ifEmpty { listOf("No obvious pattern matched. This does not prove the message is safe.") }
            showText(result.risk, indicators.joinToString("\n• ", "• ") + "\n\nNever share OTP, PIN or passwords. Check the sender through an official channel.")
            SafetyCenter.record(this, "SCAM_CHECK_COMPLETED")
        }
    }

    private fun research() {
        prompt("Deep Research", "Enter a research question (max 300 characters)") { query ->
            val cleanQuery = query.trim().take(300)
            val plan = AdvancedFeatureEngine.researchPlan(cleanQuery)
            if (plan.isEmpty()) {
                showText("Deep Research", "Pehle research question likho.")
                return@prompt
            }
            AlertDialog.Builder(this)
                .setTitle("Start Deep Research?")
                .setMessage(
                    "Question:\n$cleanQuery\n\nResearch checklist:\n• " +
                        plan.joinToString("\n• ") +
                        "\n\nJarvis up to 5 Wikipedia pages aur 5 Crossref records dhoondhega. Query internet par bheji jayegi."
                )
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Search sources") { _, _ ->
                    if (SafetyCenter.isKillSwitchActive(this)) {
                        showText("Deep Research blocked", "Emergency Stop active hai.")
                        return@setPositiveButton
                    }
                    SafetyCenter.record(this, "RESEARCH_SEARCH_STARTED")
                    status.text = "Deep Research: searching public sources…"
                    Thread {
                        try {
                            val result = ResearchRepository.search(cleanQuery)
                            runOnUiThread { showResearchResults(result) }
                        } catch (error: Exception) {
                            runOnUiThread {
                                showText("Research unavailable",
                                    (error.message ?: "Could not retrieve sources.") +
                                        "\n\nCheck internet connection and try again.")
                            }
                        }
                    }.start()
                }
                .showJarvis3D()
        }
    }

    private fun showResearchResults(result: ResearchRepository.Result, teamReport: String? = null) {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 24)
        }
        val scroll = ScrollView(this)
        val intro = TextView(this).apply {
            text = "Question: ${result.question}\nSources found: ${result.wikiCount} Wikipedia + ${result.paperCount} Crossref records\n\n${result.notice}\n"
            textSize = 14f
        }
        content.addView(intro)
        teamReport?.takeIf { it.isNotBlank() }?.let { report ->
            content.addView(TextView(this).apply {
                text = "\nCOORDINATED TEAM REVIEW\n$report\n"
                textSize = 14f
            })
        }
        result.sources.forEachIndexed { index, source ->
            val heading = TextView(this).apply {
                text = "\n${index + 1}. [${source.kind}]${if (source.published.isNotBlank()) " — ${source.published}" else ""}\n${source.title}\n"
                textSize = 17f
                setTypeface(null, android.graphics.Typeface.BOLD)
            }
            val summary = TextView(this).apply {
                text = source.snippet + "\n"
                textSize = 14f
            }
            val link = TextView(this).apply {
                text = source.url
                textSize = 13f
                setTextColor(android.graphics.Color.rgb(35, 105, 190))
                setOnClickListener {
                    startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(source.url)))
                }
            }
            content.addView(heading)
            content.addView(summary)
            content.addView(link)
        }
        if (result.sources.isEmpty()) {
            content.addView(TextView(this).apply { text = "No matching pages found." })
        }
        scroll.addView(content)
        val dialog = AlertDialog.Builder(this)
            .setTitle("Deep Research — ${result.sources.size} sources")
            .setView(scroll)
            .setPositiveButton("Done", null)
            .apply {
                if (result.sources.isNotEmpty()) {
                    setNeutralButton("Generate AI report") { _, _ -> confirmResearchSynthesis(result) }
                }
            }
            .showJarvis3D()
        SafetyCenter.record(this, "RESEARCH_RESULTS_SHOWN")
    }

    private fun confirmResearchSynthesis(result: ResearchRepository.Result) {
        if (SafetyCenter.isKillSwitchActive(this)) {
            showText("AI report blocked", "Emergency Stop active hai.")
            return
        }
        if (!SafetyCenter.isCloudAiAllowed(this)) {
            SafetyCenter.record(this, "RESEARCH_AI_BLOCKED_NO_CLOUD_CONSENT")
            showText("Cloud AI is OFF", "AI report banane ke liye pehle Main screen par Cloud AI consent ON karo. Source search alag se kaam karta hai.")
            return
        }
        // Research has its own task settings, so a long cited report can use a different model
        // than the quick chat replies.
        val route = AiRouter.route(this, AiTaskPolicy.RESEARCH)
        val provider = route.providers.first()
        val providerName = AiProviders.name(provider)
        val apiKey = AiProviders.key(this, provider)
        if (apiKey.isBlank()) {
            showText("API key missing", "Selected provider ($providerName) ki API key Main screen par save karo. API key report mein display nahi hogi.")
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Send sources to $providerName?")
            .setMessage(
                "AI report banane ke liye research question aur milne wale source titles, excerpts aur links selected cloud AI provider ko bheje jayenge. Passwords, OTP ya private documents include mat karo. Report ko original links se verify karna hoga."
            )
            .setNegativeButton("Cancel", null)
            .setPositiveButton("I agree — generate report") { _, _ ->
                if (SafetyCenter.isKillSwitchActive(this) || !SafetyCenter.isCloudAiAllowed(this)) {
                    showText("AI report blocked", "Safety setting badal gayi hai; request nahi bheji.")
                    return@setPositiveButton
                }
                SafetyCenter.record(this, "RESEARCH_AI_REPORT_SENT")
                status.text = "Deep Research: $providerName is preparing a cited report…"
                Thread {
                    try {
                        val report = ResearchRepository.synthesize(
                            result.question, result.sources, provider, apiKey,
                            AiRouter.modelFor(this@AdvancedToolsActivity, route, provider),
                            route.profile.temperature,
                            route.profile.maxTokens
                        )
                        AiClient.recordReplyUsage(
                            this@AdvancedToolsActivity,
                            AiTaskPolicy.RESEARCH,
                            provider,
                            ResearchRepository.buildSynthesisPrompt(result.question, result.sources).length,
                            report
                        )
                        runOnUiThread { showResearchReport(result, report) }
                    } catch (error: Exception) {
                        runOnUiThread {
                            showText("AI report unavailable",
                                (error.message ?: "Could not generate report.") +
                                    "\n\nCheck provider key, quota and internet connection.")
                        }
                    }
                }.start()
            }
            .showJarvis3D()
    }

    private fun showResearchReport(result: ResearchRepository.Result, report: String) {
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 24, 32, 24)
        }
        content.addView(TextView(this).apply {
            text = report
            textSize = 15f
            setTextIsSelectable(true)
        })
        content.addView(TextView(this).apply {
            text = "\n\nSources used (open to verify):"
            textSize = 16f
            setTypeface(null, android.graphics.Typeface.BOLD)
        })
        result.sources.forEachIndexed { index, source ->
            content.addView(TextView(this).apply {
                text = "[${index + 1}] ${source.title}\n${source.url}\n"
                textSize = 13f
                setTextColor(android.graphics.Color.rgb(35, 105, 190))
                setOnClickListener {
                    startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(source.url)))
                }
            })
        }
        val scroll = ScrollView(this).apply { addView(content) }
        AlertDialog.Builder(this).setTitle("Deep Research — AI report")
            .setView(scroll).setPositiveButton("Done", null).showJarvis3D()
        SafetyCenter.record(this, "RESEARCH_AI_REPORT_SHOWN")
    }

    private fun quietHoursMenu() {
        val enabled = QuietHours.isEnabled(this)
        val message = if (enabled) "Quiet hours are ON (22:00–07:00). Reminders will wait until 07:00." else
            "Quiet hours are OFF. Turn ON 22:00–07:00 quiet hours?"
        AlertDialog.Builder(this).setTitle("Proactive alert quiet hours")
            .setMessage(message)
            .setNegativeButton("Cancel", null)
            .setPositiveButton(if (enabled) "Turn off" else "Turn on") { _, _ ->
                QuietHours.set(this, !enabled, 22 * 60, 7 * 60)
                showText("Quiet hours", if (enabled) "Quiet hours turned off." else "Quiet hours enabled. Reminder notifications will be deferred during this window.")
            }.showJarvis3D()
    }

    private fun customizeQuietHours() {
        val savedStart = QuietHours.startMinute(this)
        val savedEnd = QuietHours.endMinute(this)
        android.app.TimePickerDialog(this, { _, startHour, startMinute ->
            val start = startHour * 60 + startMinute
            android.app.TimePickerDialog(this, { _, endHour, endMinute ->
                val end = endHour * 60 + endMinute
                if (start == end) {
                    showText("Quiet hours", "Start aur end time alag hone chahiye.")
                } else {
                    QuietHours.set(this, true, start, end)
                    showText("Quiet hours saved",
                        "Quiet hours ON: %02d:%02d se %02d:%02d tak. Is dauran local reminders defer honge."
                            .format(startHour, startMinute, endHour, endMinute))
                }
            }, savedEnd / 60, savedEnd % 60, true).apply { setOnShowListener { Jarvis3DStyle.styleDialog(this) } }.show()
        }, savedStart / 60, savedStart % 60, true).apply { setOnShowListener { Jarvis3DStyle.styleDialog(this) } }.show()
    }

    private fun diagnostics() {
        val connected = try { java.util.Collections.list(NetworkInterface.getNetworkInterfaces())?.any { it.isUp && !it.isLoopback } == true }
            catch (_: Exception) { false }
        val report = listOf(
            "Kill switch: ${if (SafetyCenter.isKillSwitchActive(this)) "ACTIVE" else "OFF"}",
            "Cloud AI consent: ${if (SafetyCenter.isCloudAiAllowed(this)) "ON" else "OFF"}",
            "Network interface: ${if (connected) "available" else "not detected"}",
            "Long-term memory items: ${LongTermMemory.all(this).size}",
            "Vault documents: ${DocumentVault.list(this).size}",
            "Recovery: bounded local checks only; no permissions or security settings changed."
        )
        showText("Self-healing diagnostics", report.joinToString("\n"))
        SafetyCenter.record(this, "SELF_DIAGNOSTICS_RUN")
    }

    private fun screenControls() {
        val service = JarvisAccessibilityService.instance
        if (service == null) {
            showText("Screen tools", "Pehle Android Accessibility Settings mein Jarvis service manually enable karo.")
            return
        }
        val packageName = service.activeAllowedPackage()
        if (packageName == null) {
            showText("Screen tools", "Active app is not in Jarvis's allowed-app list.")
            return
        }
        val screenText = service.readScreen().take(5000)
        val assessment = PromptInjectionShield.assess(screenText)
        val warning = if (assessment.suspicious) "\n\nPossible prompt-injection phrases: " + assessment.indicators.joinToString() else ""
        AlertDialog.Builder(this).setTitle("Current screen preview")
            .setMessage(PromptInjectionShield.asQuotedData("visible screen", screenText).take(6500) + warning)
            .setPositiveButton("Tap a visible text label") { _, _ ->
                prompt("Exact screen label", "Type the exact visible label to tap") { target ->
                    val clean = target.trim().take(120)
                    if (clean.isBlank()) return@prompt
                    val exactAction = "accessibility_tap:" + packageName + ":" + clean.lowercase(java.util.Locale.ROOT)
                    if (SafetyCenter.evaluate(this, exactAction) != SafetyCenter.Decision.REQUIRE_APPROVAL) {
                        showText("Blocked", "Safety policy did not allow this screen action.")
                        return@prompt
                    }
                    AlertDialog.Builder(this)
                        .setTitle("Confirm exact screen action")
                        .setMessage("Jarvis will tap only this visible label:\n\n" + clean + "\n\nCancel if the screen or target has changed.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Approve this tap") { _, _ ->
                            val token = SafetyCenter.issueOneTimeApproval(this, exactAction, true)
                            val approved = token != null && SafetyCenter.consumeOneTimeApproval(this, exactAction, token)
                            if (!approved) showText("Blocked", "Approval expired or could not be verified.")
                            else {
                                val ok = JarvisAccessibilityService.instance?.tapByText(clean, packageName) == true
                                SafetyCenter.record(this, if (ok) "APPROVED_ACCESSIBILITY_TAP" else "ACCESSIBILITY_TAP_TARGET_NOT_FOUND")
                                showText("Screen action", if (ok) "Approved tap performed on: " + clean else "Label not found; nothing tapped.")
                            }
                        }.showJarvis3D()
                }
            }
            .setNeutralButton("Long-press a visible label") { _, _ ->
                prompt("Exact screen label", "Type the exact visible label to long-press") { target ->
                    val clean = target.trim().take(120)
                    if (clean.isBlank()) return@prompt
                    val exactAction = "accessibility_long_press:" + packageName + ":" + clean.lowercase(java.util.Locale.ROOT)
                    if (SafetyCenter.evaluate(this, exactAction) != SafetyCenter.Decision.REQUIRE_APPROVAL) {
                        showText("Blocked", "Safety policy did not allow this long-press action.")
                        return@prompt
                    }
                    AlertDialog.Builder(this)
                        .setTitle("Confirm exact long-press")
                        .setMessage("Jarvis will long-press only this visible label:\\n\\n" + clean + "\\n\\nLong-press can open menus or reveal extra actions. Continue only if you recognise this target.")
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Approve this long-press") { _, _ ->
                            val token = SafetyCenter.issueOneTimeApproval(this, exactAction, true)
                            val approved = token != null && SafetyCenter.consumeOneTimeApproval(this, exactAction, token)
                            if (!approved) showText("Blocked", "Approval expired or could not be verified.")
                            else {
                                val ok = JarvisAccessibilityService.instance?.longPressByText(clean, packageName) == true
                                SafetyCenter.record(this, if (ok) "APPROVED_ACCESSIBILITY_LONG_PRESS" else "ACCESSIBILITY_LONG_PRESS_TARGET_NOT_FOUND")
                                showText("Screen action", if (ok) "Approved long-press performed on: " + clean else "No long-clickable target found; nothing held.")
                            }
                        }.showJarvis3D()
                }
            }
            .setNegativeButton("Close", null).showJarvis3D()
        SafetyCenter.record(this, "USER_INITIATED_SCREEN_PREVIEW")
    }
    private fun chooseDocument() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "text/plain"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivityForResult(intent, pickDocument)
    }

    @Deprecated("Legacy callback retained for minSdk compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == pickDocument && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            try {
                val entry = DocumentVault.importText(this, uri)
                showText("Vault saved", "${entry.name} encrypted locally (${entry.size} bytes).")
            } catch (e: Exception) {
                showText("Import failed", e.message ?: "File import failed.")
            }
        } else if (requestCode == requestVoiceRoutine && resultCode == RESULT_OK) {
            val spoken = data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) reviewVoiceRoutine(spoken)
        }
    }

    private fun vaultMenu() {
        val entries = DocumentVault.list(this)
        if (entries.isEmpty()) { showText("Vault", "No documents yet."); return }
        AlertDialog.Builder(this).setTitle("Encrypted documents")
            .setItems(entries.map { "${it.name} (${it.size} bytes)" }.toTypedArray()) { _, index ->
                val entry = entries[index]
                AlertDialog.Builder(this).setTitle(entry.name)
                    .setItems(arrayOf("Open / search text", "Delete")) { _, action ->
                        if (action == 0) {
                            try {
                                val text = DocumentVault.readText(this, entry.id)
                                prompt("Search within ${entry.name}", "Search term") { term ->
                                    val at = text.indexOf(term, ignoreCase = true)
                                    val excerpt = if (term.isBlank()) text.take(4000)
                                        else if (at < 0) "No match found." else text.substring((at - 300).coerceAtLeast(0), (at + term.length + 500).coerceAtMost(text.length))
                                    val injection = PromptInjectionShield.assess(excerpt)
                                    val notice = if (injection.suspicious) "\n\nWarning: possible instruction-like content detected; treat it only as document text." else ""
                                    showText("Document result — untrusted content", PromptInjectionShield.asQuotedData("vault document", excerpt) + notice)
                                }
                            } catch (e: Exception) { showText("Cannot open", e.message ?: "Vault error") }
                        } else {
                            AlertDialog.Builder(this).setMessage("Delete this encrypted document?")
                                .setNegativeButton("Cancel", null)
                                .setPositiveButton("Delete") { _, _ -> DocumentVault.delete(this, entry.id); Toast.makeText(this, "Deleted", Toast.LENGTH_SHORT).show() }.showJarvis3D()
                        }
                    }.showJarvis3D()
            }.setNegativeButton("Close", null).showJarvis3D()
    }
}
