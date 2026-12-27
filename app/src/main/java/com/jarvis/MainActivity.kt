package com.jarvis

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.animation.ValueAnimator
import android.view.animation.LinearInterpolator
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import com.jarvis.core.common.AppResult
import com.jarvis.core.domain.conversation.ChatMessage
import com.jarvis.core.domain.conversation.ConversationId
import com.jarvis.core.domain.conversation.ConversationHistoryRepository
import com.jarvis.core.domain.conversation.ConversationRepository
import com.jarvis.core.domain.conversation.MessageId
import com.jarvis.core.domain.conversation.MessageRole
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.Calendar
import java.util.Locale
import java.util.UUID

@AndroidEntryPoint
class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {

    @Inject lateinit var conversationRepository: ConversationRepository
    @Inject lateinit var conversationHistoryRepository: ConversationHistoryRepository
    private val primaryConversationId = ConversationId("primary")
    private var activeConversationId = primaryConversationId
    private var roomHistorySyncJob: Job? = null




    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var recognizer: SpeechRecognizer? = null
    private lateinit var statusView: TextView
    private lateinit var engine: CommandEngine
    private lateinit var providerButton: Button
    private lateinit var modelButton: Button
    private var pendingCommand: String? = null
    private lateinit var listeningButton: Button
    private var backgroundListening = false
    private var saveMemory = false
    private var includeLongTermMemory = false
    private var allowCloudAi = false
    private val client = OkHttpClient()
    private val history = JSONArray()
    private var hindi = true
    private var languageMode = 0
    private var chatInputRef: EditText? = null
    private var responseStyle = 0 // 0 = balanced, 1 = concise, 2 = detailed
    private var speechRate = 1.0f
    private var lastQuestion: String? = null
    private var lastAnswer: String? = null
    private var lastProvider = 0
    // 0 = Claude, 1 = Gemini, 2 = OpenRouter
    private var provider = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // App lock gate: the chat UI is never built before a successful unlock.
        if (AppLockManager.isLockRequired(this)) {
            startActivity(Intent(this, LockActivity::class.java))
            finish()
            return
        }
        tts = TextToSpeech(this, this)
        val prefs = securePrefs()
        activeConversationId = ConversationId(prefs.getString("active_conversation_id", "primary") ?: "primary")
        provider = AiProviders.selected(this)
        saveMemory = prefs.getBoolean("save_memory", false)
        includeLongTermMemory = prefs.getBoolean("include_long_term_memory_in_cloud", false)
        allowCloudAi = SafetyCenter.isCloudAiAllowed(this)
        hindi = prefs.getBoolean("hindi", true)
        languageMode = AppSettings.languageMode(this)
        responseStyle = prefs.getInt("response_style", 0).coerceIn(0, 2)
        speechRate = prefs.getFloat("speech_rate", 1.0f).coerceIn(0.75f, 1.25f)
        if (saveMemory) {
            try {
                val saved = JSONArray(prefs.getString("chat_history", "[]") ?: "[]")
                for (i in 0 until saved.length()) history.put(saved.getJSONObject(i))
            } catch (_: Exception) {
                prefs.edit().remove("chat_history").apply()
            }
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#040914"))
            setPadding(22, 28, 22, 28)
        }

        val title = TextView(this).apply {
            text = "J.A.R.V.I.S"
            textSize = 32f
            setTextColor(Color.parseColor("#00D4FF"))
            gravity = Gravity.CENTER
        }

        statusView = TextView(this).apply {
            text = if (AppSettings.isGreetingEnabled(this@MainActivity)) {
                val profile = Personality.fromIndex(AppSettings.personalityIndex(this@MainActivity))
                val now = Calendar.getInstance()
                Personality.greeting(profile, now.get(Calendar.HOUR_OF_DAY), null,
                    now.get(Calendar.DAY_OF_YEAR))
            } else {
                "Boss, mic dabao aur bolo."
            }
            textSize = 17f
            setTextColor(Color.WHITE)
            setPadding(0, 24, 0, 24)
        }
        val scroll = ScrollView(this).apply { addView(statusView) }

        providerButton = Button(this).apply {
            text = "Dimaag: " + providerName()
            setOnClickListener {
                provider = (provider + 1) % AiProviders.COUNT
                AiProviders.setSelected(this@MainActivity, provider)
                text = "Dimaag: " + providerName()
                if (::modelButton.isInitialized) {
                    modelButton.text = "AI model: " + AiProviders.model(this@MainActivity, provider)
                }
                statusView.text = "Ab " + providerName() + " use hoga, Boss. Model: " +
                    AiProviders.model(this@MainActivity, provider) + ". Neeche iski key daalo."
            }
        }

        modelButton = Button(this).apply {
            val self = this
            text = "AI model: " + AiProviders.model(this@MainActivity, provider)
            setOnClickListener {
                val input = EditText(this@MainActivity).apply {
                    hint = "Model ID"
                    setText(AiProviders.model(this@MainActivity, provider))
                }
                AlertDialog.Builder(this@MainActivity)
                    .setTitle(providerName() + " model ID")
                    .setMessage(
                        "Providers purane models band kar dete hain. Yahan naya model ID daal sakte ho. " +
                            "Default: " + AiProviders.defaultModel(provider)
                    )
                    .setView(input)
                    .setNegativeButton("Cancel", null)
                    .setNeutralButton("Default") { _, _ ->
                        AiProviders.resetModel(this@MainActivity, provider)
                        self.text = "AI model: " + AiProviders.model(this@MainActivity, provider)
                        statusView.text = "Model default par set ho gaya: " +
                            AiProviders.model(this@MainActivity, provider)
                    }
                    .setPositiveButton("Save") { _, _ ->
                        val saved = AiProviders.setModel(
                            this@MainActivity, provider, input.text.toString()
                        )
                        self.text = "AI model: " + AiProviders.model(this@MainActivity, provider)
                        statusView.text = if (saved)
                            "Model save ho gaya: " + AiProviders.model(this@MainActivity, provider)
                        else
                            "Model ID galat hai, Boss. Sirf letters, digits aur . _ / : - allowed hain."
                    }
                    .showJarvis3D()
            }
        }

        val keyBox = EditText(this).apply {
            hint = "Is provider ki API key daalo"
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val saveButton = Button(this).apply {
            text = "Key save karo"
            setOnClickListener {
                val k = keyBox.text.toString().trim()
                if (AiProviders.saveKey(this@MainActivity, provider, k)) {
                    keyBox.setText("")
                    statusView.text = providerName() + " ki key save ho gayi, Boss."
                } else {
                    statusView.text = "Key khaali hai ya usme spaces hain, Boss. Key dobara check karo."
                }
            }
        }

        val memoryToggle = CheckBox(this).apply {
            text = "Chat memory save karo"
            setTextColor(Color.WHITE)
            isChecked = saveMemory
            setOnCheckedChangeListener { _, enabled ->
                saveMemory = enabled
                prefs.edit().putBoolean("save_memory", enabled).apply()
                if (enabled) {
                    saveHistory()
                    startRoomHistorySync()
                    statusView.text = "Chat memory is device par save hogi."
                } else {
                    prefs.edit().remove("chat_history").apply()
                    while (history.length() > 0) history.remove(0)
                    clearRoomConversation()
                    statusView.text = "Saved chat memory hata di ja rahi hai."
                }
            }
        }

        val micButton = Button(this).apply {
            text = "🎤  Bolo"
            textSize = 20f
            setOnClickListener { startListening() }
        }

        backgroundListening = JarvisService.isRunning
        listeningButton = Button(this).apply {
            text = if (backgroundListening) "Background listening: ON" else "Background listening: OFF"
            setOnClickListener {
                if (backgroundListening) {
                    stopService(Intent(this@MainActivity, JarvisService::class.java))
                    backgroundListening = false
                    text = "Background listening: OFF"
                    statusView.text = "Background listening band kar di."
                } else {
                    requestBackgroundListening()
                }
            }
        }

        root.addView(title)

        val hero = JarvisCoreView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(228)
            ).apply { topMargin = dp(10); bottomMargin = dp(8) }
        }
        root.addView(hero)
        val tagline = TextView(this).apply {
            text = "PERSONAL AI  •  ALWAYS READY"
            textSize = 10f
            letterSpacing = 0.22f
            setTextColor(Color.parseColor("#55DFFF"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(14))
        }
        root.addView(tagline)

        val chatInput = EditText(this).apply {
            hint = "Sawaal ya command likho..."
            setHintTextColor(Color.GRAY)
            setTextColor(Color.WHITE)
            textSize = 16f
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE
            maxLines = 3
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#101D31"))
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.parseColor("#236A8B"))
            }
        }
        val sendTextButton = Button(this).apply {
            text = "Bhejo / command chalao"
            setOnClickListener {
                val question = chatInput.text.toString().trim()
                if (question.isEmpty()) {
                    statusView.text = "Boss, pehle apna sawaal ya command likho."
                } else {
                    chatInput.setText("")
                    statusView.text = "Aap: $question"
                    // Typed text goes through the same routing as voice: offline command first, then AI.
                    handleOrAsk(question)
                }
            }
        }
        val chatActions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val newChatButton = Button(this).apply {
            text = "＋ New Chat"
            setOnClickListener {
                createNewConversation()
                chatInput.setText("")
                chatInput.requestFocus()
            }
        }
        val historyButton = Button(this).apply {
            text = "Chat History"
            setOnClickListener { showConversationHistory() }
        }
        Jarvis3DStyle.styleButton(newChatButton)
        Jarvis3DStyle.styleButton(historyButton)
        chatActions.addView(newChatButton, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        chatActions.addView(historyButton, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        chatInputRef = chatInput
        root.addView(chatInput)
        root.addView(sendTextButton)
        root.addView(chatActions)

        // Feedback learning: two taps rate the last answer. Stored locally, never uploaded.
        val feedbackRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val helpfulButton = Button(this).apply {
            text = "👍 Helpful tha"
            setOnClickListener { recordFeedback(true) }
        }
        val notHelpfulButton = Button(this).apply {
            text = "👎 Theek nahi tha"
            setOnClickListener { recordFeedback(false) }
        }
        Jarvis3DStyle.styleButton(helpfulButton)
        Jarvis3DStyle.styleButton(notHelpfulButton)
        feedbackRow.addView(helpfulButton, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        feedbackRow.addView(notHelpfulButton, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(feedbackRow)
        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        val languageButton = Button(this).apply {
            text = languageButtonLabel()
            setOnClickListener {
                languageMode = (languageMode + 1) % LanguagePolicy.COUNT
                AppSettings.setLanguageMode(this@MainActivity, languageMode)
                hindi = languageMode != LanguagePolicy.indexOf(LanguagePolicy.Mode.ENGLISH)
                if (ttsReady) applyTtsLanguage()
                text = languageButtonLabel()
                statusView.text = languageButtonLabel() + "\n" +
                    LanguagePolicy.hint(LanguagePolicy.fromIndex(languageMode))
            }
        }

        val styleButton = Button(this).apply {
            text = "Jawab ka style: " + responseStyleName()
            setOnClickListener {
                responseStyle = (responseStyle + 1) % 3
                prefs.edit().putInt("response_style", responseStyle).apply()
                text = "Jawab ka style: " + responseStyleName()
                statusView.text = "Jarvis ka jawab dene ka style badal diya: " + responseStyleName()
            }
        }

        val notificationPermissionButton = Button(this).apply {
            text = "Reminder notifications permission"
            setOnClickListener {
                if (Build.VERSION.SDK_INT >= 33 &&
                    checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 3)
                } else {
                    statusView.text = "Reminder notifications permission pehle se allowed hai."
                }
            }
        }

        val routineButton = Button(this).apply {
            text = "Apni Routine banao"
            setOnClickListener { showRoutineBuilder() }
        }
        val manageRoutineButton = Button(this).apply {
            text = "Routines dekho / edit / delete"
            setOnClickListener { showRoutineManager() }
        }

        val speechRateButton = Button(this).apply {
            text = "Awaaz ki speed: " + speechRateName()
            setOnClickListener {
                speechRate = when {
                    speechRate < 0.9f -> 1.0f
                    speechRate < 1.1f -> 1.2f
                    else -> 0.85f
                }
                prefs.edit().putFloat("speech_rate", speechRate).apply()
                tts?.setSpeechRate(speechRate)
                text = "Awaaz ki speed: " + speechRateName()
                statusView.text = "Jarvis ki bolne ki speed badal di: " + speechRateName()
            }
        }

        val settingsPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(12), dp(18), dp(18))
            setBackgroundColor(Color.parseColor("#071426"))
        }
        settingsPanel.addView(providerButton)
        settingsPanel.addView(modelButton)
        settingsPanel.addView(languageButton)
        settingsPanel.addView(styleButton)
        settingsPanel.addView(speechRateButton)
        settingsPanel.addView(notificationPermissionButton)
        settingsPanel.addView(routineButton)
        settingsPanel.addView(manageRoutineButton)
        settingsPanel.addView(memoryToggle)
        val longTermMemoryCloudToggle = CheckBox(this).apply {
            text = "Include saved long-term facts in cloud AI chats (optional)"
            setTextColor(Color.WHITE)
            isChecked = includeLongTermMemory
            setOnCheckedChangeListener { _, enabled ->
                includeLongTermMemory = enabled
                prefs.edit().putBoolean("include_long_term_memory_in_cloud", enabled).apply()
                statusView.text = if (enabled)
                    "Saved facts may be sent to the selected cloud AI provider with your questions."
                else
                    "Saved facts will stay on this device and will not be added to cloud prompts."
            }
        }
        settingsPanel.addView(longTermMemoryCloudToggle)
        val clearMemoryButton = Button(this).apply {
            text = "Saved chat memory clear karo"
            setOnClickListener {
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Chat memory clear karein?")
                    .setMessage("Saved chat history is device se permanently clear ho jayegi. API keys aur baaki settings nahi hatengi.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Clear") { _, _ ->
                        while (history.length() > 0) history.remove(0)
                        prefs.edit().remove("chat_history").apply()
                        clearRoomConversation()
                        statusView.text = "Saved chat memory clear ki ja rahi hai."
                    }
                    .showJarvis3D()
            }
        }
        settingsPanel.addView(clearMemoryButton)

        val cloudConsent = CheckBox(this).apply {
            text = "Allow sending my questions to the selected cloud AI provider"
            setTextColor(Color.WHITE)
            isChecked = allowCloudAi
            setOnCheckedChangeListener { _, enabled ->
                allowCloudAi = enabled
                SafetyCenter.setCloudAiAllowed(this@MainActivity, enabled)
                statusView.text = if (enabled)
                    "Cloud AI permission ON. Questions may be sent to your selected provider."
                else
                    "Cloud AI permission OFF. Questions stay on this device and cloud requests are blocked."
            }
        }
        settingsPanel.addView(cloudConsent)

        val killSwitchButton = Button(this).apply {
            text = "EMERGENCY STOP — Jarvis band karo"
            setOnClickListener {
                SafetyCenter.setKillSwitch(this@MainActivity, true)
                recognizer?.cancel()
                tts?.stop()
                stopService(Intent(this@MainActivity, JarvisService::class.java))
                backgroundListening = false
                listeningButton.text = "Background listening: OFF"
                statusView.text = "Emergency stop active. Voice commands aur cloud AI requests blocked hain."
            }
        }
        settingsPanel.addView(killSwitchButton)

        val resumeButton = Button(this).apply {
            text = "Jarvis dobara chalu karo"
            setOnClickListener {
                SafetyCenter.setKillSwitch(this@MainActivity, false)
                statusView.text = "Jarvis re-enabled. Background listening alag se start karna hoga."
            }
        }
        settingsPanel.addView(resumeButton)

        val activityLogButton = Button(this).apply {
            text = "Activity Log dekho"
            setOnClickListener {
                val lines = SafetyCenter.activityLog(this@MainActivity)
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Jarvis Activity Log")
                    .setMessage(if (lines.isEmpty()) "Abhi koi activity record nahi hai."
                        else lines.joinToString("\n"))
                    .setNeutralButton("Clear log") { _, _ ->
                        SafetyCenter.clearActivityLog(this@MainActivity)
                        statusView.text = "Activity log clear kar diya."
                    }
                    .setPositiveButton("Close", null)
                    .showJarvis3D()
            }
        }
        settingsPanel.addView(activityLogButton)

        val advancedToolsButton = Button(this).apply {
            text = "JARVIS FEATURES — ALL TOOLS"
            setOnClickListener {
                startActivity(Intent(this@MainActivity, AdvancedToolsActivity::class.java))
            }
        }
        settingsPanel.addView(advancedToolsButton)

        settingsPanel.addView(keyBox)
        settingsPanel.addView(saveButton)

        val testAiButton = Button(this).apply {
            text = "AI connection test karo"
            setOnClickListener {
                val usedProvider = provider
                when {
                    !SafetyCenter.isCloudAiAllowed(this@MainActivity) ->
                        statusView.text = "Pehle cloud AI consent ON karo, Boss."
                    !AiProviders.hasKey(this@MainActivity, usedProvider) ->
                        statusView.text = providerName() + " ki key save karo, phir test karo."
                    else -> {
                        val label = AiProviders.name(usedProvider) + " (" +
                            AiProviders.model(this@MainActivity, usedProvider) + ")"
                        statusView.text = "Connection test: " + label + "..."
                        Thread {
                            val message = try {
                                AiClient.ask(this@MainActivity, "Reply with the single word: OK")
                                "Connection OK — $label jawab de raha hai."
                            } catch (e: Exception) {
                                "Connection fail: " + (e.message ?: "unknown error")
                            }
                            runOnUiThread { statusView.text = message }
                        }.start()
                    }
                }
            }
        }
        settingsPanel.addView(testAiButton)
        for (i in 0 until settingsPanel.childCount) {
            val child = settingsPanel.getChildAt(i)
            if (child is Button) {
                child.isAllCaps = false
                child.textSize = 14f
                child.setTextColor(Color.parseColor("#E8F8FF"))
                child.background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#15334B"), Color.parseColor("#102238"))
                ).apply {
                    cornerRadius = dp(15).toFloat()
                    setStroke(dp(1), Color.parseColor("#287FA0"))
                }
                child.setPadding(dp(14), dp(12), dp(14), dp(12))
            }
        }
        Jarvis3DStyle.apply(settingsPanel)
        val voiceSettingsButton = Button(this).apply {
            text = "🎙  VOICE & EMOTION SETTINGS"
            setOnClickListener {
                startActivity(Intent(this@MainActivity, SettingsActivity::class.java))
            }
        }
        root.addView(voiceSettingsButton)
        val dashboardButton = Button(this).apply {
            text = "🛰  CONTROL DECK — 3D DASHBOARD"
            setOnClickListener {
                startActivity(Intent(this@MainActivity, DashboardActivity::class.java))
            }
        }
        root.addView(dashboardButton)
        val featureSettingsButton = Button(this).apply {
            text = "🎛  FEATURE SETTINGS"
            setOnClickListener {
                startActivity(Intent(this@MainActivity, SettingsActivity::class.java))
            }
        }
        root.addView(featureSettingsButton)
        val cameraTextButton = Button(this).apply {
            text = "📷  CAMERA & TEXT SCAN"
            setOnClickListener {
                startActivity(Intent(this@MainActivity, CameraTextActivity::class.java))
            }
        }
        root.addView(cameraTextButton)
        val settingsButton = Button(this).apply {
            text = "⚙  SETTINGS"
            setOnClickListener {
                (settingsPanel.parent as? ViewGroup)?.removeView(settingsPanel)
                val settingsScroll = ScrollView(this@MainActivity).apply {
                    addView(settingsPanel)
                }
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("JARVIS SETTINGS")
                    .setView(settingsScroll)
                    .setNegativeButton("CLOSE", null)
                    .showJarvis3D()
            }
        }
        root.addView(settingsButton)
        root.addView(micButton)
        root.addView(listeningButton)

        for (i in 0 until root.childCount) {
            val child = root.getChildAt(i)
            if (child is Button) {
                child.isAllCaps = false
                child.textSize = 14f
                child.setTextColor(Color.parseColor("#E8F8FF"))
                child.background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#15334B"), Color.parseColor("#102238"))
                ).apply {
                    cornerRadius = dp(15).toFloat()
                    setStroke(dp(1), Color.parseColor("#287FA0"))
                }
                child.elevation = dp(5).toFloat()
                child.setPadding(dp(14), dp(12), dp(14), dp(12))
                (child.layoutParams as? LinearLayout.LayoutParams)?.let {
                    it.topMargin = dp(5); it.bottomMargin = dp(5)
                    child.layoutParams = it
                }
            }
        }
        val page = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(Color.parseColor("#040914"))
            addView(root)
        }
        Jarvis3DStyle.apply(page)
        setContentView(page)

        engine = CommandEngine(this, tts) { reply ->
            statusView.text = statusView.text.toString() + "\n\nJarvis: " + reply
        }
    }


    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun showRoutineManager() {
        val routines = readCustomRoutines()
        if (routines.length() == 0) {
            statusView.text = "Abhi koi saved routine nahi hai. Pehle Apni Routine banao."
            return
        }
        val names = Array(routines.length()) { i ->
            routines.optJSONObject(i)?.optString("name", "Unnamed") ?: "Unnamed"
        }
        AlertDialog.Builder(this)
            .setTitle("Apni saved routines")
            .setItems(names) { _, index ->
                val selected = routines.optJSONObject(index) ?: return@setItems
                AlertDialog.Builder(this)
                    .setTitle(selected.optString("name"))
                    .setItems(arrayOf("Edit", "Delete")) { _, action ->
                        if (action == 0) {
                            showRoutineBuilder(selected)
                        } else {
                            AlertDialog.Builder(this)
                                .setTitle("Routine delete karein?")
                                .setMessage("\"" + selected.optString("name") + "\" routine delete ho jayegi.")
                                .setNegativeButton("Cancel", null)
                                .setPositiveButton("Delete") { _, _ ->
                                    val latest = readCustomRoutines()
                                    for (i in latest.length() - 1 downTo 0) {
                                        if (latest.optJSONObject(i)?.optString("name")
                                                ?.equals(selected.optString("name"), true) == true) {
                                            latest.remove(i)
                                        }
                                    }
                                    securePrefs().edit()
                                        .putString("custom_routines", latest.toString()).apply()
                                    statusView.text = "Routine delete kar di: " + selected.optString("name")
                                }
                                .showJarvis3D()
                        }
                    }
                    .showJarvis3D()
            }
            .setNegativeButton("Close", null)
            .showJarvis3D()
    }

    private fun readCustomRoutines(): JSONArray = try {
        JSONArray(securePrefs().getString("custom_routines", "[]") ?: "[]")
    } catch (_: Exception) {
        JSONArray()
    }

    private fun showRoutineBuilder(existing: JSONObject? = null) {
        val nameInput = EditText(this).apply {
            hint = "Routine ka naam (jaise Study Time)"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.GRAY)
            existing?.let { setText(it.optString("name")) }
        }
        val alarm = CheckBox(this).apply {
            text = "Alarm list kholo"; setTextColor(Color.WHITE)
            isChecked = existing?.optBoolean("alarm") ?: false
        }
        val news = CheckBox(this).apply {
            text = "Google News kholo"; setTextColor(Color.WHITE)
            isChecked = existing?.optBoolean("news") ?: false
        }
        val calendar = CheckBox(this).apply {
            text = "Calendar planning draft kholo"; setTextColor(Color.WHITE)
            isChecked = existing?.optBoolean("calendar") ?: false
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 12, 40, 12)
            addView(nameInput)
            addView(alarm)
            addView(news)
            addView(calendar)
        }
        AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Nayi Routine banao" else "Routine edit karo")
            .setMessage("Naam likho aur jo steps chahiye select karo.")
            .setView(content)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Save") { _, _ ->
                val name = nameInput.text.toString().trim()
                if (name.isBlank() || !(alarm.isChecked || news.isChecked || calendar.isChecked)) {
                    statusView.text = "Routine save karne ke liye naam aur kam se kam ek step chuno."
                    return@setPositiveButton
                }
                val prefs = securePrefs()
                val routines = try {
                    JSONArray(prefs.getString("custom_routines", "[]") ?: "[]")
                } catch (_: Exception) { JSONArray() }
                val item = JSONObject()
                    .put("name", name)
                    .put("alarm", alarm.isChecked)
                    .put("news", news.isChecked)
                    .put("calendar", calendar.isChecked)
                var replaced = false
                for (i in 0 until routines.length()) {
                    if (routines.optJSONObject(i)?.optString("name")?.equals(name, true) == true ||
                        routines.optJSONObject(i)?.optString("name")?.equals(existing?.optString("name"), true) == true) {
                        routines.put(i, item)
                        replaced = true
                        break
                    }
                }
                if (!replaced) routines.put(item)
                prefs.edit().putString("custom_routines", routines.toString()).apply()
                statusView.text = "Routine saved: " + name + ". Voice command: Jarvis, routine " + name + " chalao."
            }
            .showJarvis3D()
    }

    private fun requestBackgroundListening() {
        if (SafetyCenter.isKillSwitchActive(this)) {
            statusView.text = "Emergency stop active hai. Pehle Jarvis ko dobara chalu karo."
            return
        }
        // Battery-aware gate: the service refuses to run always-listening on a near-empty battery.
        val advice = batteryAdvice()
        if (!advice.allowBackgroundListening) {
            statusView.text = advice.message +
                " Phone charge par lagao, ya Settings mein battery saver off karke dobara try karo."
            return
        }
        if (advice.state == BatteryGuard.State.SAVING) {
            statusView.text = advice.message
        }
        val needed = mutableListOf(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        val missing = needed.filter {
            checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            requestPermissions(missing.toTypedArray(), 2)
            return
        }
        startBackgroundListening()
    }

    /** Current battery advice for listening decisions (unknown level is treated as normal). */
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

    private fun startBackgroundListening() {
        if (SafetyCenter.isKillSwitchActive(this)) {
            statusView.text = "Emergency stop active hai. Pehle Jarvis ko dobara chalu karo."
            return
        }
        try {
            val intent = Intent(this, JarvisService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
            backgroundListening = true
            listeningButton.text = "Background listening: ON"
            statusView.text = "Background listening chalu hai. Band karne ke liye button ya notification ka Stop dabao."
        } catch (e: Exception) {
            backgroundListening = false
            listeningButton.text = "Background listening: OFF"
            statusView.text = "Listening start nahi hui: ${e.message}"
        }
    }

    private fun saveHistory() {
        if (!saveMemory) return
        securePrefs()
            .edit()
            .putString("chat_history", history.toString())
            .apply()
    }

    /**
     * Imports the encrypted legacy chat once, then makes Room the source of truth
     * for saved conversation history. Stable migration IDs make retries idempotent.
     */
    private fun startRoomHistorySync(conversationId: ConversationId = activeConversationId) {
        if (!saveMemory) return
        roomHistorySyncJob?.cancel()
        roomHistorySyncJob = lifecycleScope.launch {
            val prefs = securePrefs()
            if (!prefs.getBoolean("room_history_migrated_v1", false)) {
                val legacy = try {
                    JSONArray(prefs.getString("chat_history", "[]") ?: "[]")
                } catch (_: Exception) {
                    JSONArray()
                }
                val existing = conversationHistoryRepository.getMessages(primaryConversationId)
                val existingIds = (existing as? AppResult.Success)?.value
                    ?.map { it.id.value }?.toMutableSet() ?: mutableSetOf()
                var migrationComplete = existing is AppResult.Success
                for (index in 0 until legacy.length()) {
                    val item = legacy.optJSONObject(index) ?: continue
                    val content = item.optString("content").trim()
                    val role = when (item.optString("role").lowercase(Locale.ROOT)) {
                        "user" -> MessageRole.USER
                        "assistant" -> MessageRole.ASSISTANT
                        "system" -> MessageRole.SYSTEM
                        else -> continue
                    }
                    if (content.isBlank()) continue
                    val stableId = "legacy-$index"
                    if (stableId in existingIds) continue
                    val message = ChatMessage(
                        id = MessageId(stableId),
                        conversationId = primaryConversationId,
                        role = role,
                        content = content,
                        createdAtEpochMillis = System.currentTimeMillis() + index
                    )
                    when (conversationRepository.addMessage(message)) {
                        is AppResult.Success -> existingIds.add(stableId)
                        is AppResult.Failure -> migrationComplete = false
                    }
                }
                if (migrationComplete) {
                    prefs.edit().putBoolean("room_history_migrated_v1", true).apply()
                }
            }

            when (val result = conversationHistoryRepository.getMessages(conversationId)) {
                is AppResult.Success -> {
                    val recentMessages = result.value.takeLast(AiClient.MAX_HISTORY_MESSAGES)
                    while (history.length() > 0) history.remove(0)
                    recentMessages.forEach { message ->
                        history.put(
                            JSONObject()
                                .put("role", message.role.name.lowercase(Locale.ROOT))
                                .put("content", message.content)
                        )
                    }
                    // Restore conversational context as well as the visible transcript.
                    lastQuestion = recentMessages.lastOrNull { it.role == MessageRole.USER }?.content
                    lastAnswer = recentMessages.lastOrNull { it.role == MessageRole.ASSISTANT }?.content
                    if (recentMessages.isNotEmpty()) {
                        statusView.text = result.value.joinToString("\\n\\n") { message ->
                            val speaker = when (message.role) {
                                MessageRole.USER -> "Aap"
                                MessageRole.ASSISTANT -> "Jarvis"
                                MessageRole.SYSTEM -> "System"
                            }
                            "$speaker: ${message.content}"
                        }
                    }
                    saveHistory()
                }
                is AppResult.Failure -> {
                    statusView.text = statusView.text.toString() +
                        "\\n\\nSaved chat history load nahi ho paayi. Purani local copy abhi safe hai."
                }
            }
        }
    }

    /** Writes only when the user's on-device chat-memory setting is enabled. */
    private fun persistRoomMessage(role: MessageRole, content: String, conversationId: ConversationId = activeConversationId) {
        if (!saveMemory || content.isBlank()) return
        lifecycleScope.launch {
            roomHistorySyncJob?.join()
            val message = ChatMessage(
                id = MessageId(UUID.randomUUID().toString()),
                conversationId = conversationId,
                role = role,
                content = content,
                createdAtEpochMillis = System.currentTimeMillis()
            )
            when (conversationRepository.addMessage(message)) {
                is AppResult.Success -> Unit
                is AppResult.Failure -> {
                    statusView.text = statusView.text.toString() +
                        "\\n\\nChat is baar database mein save nahi ho paayi."
                }
            }
        }
    }

    /** Clearing memory removes both the encrypted compatibility copy and Room rows. */
    private fun clearRoomConversation() {
        lifecycleScope.launch {
            roomHistorySyncJob?.join()
            val ids = (conversationHistoryRepository.getConversationIds() as? AppResult.Success)?.value.orEmpty()
            var failed = false
            (ids + primaryConversationId).distinct().forEach { id ->
                if (conversationRepository.deleteConversation(id) is AppResult.Failure) failed = true
            }
            if (failed) {
                    statusView.text = statusView.text.toString() +
                        "\\n\\nDatabase history clear nahi ho paayi. Dobara try karein."
            }
        }
    }

    private fun createNewConversation() {
        activeConversationId = ConversationId(UUID.randomUUID().toString())
        securePrefs().edit().putString("active_conversation_id", activeConversationId.value).apply()
        while (history.length() > 0) history.remove(0)
        lastQuestion = null
        lastAnswer = null
        statusView.text = "Nayi chat shuru ho gayi. Purani chats History mein safe hain."
        saveHistory()
    }

    private fun showConversationHistory() {
        if (!saveMemory) {
            statusView.text = "Chat History ke liye Settings mein 'Chat memory save karo' ON karo."
            return
        }
        lifecycleScope.launch {
            when (val listed = conversationHistoryRepository.getConversationIds()) {
                is AppResult.Success -> {
                    val ids = listed.value
                    if (ids.isEmpty()) {
                        statusView.text = "Abhi koi saved chat nahi hai. New Chat se shuru karo."
                        return@launch
                    }
                    val labels = ids.map { id ->
                        val messages = (conversationHistoryRepository.getMessages(id) as? AppResult.Success)?.value.orEmpty()
                        val title = messages.firstOrNull { it.role == MessageRole.USER }?.content
                            ?.replace(Regex("\\s+"), " ")?.take(52)
                            ?.ifBlank { null } ?: "Chat ${id.value.take(8)}"
                        if (id == activeConversationId) "● $title (Current)" else title
                    }.toTypedArray()
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("Saved Chats")
                        .setItems(labels) { _, index -> switchConversation(ids[index]) }
                        .setNegativeButton("Close", null)
                        .showJarvis3D()
                }
                is AppResult.Failure -> statusView.text = "Chat History load nahi ho paayi."
            }
        }
    }

    private fun switchConversation(conversationId: ConversationId) {
        if (conversationId == activeConversationId) return
        activeConversationId = conversationId
        securePrefs().edit().putString("active_conversation_id", conversationId.value).apply()
        while (history.length() > 0) history.remove(0)
        lastQuestion = null
        lastAnswer = null
        statusView.text = "Chat load ho rahi hai..."
        startRoomHistorySync(conversationId)
    }

    private fun securePrefs() = EncryptedSharedPreferences.create(
        this,
        "jarvis_secure",
        MasterKey.Builder(this).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    private fun speechRateName(): String = when {
        speechRate < 0.9f -> "Slow"
        speechRate > 1.1f -> "Fast"
        else -> "Normal"
    }

    private fun responseStyleName(): String = when (responseStyle) {
        1 -> "Short"
        2 -> "Detailed"
        else -> "Balanced"
    }

    private fun providerName(): String = AiProviders.name(provider)

    private fun currentKey(): String = AiProviders.key(this, provider)

    private fun startListening() {
        if (SafetyCenter.isKillSwitchActive(this)) {
            statusView.text = "Emergency stop active hai. Pehle Jarvis ko dobara chalu karo."
            return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            statusView.text = "Is phone mein speech recognition nahi mila."
            return
        }
        tts?.stop()
        if (recognizer == null) {
            recognizer = SpeechRecognizer.createSpeechRecognizer(this)
            recognizer?.setRecognitionListener(listener)
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE,
                LanguagePolicy.recognitionTag(LanguagePolicy.fromIndex(languageMode))
            )
        }
        statusView.text = "Sun raha hoon..."
        recognizer?.startListening(intent)
    }

    override fun onRequestPermissionsResult(
        requestCode: Int, permissions: Array<String>, grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1 && grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startListening()
        } else if (requestCode == 2) {
            val audioGranted = checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
            if (audioGranted) startBackgroundListening()
            else statusView.text = "Background listening ke liye microphone permission zaroori hai."
        } else if (requestCode == 3) {
            val allowed = Build.VERSION.SDK_INT < 33 ||
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            statusView.text = if (allowed) "Reminder notifications allowed hain." else
                "Notifications allow nahi hui. Android Settings mein Jarvis notifications on kar sakte ho."
        } else if (requestCode == 4) {
            val command = pendingCommand
            pendingCommand = null
            val granted = checkSelfPermission(Manifest.permission.READ_CONTACTS) ==
                PackageManager.PERMISSION_GRANTED
            if (granted && command != null) {
                engine.handle(command)
            } else {
                statusView.text = "Contacts permission ke bina naam se call nahi kar sakta, Boss. " +
                    "Number bolo ya Settings mein permission do."
            }
        }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(p: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(v: Float) {}
        override fun onBufferReceived(b: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onPartialResults(p: Bundle?) {}
        override fun onEvent(e: Int, p: Bundle?) {}
        override fun onError(error: Int) {
            statusView.text = "Awaaz samajh nahi aayi (code $error). Dobara bolo."
        }
        override fun onResults(results: Bundle?) {
            val text = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
            if (text.isNullOrBlank()) {
                statusView.text = "Kuch sunai nahi diya. Dobara bolo."
            } else {
                if (text.equals("ruko", ignoreCase = true) ||
                    text.equals("रुको", ignoreCase = true) ||
                    text.equals("stop", ignoreCase = true)) {
                    tts?.stop()
                    statusView.text = "Theek hai, bolna rok diya."
                } else {
                    statusView.text = "Aap: $text"
                    // Voice se typing: the recognised sentence lands in the chat box and can be edited.
                    chatInputRef?.let { field ->
                        field.setText(text)
                        field.setSelection(field.text?.length ?: 0)
                    }
                    handleOrAsk(text)
                }
            }
        }
    }

    // Pehle built-in offline commands try karo; wo na mile to AI ko bhejo.
    private fun handleOrAsk(raw: String) {
        if (SafetyCenter.isKillSwitchActive(this)) {
            statusView.text = "Emergency stop active hai. Jarvis commands filhaal band hain."
            return
        }
        if (needsContactsPermission(raw.lowercase(Locale.ROOT))) {
            pendingCommand = raw
            requestPermissions(arrayOf(Manifest.permission.READ_CONTACTS), 4)
            return
        }
        if (engine.handle(raw)) return
        val smallTalk = ConversationManager.localIntent(raw)
        if (smallTalk != null) {
            val profile = Personality.fromIndex(AppSettings.personalityIndex(this))
            val now = Calendar.getInstance()
            val reply = ConversationManager.localReply(
                smallTalk, profile, now.get(Calendar.HOUR_OF_DAY), raw.length + smallTalk.ordinal
            )
            statusView.text = statusView.text.toString() + "\n\nJarvis: " + reply
            if (AppSettings.isTtsEnabled(this)) {
                speakOut(reply)
            }
            return
        }
        askAI(raw)
    }

    /** Records a thumbs up/down for the last answer and explains where it went. */
    private fun recordFeedback(helpful: Boolean) {
        val question = lastQuestion
        if (question.isNullOrBlank()) {
            statusView.text = statusView.text.toString() +
                "\n\nPehle koi sawaal poochho, phir feedback do."
            return
        }
        val stored = FeedbackStore.record(this, helpful, responseStyle, lastProvider, question)
        val message = if (stored) {
            "Feedback local save ho gaya (phone par hi). Settings se kabhi bhi clear kar sakte ho."
        } else {
            "Feedback learning OFF hai — Settings > Feedback learning ON karo."
        }
        statusView.text = statusView.text.toString() + "\n\n" + message
    }

    /** A call by contact name needs runtime Contacts permission before the engine runs. */
    private fun needsContactsPermission(text: String): Boolean {
        if (!text.contains("call")) return false
        if (text.any { it.isDigit() }) return false
        return checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED
    }

    private fun askAI(userText: String) {
        if (SafetyCenter.isKillSwitchActive(this)) {
            statusView.text = "Emergency stop active hai. Pehle Jarvis ko dobara chalu karo."
            return
        }
        if (!SafetyCenter.isCloudAiAllowed(this)) {
            statusView.text = "Cloud AI permission OFF hai. Consent checkbox ON karo tabhi question provider ko bheja jayega."
            SafetyCenter.record(this, "CLOUD_AI_REQUEST_BLOCKED")
            return
        }
        // Per-task routing: the chat task may have its own provider/model in AI model settings.
        val route = AiRouter.route(this, AiTaskPolicy.CHAT)
        val usedProvider = route.providers.first()
        val key = AiProviders.key(this, usedProvider)
        if (key.isEmpty()) {
            val reply = "Boss, " + providerName() + " ki API key nahi hai. Settings mein key daalo, " +
                "phir main har sawal ka jawab de paunga. Hisaab aur phone commands bina internet ke bhi chalte hain."
            statusView.text = statusView.text.toString() + "\n\nJarvis: " + reply
            speakOut(reply)
            return
        }
        statusView.text = statusView.text.toString() + "\n\nJarvis soch raha hai..."

        val rewrite = if (AppSettings.isConversationContextEnabled(this)) {
            ConversationManager.rewrite(userText, lastQuestion, lastAnswer)
        } else {
            ConversationManager.Rewrite(userText, false, "context off")
        }
        if (rewrite.usedContext) {
            statusView.text = statusView.text.toString() + "\n(pichle sawaal ke context ke saath bheja)"
        }
        lastQuestion = userText
        lastProvider = usedProvider

        history.put(JSONObject().put("role", "user").put("content", rewrite.text))
        while (history.length() > AiClient.MAX_HISTORY_MESSAGES) history.remove(0)
        saveHistory()
        val requestConversationId = activeConversationId
        persistRoomMessage(MessageRole.USER, rewrite.text, requestConversationId)

        val reading = if (AppSettings.isEmotionDetectionEnabled(this)) EmotionEngine.read(userText)
        else null
        val guidance = reading?.takeIf { it.emotion != EmotionEngine.Emotion.NEUTRAL }?.toneInstruction
        if (reading != null && reading.emotion != EmotionEngine.Emotion.NEUTRAL) {
            statusView.text = statusView.text.toString() + "\nTone: " +
                reading.emotion.label + " (" + reading.confidencePercent + "%) — " + reading.cue
        }
        // The shared client applies the task profile (model, temperature, max tokens) and retries
        // the fallback provider when the primary one fails; usage is counted there.
        val pending = chatMessages()
        val priorTurns = if (pending.isEmpty()) pending else pending.dropLast(1)
        Thread {
            try {
                val reply = AiClient.ask(
                    this,
                    rewrite.text,
                    priorTurns,
                    guidance,
                    AiTaskPolicy.CHAT
                )
                runOnUiThread { say(reply, requestConversationId) }
            } catch (e: Exception) {
                val message = e.message ?: "Jawab nahi mila."
                runOnUiThread {
                    if (requestConversationId == activeConversationId) showError(message)
                    else android.widget.Toast.makeText(this, "Purani chat ka jawab nahi mila: $message", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }.start()
    }

    private fun say(reply: String, conversationId: ConversationId = activeConversationId) {
        if (conversationId != activeConversationId) {
            persistRoomMessage(MessageRole.ASSISTANT, reply, conversationId)
            android.widget.Toast.makeText(this, "Reply purani chat mein save ho gaya.", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        history.put(JSONObject().put("role", "assistant").put("content", reply))
        while (history.length() > AiClient.MAX_HISTORY_MESSAGES) history.remove(0)
        saveHistory()
        persistRoomMessage(MessageRole.ASSISTANT, reply)
        statusView.text = statusView.text.toString() + "\n\nJarvis: " + reply
        lastAnswer = reply
        if (AppSettings.isTtsEnabled(this)) {
            speakOut(reply)
        }
    }

    /** Long answers are fully shown on screen but only summarised aloud. */
    private fun spoken(reply: String): String {
        val clean = reply.replace(Regex("\\s+"), " ").trim()
        return if (clean.length <= 600) clean else clean.take(600).substringBeforeLast(' ') + ", ..."
    }

    private fun showError(msg: String) {
        if (history.length() > 0) history.remove(history.length() - 1)
        saveHistory()
        statusView.text = statusView.text.toString() + "\n\n$msg"
    }

    private fun chatMessages(): List<AiClient.Message> {
        val messages = ArrayList<AiClient.Message>()
        for (i in 0 until history.length()) {
            val item = history.optJSONObject(i) ?: continue
            val content = item.optString("content")
            if (content.isNotBlank()) {
                messages.add(AiClient.Message(item.optString("role"), content))
            }
        }
        return messages
    }

    private fun languageButtonLabel(): String =
        "Bhasha: " + LanguagePolicy.fromIndex(languageMode).label

    private fun applyTtsLanguage() {
        val engine = tts ?: return
        val mode = LanguagePolicy.fromIndex(AppSettings.languageMode(this))
        val language = if (mode == LanguagePolicy.Mode.ENGLISH) Locale("en", "IN") else Locale("hi", "IN")
        val result = engine.setLanguage(language)
        if (result == TextToSpeech.LANG_MISSING_DATA ||
            result == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.US)
        }
        // A custom voice chosen in settings wins over the language default.
        val savedName = AppSettings.voiceName(this)
        if (savedName.isNotBlank()) {
            try {
                engine.voices.firstOrNull { it.name.equals(savedName, ignoreCase = true) }
                    ?.let { engine.setVoice(it) }
            } catch (_: Exception) {
                // Some engines throw when voice data is still loading; the default voice is fine.
            }
        }
        engine.setSpeechRate(speechRate)
        engine.setPitch(AppSettings.voicePitch(this))
    }

    private fun localeFor(tag: String): Locale =
        if (tag.lowercase(Locale.ROOT).startsWith("en")) Locale("en", "IN") else Locale("hi", "IN")

    /**
     * Speaks a reply sentence by sentence so Hinglish answers use the Hindi engine for Hindi
     * sentences and the English engine for English ones.
     */
    private fun speakOut(text: String) {
        val engine = tts ?: return
        if (!ttsReady || !AppSettings.isTtsEnabled(this)) return
        val mode = LanguagePolicy.fromIndex(AppSettings.languageMode(this))
        val parts = LanguagePolicy.script(spoken(text), mode)
        if (parts.isEmpty()) return
        engine.setPitch(AppSettings.voicePitch(this))
        var first = true
        for (part in parts) {
            val result = engine.setLanguage(localeFor(part.languageTag))
            if (result == TextToSpeech.LANG_MISSING_DATA ||
                result == TextToSpeech.LANG_NOT_SUPPORTED) {
                engine.setLanguage(Locale.US)
            }
            engine.speak(
                part.text,
                if (first) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD,
                null,
                "jarvis"
            )
            first = false
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            applyTtsLanguage()
            ttsReady = true
        }
    }

    override fun onResume() {
        super.onResume()
        if (::listeningButton.isInitialized) {
            backgroundListening = JarvisService.isRunning
            listeningButton.text =
                if (backgroundListening) "Background listening: ON" else "Background listening: OFF"
        }
        if (SafetyCenter.isKillSwitchActive(this)) {
            statusView.text = "Emergency stop active hai. Jarvis dobara chalu karne ke liye Settings kholo."
        }
    }

    override fun onDestroy() {
        recognizer?.destroy()
        tts?.shutdown()
        super.onDestroy()
    }

/** Animated sci-fi core drawn locally without network images or extra permissions. */
private class JarvisCoreView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var rotation = 0f
    init {
        ValueAnimator.ofFloat(0f, 360f).apply {
            duration = 18000L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener {
                rotation = it.animatedValue as Float
                invalidate()
            }
            start()
        }
        contentDescription = "Animated glowing Jarvis AI core"
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = minOf(width * 0.30f, height * 0.43f)
        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(cx, cy, radius * 1.8f,
            intArrayOf(0x4430DFFF, 0x182080B8, 0x00040914.toInt()),
            null, Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, radius * 1.8f, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.2f
        paint.color = Color.parseColor("#35DFFF")
        canvas.save()
        canvas.rotate(rotation, cx, cy)
        canvas.drawOval(RectF(cx - radius * 1.48f, cy - radius * .48f,
            cx + radius * 1.48f, cy + radius * .48f), paint)
        paint.strokeWidth = 1.4f
        paint.color = Color.parseColor("#2489C9")
        canvas.drawOval(RectF(cx - radius * 1.25f, cy - radius * .72f,
            cx + radius * 1.25f, cy + radius * .72f), paint)
        canvas.restore()
        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(cx - radius * .28f, cy - radius * .34f, radius * 1.35f,
            intArrayOf(Color.WHITE, Color.parseColor("#4CEBFF"),
                Color.parseColor("#0878B8"), Color.parseColor("#07182D")),
            floatArrayOf(0f, .18f, .58f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, radius, paint)
        paint.shader = null
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = Color.parseColor("#9AF5FF")
        canvas.drawCircle(cx, cy, radius * 1.08f, paint)
        paint.strokeWidth = 1f
        paint.color = Color.parseColor("#287FA0")
        canvas.drawCircle(cx, cy, radius * 1.22f, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = radius * .34f
        paint.typeface = android.graphics.Typeface.create("sans-serif-light",
            android.graphics.Typeface.NORMAL)
        canvas.drawText("J", cx, cy + radius * .12f, paint)
        paint.textSize = 10f * resources.displayMetrics.density
        paint.color = Color.parseColor("#83EFFF")
        canvas.drawText("AI CORE ONLINE", cx, cy + radius * 1.62f, paint)
    }
}

}
