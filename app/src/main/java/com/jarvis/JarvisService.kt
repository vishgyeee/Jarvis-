package com.jarvis

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.util.Locale

class JarvisService : Service(), TextToSpeech.OnInitListener {

    companion object {
        const val ACTION_STOP = "com.jarvis.action.STOP_LISTENING"
        private const val NOTIFICATION_ID = 41
        private const val CHANNEL_ID = "jarvis_voice_channel"
        private const val MAX_CONSECUTIVE_RETRIES = 5
        private const val FOLLOW_UP_WINDOW_MS = 8_000L
        private const val POST_SPEECH_COOLDOWN_MS = 1_000L
        private const val REPLY_BUFFER_MS = 2_500L
    }

    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private lateinit var engine: CommandEngine
    private val handler = Handler(Looper.getMainLooper())
    private var running = false
    private var consecutiveErrors = 0

    // Results that arrive while Jarvis is talking (or just after) are Jarvis's own voice.
    @Volatile private var ignoreResultsUntil = 0L
    // After a bare "Jarvis" the next utterance is accepted without the wake word.
    private var followUpUntil = 0L

    private val securePrefs by lazy {
        EncryptedSharedPreferences.create(
            this,
            "jarvis_secure",
            MasterKey.Builder(this).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this, this)
        engine = CommandEngine(this, tts) { }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopListening()
            stopSelf()
            return START_NOT_STICKY
        }

        // A service started with startForegroundService must call startForeground first,
        // even when it is about to stop itself.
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

        if (SafetyCenter.isKillSwitchActive(this)) {
            stopListening()
            stopSelf()
            return START_NOT_STICKY
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            SafetyCenter.record(this, "VOICE_STOPPED_NO_MIC_PERMISSION")
            stopListening()
            stopSelf()
            return START_NOT_STICKY
        }

        if (!running) {
            running = true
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
            stopWithMessage("Is phone mein speech recognition available nahi hai.")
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
                when (error) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        SafetyCenter.record(this@JarvisService, "VOICE_STOPPED_PERMISSION_ERROR")
                        stopWithMessage("Microphone permission nahi hai, listening band.")
                    }
                    // Silence is normal for an always-on listener; it is not a failure.
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> scheduleNextListen(600L)
                    else -> {
                        consecutiveErrors++
                        SafetyCenter.record(this@JarvisService, "VOICE_RECOGNITION_RETRY")
                        if (consecutiveErrors >= MAX_CONSECUTIVE_RETRIES) {
                            SafetyCenter.record(this@JarvisService, "VOICE_AUTO_RECOVERY_PAUSED")
                            stopWithMessage("Speech recognition baar-baar fail hui, listening band. Dobara start karo.")
                        } else {
                            scheduleNextListen(1_000L * consecutiveErrors)
                        }
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                if (!running) return
                consecutiveErrors = 0
                val candidates = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    .orEmpty()
                // Prefer an alternative that contains the wake word over the top guess.
                val heard = candidates.firstOrNull { VoiceCommands.parseWake(it).heardWake }
                    ?: candidates.firstOrNull().orEmpty()
                handleHeard(heard)
                scheduleNextListen(400L)
            }
        })

        val useHindi = securePrefs.getBoolean("hindi", true)
        val speechLanguage = if (useHindi) "hi-IN" else "en-IN"
        val speechIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechLanguage)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, speechLanguage)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                1_200
            )
        }

        try {
            recognizer?.startListening(speechIntent)
        } catch (_: SecurityException) {
            stopWithMessage("Microphone permission nahi hai, listening band.")
        } catch (_: IllegalStateException) {
            scheduleNextListen(1_000L)
        }
    }

    private fun handleHeard(heard: String) {
        if (heard.isBlank()) return
        val now = SystemClock.elapsedRealtime()

        // "ruko" must work even while Jarvis is speaking.
        if (VoiceCommands.isStop(heard)) {
            tts?.stop()
            speak("Theek hai, bolna rok diya.")
            followUpUntil = 0L
            ignoreResultsUntil = now + REPLY_BUFFER_MS
            return
        }

        // Anything recognised during/just after our own speech is our own voice, not the user.
        if (tts?.isSpeaking == true || now < ignoreResultsUntil) return

        val wake = VoiceCommands.parseWake(heard)
        val inFollowUp = now < followUpUntil
        if (!wake.heardWake && !inFollowUp) return

        if (wake.command.isBlank()) {
            // Bare "Jarvis": acknowledge and accept the next sentence without the wake word.
            followUpUntil = now + FOLLOW_UP_WINDOW_MS
            speak("Ji Boss?")
            ignoreResultsUntil = now + REPLY_BUFFER_MS
            return
        }

        followUpUntil = 0L
        engine.handle(wake.command)
        ignoreResultsUntil = SystemClock.elapsedRealtime() + REPLY_BUFFER_MS
    }

    private fun speak(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis_service")
    }

    private fun scheduleNextListen(delayMs: Long) {
        handler.removeCallbacksAndMessages(null)
        if (running) handler.postDelayed({ listenLoop() }, delayMs)
    }

    private fun stopWithMessage(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        stopListening()
        stopSelf()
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
        if (status != TextToSpeech.SUCCESS) return
        val useHindi = securePrefs.getBoolean("hindi", true)
        val language = if (useHindi) Locale("hi", "IN") else Locale("en", "IN")
        val result = tts?.setLanguage(language)
        if (result == TextToSpeech.LANG_MISSING_DATA ||
            result == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts?.setLanguage(Locale.US)
        }
        // Same speech speed as the main screen.
        tts?.setSpeechRate(securePrefs.getFloat("speech_rate", 1.0f).coerceIn(0.75f, 1.25f))
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}

            override fun onDone(utteranceId: String?) {
                ignoreResultsUntil = SystemClock.elapsedRealtime() + POST_SPEECH_COOLDOWN_MS
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                ignoreResultsUntil = SystemClock.elapsedRealtime() + POST_SPEECH_COOLDOWN_MS
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                ignoreResultsUntil = SystemClock.elapsedRealtime() + POST_SPEECH_COOLDOWN_MS
            }
        })
    }

    override fun onDestroy() {
        stopListening()
        tts?.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
