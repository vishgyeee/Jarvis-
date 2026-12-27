package com.jarvis

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.util.Locale

class JarvisService : Service(), TextToSpeech.OnInitListener {

    companion object {
        const val ACTION_STOP = "com.jarvis.action.STOP_LISTENING"
        private const val NOTIFICATION_ID = 41
        private const val CHANNEL_ID = "jarvis_voice_channel"
        private const val MAX_CONSECUTIVE_RETRIES = 5

        /** Lets the main screen show the real listening state after a restart. */
        @Volatile
        var isRunning: Boolean = false
            private set
    }

    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private lateinit var engine: CommandEngine
    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private var consecutiveErrors = 0

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this, this)
        engine = CommandEngine(this, tts) { }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (SafetyCenter.isKillSwitchActive(this)) {
            stopListening()
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_STOP) {
            stopListening()
            stopSelf()
            return START_NOT_STICKY
        }

        try {
            val notification = buildNotification()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (_: SecurityException) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!running) {
            running = true
            isRunning = true
            listenLoop()
        }
        return START_NOT_STICKY
    }

    private fun listenLoop() {
        if (SafetyCenter.isKillSwitchActive(this)) {
            stopListening()
            stopSelf()
            return
        }
        if (!running) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            stopListening()
            stopSelf()
            return
        }

        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onError(error: Int) {
                if (!running) return
                if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    SafetyCenter.record(this@JarvisService, "VOICE_STOPPED_PERMISSION_ERROR")
                    stopListening()
                    stopSelf()
                } else {
                    consecutiveErrors++
                    SafetyCenter.record(this@JarvisService, "VOICE_RECOGNITION_RETRY")
                    if (consecutiveErrors >= MAX_CONSECUTIVE_RETRIES) {
                        SafetyCenter.record(this@JarvisService, "VOICE_AUTO_RECOVERY_PAUSED")
                        stopListening()
                        stopSelf()
                    } else {
                        scheduleNextListen(1_000L * consecutiveErrors)
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                if (!running) return
                consecutiveErrors = 0
                val heard = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    ?.lowercase(Locale.ROOT)
                    .orEmpty()

                // "Stop Jarvis" is an emergency stop and must not restart listening.
                if (isEmergencyStopCommand(heard)) {
                    SafetyCenter.setKillSwitch(this@JarvisService, true)
                    stopListening()
                    stopSelf()
                    return
                }

                // "Ruko" only interrupts the current spoken reply; listening remains enabled.
                if (isInterruptionCommand(heard)) {
                    tts?.stop()
                    tts?.speak(
                        "Theek hai, bolna rok diya.",
                        TextToSpeech.QUEUE_FLUSH,
                        null,
                        "jarvis_interrupt"
                    )
                    scheduleNextListen(1_200L)
                    return
                }

                val wakeCommand = WakePhrase.extractCommand(heard)
                if (wakeCommand != null) {
                    run {
                        val command = wakeCommand
                        val handled = try {
                            engine.handle(command)
                        } catch (_: Exception) {
                            false
                        }
                        if (!handled) {
                            // Small talk is answered locally, without waking the cloud model.
                            val smallTalk = ConversationManager.localIntent(command)
                            if (smallTalk != null) {
                                val profile = Personality.fromIndex(AppSettings.personalityIndex(this@JarvisService))
                                val reply = ConversationManager.localReply(
                                    smallTalk, profile,
                                    java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY),
                                    command.length + smallTalk.ordinal
                                )
                                speak(reply)
                                scheduleNextListen(1_200L)
                                return
                            }
                            // Free-form question: answer it with the consented cloud AI.
                            askAi(command)
                            return
                        }
                    }
                }
                scheduleNextListen(500L)
            }
        })

        val securePrefs = EncryptedSharedPreferences.create(
            this,
            "jarvis_secure",
            MasterKey.Builder(this).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
        val mode = LanguagePolicy.fromIndex(AppSettings.languageMode(this))
        val speechLanguage = LanguagePolicy.recognitionTag(mode)
        val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechLanguage)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, speechLanguage)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                1_200
            )
        }

        try {
            recognizer?.startListening(speechIntent)
        } catch (_: SecurityException) {
            stopListening()
            stopSelf()
        } catch (_: IllegalStateException) {
            scheduleNextListen(1_000L)
        }
    }

    /**
     * Answers a free-form question through the configured provider. Runs off the main thread
     * and restarts listening only after the reply has been spoken.
     */
    private fun askAi(question: String) {
        if (SafetyCenter.isKillSwitchActive(this)) {
            stopListening()
            stopSelf()
            return
        }
        if (!SafetyCenter.isCloudAiAllowed(this)) {
            speak("Boss, ye sawaal cloud AI ke bina nahi samajh paunga. Main screen par Cloud AI consent on karo.")
            scheduleNextListen(2_000L)
            return
        }
        val provider = AiProviders.selected(this)
        if (!AiProviders.hasKey(this, provider)) {
            speak("Boss, " + AiProviders.name(provider) + " ki API key nahi hai. Main screen par key daalo.")
            scheduleNextListen(2_000L)
            return
        }
        val prompt = question.take(500)
        val guidance = if (AppSettings.isEmotionDetectionEnabled(this)) EmotionEngine.guidance(prompt) else null
        Thread {
            val reply = try {
                AiClient.ask(this, prompt, guidance = guidance)
            } catch (_: Exception) {
                null
            }
            handler.post {
                if (!running) return@post
                if (SafetyCenter.isKillSwitchActive(this)) return@post
                speak(reply ?: "Boss, abhi AI se jawab nahi mila. Internet, API key aur model ID check karo.")
                scheduleNextListen(2_500L)
            }
        }.start()
    }

    private fun speak(text: String) {
        val engine = tts ?: return
        val clean = text.replace(Regex("\\s+"), " ").trim()
        val spokenText = if (clean.length <= 600) clean else clean.take(600).substringBeforeLast(' ') + ", ..."
        val mode = LanguagePolicy.fromIndex(AppSettings.languageMode(this))
        val parts = LanguagePolicy.script(spokenText, mode)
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

    private fun localeFor(tag: String): Locale =
        if (tag.lowercase(Locale.ROOT).startsWith("en")) Locale("en", "IN") else Locale("hi", "IN")

    private fun normalizeVoiceCommand(command: String): String =
        command.lowercase(Locale.ROOT).replace(Regex("[.,!?।]"), " ").trim()

    private fun isInterruptionCommand(command: String): Boolean {
        val normalized = normalizeVoiceCommand(command)
        return normalized == "ruko" || normalized == "रुको"
    }

    private fun isEmergencyStopCommand(command: String): Boolean {
        val normalized = normalizeVoiceCommand(command)
        return normalized == "stop jarvis" ||
            normalized == "jarvis stop" ||
            normalized == "stop jarvis now" ||
            normalized == "जार्विस बंद करो" ||
            normalized == "जार्विस रोक दो"
    }

    /** Battery-aware scheduling: slows down and finally stops always-listening when low. */
    private fun scheduleNextListen(delayMs: Long) {
        handler.removeCallbacksAndMessages(null)
        if (!running) return
        val advice = batteryAdvice()
        if (!advice.allowBackgroundListening) {
            SafetyCenter.record(this, "VOICE_STOPPED_LOW_BATTERY")
            speak(advice.message + " Main screen se dobara chalu kar sakte ho.")
            stopListening()
            stopSelf()
            return
        }
        handler.postDelayed({ listenLoop() }, BatteryGuard.scaleDelay(delayMs, advice))
    }

    private fun batteryAdvice(): BatteryGuard.Advice {
        val manager = getSystemService(BatteryManager::class.java)
        val percent = try {
            manager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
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

    private fun buildNotification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Jarvis voice assistant",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows when Jarvis voice listening is active."
            }
            manager.createNotificationChannel(channel)
        }

        val stopIntent = Intent(this, JarvisService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            42,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Jarvis voice listening is on")
            .setContentText("Listening for the Jarvis wake phrase. Tap Stop to turn it off.")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .addAction(
                Notification.Action.Builder(
                    null,
                    "Stop listening",
                    stopPendingIntent
                ).build()
            )
            .build()
    }

    private fun stopListening() {
        running = false
        isRunning = false
        handler.removeCallbacksAndMessages(null)
        recognizer?.cancel()
        recognizer?.destroy()
        recognizer = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            val securePrefs = EncryptedSharedPreferences.create(
                this,
                "jarvis_secure",
                MasterKey.Builder(this).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
            val mode = LanguagePolicy.fromIndex(AppSettings.languageMode(this))
            val language = if (mode == LanguagePolicy.Mode.ENGLISH) Locale("en", "IN") else Locale("hi", "IN")
            val result = tts?.setLanguage(language)
            if (result == TextToSpeech.LANG_MISSING_DATA ||
                result == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts?.setLanguage(Locale.US)
            }
            val savedVoice = AppSettings.voiceName(this)
            if (savedVoice.isNotBlank()) {
                try {
                    tts?.voices?.firstOrNull { it.name.equals(savedVoice, ignoreCase = true) }
                        ?.let { tts?.setVoice(it) }
                } catch (_: Exception) {
                    // Voice data may not be ready yet; the language default is used instead.
                }
            }
            val speechRate = securePrefs.getFloat("speech_rate", 1.0f)
                .coerceIn(0.75f, 1.25f)
            tts?.setSpeechRate(speechRate)
            tts?.setPitch(AppSettings.voicePitch(this))
        }
    }

    override fun onDestroy() {
        stopListening()
        tts?.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}