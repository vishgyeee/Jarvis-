package com.jarvis

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.os.Build
import android.os.SystemClock
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.Settings
import android.speech.tts.TextToSpeech
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CommandEngine(
    private val context: Context,
    private val tts: TextToSpeech?,
    private val onSay: (String) -> Unit
) {
    private val aliases = listOf(
        "व्हाट्सएप" to "whatsapp", "व्हाट्सऐप" to "whatsapp", "वॉट्सऐप" to "whatsapp",
        "यू ट्यूब" to "youtube", "यूट्यूब" to "youtube",
        "इंस्टाग्राम" to "instagram", "फेसबुक" to "facebook",
        "क्रोम" to "chrome", "गूगल" to "google",
        "मैप्स" to "maps", "मैप" to "maps",
        "कैमरा" to "camera", "गैलरी" to "gallery",
        "सेटिंग्स" to "settings", "सेटिंग" to "settings",
        "टॉर्च" to "torch", "फ्लैशलाइट" to "torch",
        "कॉल" to "call",
        "खोलो" to "kholo", "ओपन" to "kholo",
        "चालू" to "chalu", "बंद" to "band",
        "टाइमर" to "timer", "अलार्म" to "alarm",
        "मिनट" to "minute", "घंटे" to "ghanta", "घंटा" to "ghanta",
        "वॉल्यूम" to "volume", "बढ़ाओ" to "badhao", "घटाओ" to "ghatao",
        "सर्च" to "search", "खोजो" to "dhundo", "ढूंढो" to "dhundo",
        "वाईफाई" to "wifi", "ब्लूटूथ" to "bluetooth",
        "बैटरी" to "battery", "बैटरी कितनी" to "battery",
        "मदद" to "madad", "हिसाब" to "hisab", "गणना" to "calculate",
        "तुम कौन हो" to "kaun ho", "आप कौन हो" to "kaun ho",
        "नमस्ते" to "namaste", "हेलो" to "namaste",
        "कितने बजे" to "kitne baje", "टाइम" to "time", "समय" to "time",
        "तारीख" to "tarikh", "रास्ता" to "raasta",
        "पीछे जाओ" to "back", "होम जाओ" to "home", "वापस जाओ" to "back",
        "स्क्रॉल" to "scroll", "ऊपर" to "upar", "नीचे" to "neeche",
        "पढ़ो" to "padho", "दबाओ" to "dabao",
        "मैसेज" to "message", "संदेश" to "message", "एसएमएस" to "sms",
        "ईमेल" to "email", "मेल" to "email", "कैलेंडर" to "calendar",
        "मीटिंग" to "meeting", "मौसम" to "weather", "न्यूज़" to "news",
        "समाचार" to "news",
        "याद दिलाना" to "remind", "याद दिला देना" to "remind",
        "पांच" to "5", "तीन" to "3", "चार" to "4", "दस" to "10"
    )

    private val fillers = setOf(
        "jarvis", "please", "ko", "ka", "ki", "ke", "par", "pe", "mein", "me", "se",
        "karo", "kar", "do", "de", "dena", "ek", "mujhe", "hey", "hello", "zara", "na",
        "aur", "tum", "mera", "meri"
    )

    private fun has(t: String, vararg words: String) = words.any { t.contains(it) }

    private fun query(t: String, vararg remove: String) =
        t.split(" ").filter { it.isNotBlank() && it !in fillers && it !in remove }
            .joinToString(" ")

    /**
     * Handles one voice/text command. Returns true when a built-in command matched and false
     * when the caller should hand the request to the AI instead.
     */
    fun handle(raw: String): Boolean {
        if (SafetyCenter.isKillSwitchActive(context)) {
            SafetyCenter.record(context, "COMMAND_BLOCKED_KILL_SWITCH")
            onSay("Emergency stop active hai. Jarvis commands band hain.")
            return true
        }
        SafetyCenter.record(context, "VOICE_COMMAND_RECEIVED")
        var t = raw.lowercase(Locale.ROOT)
        for ((from, to) in aliases) t = t.replace(from, to)
        t = t.replace(Regex("[.,!?।]"), " ").replace(Regex("\\s+"), " ").trim()
        if (t.isBlank()) return false

        try {
            when {
                // Voice authentication: the owner speaks the secret passphrase to unlock
                // sensitive actions for a few minutes.
                has(t, "voice verify", "voice password", "voice auth", "awaaz verify", "vaani verify") -> {
                    val spoken = t
                        .replace("voice verify", " ")
                        .replace("voice password", " ")
                        .replace("voice auth", " ")
                        .replace("awaaz verify", " ")
                        .replace("vaani verify", " ")
                        .trim()
                    when (VoiceAuthStore.verify(context, spoken)) {
                        VoiceAuthPolicy.Result.MATCHED ->
                            say("Voice authentication pass. Agle " +
                                (VoiceAuthPolicy.SESSION_MS / 60_000) + " minute sensitive actions allowed hain.")
                        VoiceAuthPolicy.Result.LOCKED_OUT ->
                            say("Bahut zyada galat koshishein. Ek minute baad try karo.")
                        VoiceAuthPolicy.Result.UNUSABLE_PHRASE ->
                            say("Pehle Settings mein voice passphrase set karo.")
                        VoiceAuthPolicy.Result.MISMATCH ->
                            say("Passphrase match nahi hui. Koshishein baaki: " +
                                VoiceAuthStore.attemptsRemaining(context) + ".")
                    }
                }
                has(t, "lock jarvis", "jarvis lock", "lock karo", "app lock") && !has(t, "unlock") -> {
                    AppLockManager.lockNow(context)
                    VoiceAuthStore.clearSession(context)
                    say("Jarvis lock kar diya.")
                    try {
                        context.startActivity(
                            Intent(context, LockActivity::class.java)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    } catch (_: Exception) {
                        // The app may be in the background; the lock still applies next launch.
                    }
                }
                // Dashboard commands run before the generic app/settings matchers so
                // "dashboard kholo", "aaj ke tasks" and "theme badlo" stay unambiguous.
                DashboardVoice.isDashboardCommand(t) -> runDashboardVoice(t)
                has(t, "subah ka setup", "morning setup", "morning routine", "daily setup") ||
                    (has(t, "routine", "setup") && has(t, "subah", "morning")) -> runMorningSetup()
                has(t, "routine", "रूटीन") -> runSavedRoutine(t)
                has(t, "torch", "flashlight") -> setTorch(!has(t, "band", "off"))
                has(t, "volume") -> changeVolume(!has(t, "ghatao", "kam", "down"))
                has(t, "battery") -> tellBattery()
                has(t, "remind") -> setReminder(t)
                has(t, "timer") -> setTimer(t)
                has(t, "alarm") -> {
                    context.startActivity(
                        Intent(AlarmClock.ACTION_SHOW_ALARMS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                    say("Alarm ki list khol di, Boss.")
                }
                has(t, "kitne baje", "time", "tarikh") -> tellTime(t)
                has(t, "call") -> doCall(t)
                has(t, "message", "sms", "whatsapp") -> composeMessage(t)
                // Gmail module: read-only inbox reporting works from cache; sending a mail always
                // goes through the Gmail screen's confirmation + approval token.
                has(t, "gmail kholo", "gmail screen", "email screen", "gmail setup") -> openGmailScreen()
                has(t, "inbox", "unread", "email check", "mail check", "kitne email", "kitne mail") -> reportInbox()
                has(t, "email") -> composeEmail(t)
                has(t, "calendar", "meeting") -> createCalendarDraft(t)
                has(t, "weather") -> {
                    view("https://www.google.com/search?q=" + Uri.encode("weather " + query(t, "weather")))
                    say("Mausam ki jaankari khol raha hoon.")
                }
                has(t, "news") -> {
                    view("https://news.google.com/")
                    say("Taaza khabrein khol raha hoon.")
                }
                has(t, "camera") -> openApp("camera")
                has(t, "gallery") -> openApp("gallery")
                has(t, "youtube") -> {
                    val q = query(t, "youtube", "search", "play", "chalao", "kholo")
                    if (q.isEmpty()) openApp("youtube") else {
                        view("https://www.youtube.com/results?search_query=" + Uri.encode(q))
                        say("YouTube par $q dhundh raha hoon.")
                    }
                }
                has(t, "maps", "raasta") -> {
                    val q = query(t, "maps", "raasta", "kholo", "dikhao", "tak", "jana", "hai")
                    if (q.isEmpty()) openApp("maps") else {
                        view("geo:0,0?q=" + Uri.encode(q))
                        say("$q ka raasta dikha raha hoon.")
                    }
                }
                has(t, "wifi") -> {
                    context.startActivity(
                        Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                    say("Wifi settings khol di.")
                }
                has(t, "bluetooth") -> {
                    context.startActivity(
                        Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                    say("Bluetooth settings khol di.")
                }

                // ---------- Accessibility commands ----------
                has(t, "back") -> {
                    val ok = JarvisAccessibilityService.instance?.goBack() == true
                    say(if (ok) "Peeche chala gaya, Boss." else "Back action nahi hua. Accessibility service check karo.")
                }
                has(t, "home") -> {
                    val ok = JarvisAccessibilityService.instance?.goHome() == true
                    say(if (ok) "Home par chala gaya." else "Home action nahi hua. Accessibility service check karo.")
                }
                has(t, "recent") -> {
                    val ok = JarvisAccessibilityService.instance?.showRecents() == true
                    say(if (ok) "Recent apps khol diye." else "Recent apps nahi khule. Accessibility service check karo.")
                }
                has(t, "swipe") -> {\n                    val direction = when {\n                        has(t, "left") -> "left"\n                        has(t, "right") -> "right"\n                        has(t, "upar", "up") -> "up"\n                        has(t, "neeche", "down") -> "down"\n                        else -> ""\n                    }\n                    val svc = JarvisAccessibilityService.instance\n                    if (svc == null) { accessibilityOffMessage(); return true }\n                    if (direction.isBlank()) say("Swipe ki direction bolo: left, right, up ya down.")\n                    else say(if (svc.swipe(direction)) "Swipe $direction kar diya." else "Swipe nahi ho paya. Is app ka control allow hai ya nahi check karo.")\n                }\n                has(t, "scroll") -> {
                    val svc = JarvisAccessibilityService.instance
                    if (svc == null) { accessibilityOffMessage(); return true }
                    val ok = svc.scroll(!has(t, "upar"))
                    say(if (ok) {
                        if (has(t, "upar")) "Upar scroll kar diya." else "Neeche scroll kar diya."
                    } else "Is app mein scroll karne layak jagah nahi mili ya app control allowed nahi hai.")
                }
                has(t, "padho") -> {
                    val svc = JarvisAccessibilityService.instance
                    if (svc == null) { accessibilityOffMessage(); return true }
                    say(svc.readScreen())
                }
                has(t, "dabao") -> {
                    if (SafetyCenter.evaluate(context, "accessibility_tap") != SafetyCenter.Decision.ALLOW) {
                        SafetyCenter.record(context, "ACCESSIBILITY_TAP_BLOCKED_APPROVAL_REQUIRED")
                        say("Safety ke liye screen par tap karne wala action abhi roka hai. Iske liye exact action ka approval flow chahiye.")
                        return true
                    }
                    val svc = JarvisAccessibilityService.instance
                    if (svc == null) { accessibilityOffMessage(); return true }
                    val target = query(t, "dabao")
                    if (target.isEmpty()) { say("Kya dabaun, Boss?"); return true }
                    val ok = svc.tapByText(target)
                    say(if (ok) "$target dabaya." else "$target nahi mila screen par.")
                }

                has(t, "kholo", "chalu karo", "start") ->
                    openApp(query(t, "kholo", "chalu", "start"))
                has(t, "search", "google", "dhundo") -> {
                    val q = query(t, "search", "google", "dhundo", "karo")
                    if (q.isEmpty()) openApp("google") else {
                        view("https://www.google.com/search?q=" + Uri.encode(q))
                        say("Google par $q dhundh raha hoon.")
                    }
                }

                // ---------- Offline helpers ----------
                has(t, "calculate", "hisab", "plus", "minus", "into", "times", "divided by",
                    "percent of", "jod", "guna", "bhag") -> {
                    val answer = Calculator.evaluate(t) ?: return false
                    say("Jawab $answer hai, Boss.")
                }
                has(t, "kya kar sakte ho", "kya kar sakta hai", "kya kar sakti ho", "commands batao") ||
                    t.trim() in setOf("help", "jarvis help", "madad", "help me") ->
                    sayHelp()

                has(t, "kaun ho") -> say("Main Jarvis hoon, Boss. Aapka personal assistant.")
                has(t, "namaste") -> say("Namaste Boss, kya hukm hai?")
                else -> return false
            }
        } catch (e: Exception) {
            say("Boss, ye kaam nahi ho paya: ${e.message}")
        }
        return true
    }

    /** Opens the requested dashboard section/screen and speaks the confirmation. */
    private fun runDashboardVoice(text: String) {
        val match = DashboardVoice.match(text) ?: return
        SafetyCenter.record(context, "DASHBOARD_VOICE_" + match.action.name)
        when (match.action) {
            DashboardVoice.Action.TOGGLE_THEME -> {
                val target = match.toDark ?: !AppSettings.isDarkTheme(context)
                AppSettings.setDarkTheme(context, target)
                say(match.reply)
            }
            DashboardVoice.Action.READ_STATUS -> {
                say(SystemStatus.summary(SystemStatus.read(context)))
            }
            DashboardVoice.Action.OPEN_EMAIL -> {
                if (GmailAuth.hasClientId(context)) {
                    openScreen(Intent(context, GmailActivity::class.java), match.reply)
                } else {
                    openScreen(
                        Intent(context, DashboardActivity::class.java)
                            .putExtra(DashboardActivity.EXTRA_SECTION, "email"),
                        match.reply
                    )
                }
            }
            DashboardVoice.Action.OPEN_ANALYSIS ->
                openScreen(Intent(context, AnalysisActivity::class.java), match.reply)
            DashboardVoice.Action.OPEN_SIMULATOR ->
                openScreen(Intent(context, SimulatorActivity::class.java), match.reply)
            DashboardVoice.Action.OPEN_ENGINEERING ->
                openScreen(Intent(context, EngineeringActivity::class.java), match.reply)
            DashboardVoice.Action.CUSTOMIZE_WIDGETS ->
                openScreen(Intent(context, DashboardActivity::class.java), match.reply)
            DashboardVoice.Action.OPEN_DASHBOARD ->
                openScreen(
                    Intent(context, DashboardActivity::class.java)
                        .putExtra(DashboardActivity.EXTRA_SECTION, "dashboard"),
                    match.reply
                )
            else -> {
                val section = match.action.section ?: "dashboard"
                openScreen(
                    Intent(context, DashboardActivity::class.java)
                        .putExtra(DashboardActivity.EXTRA_SECTION, section),
                    match.reply
                )
            }
        }
    }

    private fun openScreen(intent: Intent, reply: String) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            say(reply)
        } catch (e: Exception) {
            say("Screen kholne mein dikkat aayi, Boss: ${e.message}")
        }
    }

    // Starter multi-step routine. Android keeps opened screens in the back stack;
    // the user reviews and confirms any calendar event in the calendar app.
    private fun runMorningSetup() {
        val steps = mutableListOf<String>()
        try {
            context.startActivity(
                Intent(AlarmClock.ACTION_SHOW_ALARMS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            steps.add("alarms")
        } catch (_: Exception) { }

        try {
            view("https://news.google.com/")
            steps.add("news")
        } catch (_: Exception) { }

        try {
            val calendarIntent = Intent(Intent.ACTION_INSERT).apply {
                data = android.provider.CalendarContract.Events.CONTENT_URI
                putExtra(android.provider.CalendarContract.Events.TITLE, "Morning planning")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(calendarIntent)
            steps.add("calendar")
        } catch (_: Exception) { }

        if (steps.isEmpty()) {
            say("Boss, morning setup ke screens nahi khul paaye.")
        } else {
            say("Morning setup shuru. Alarm, news aur calendar ke available screens khol diye. Calendar entry save karne se pehle details check kar lena.")
        }
    }


    private fun runSavedRoutine(command: String) {
        val prefs = EncryptedSharedPreferences.create(
            context,
            "jarvis_secure",
            MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
        val routines = try {
            JSONArray(prefs.getString("custom_routines", "[]") ?: "[]")
        } catch (_: Exception) { JSONArray() }
        val requested = command
            .replace("routine", "")
            .replace("रूटीन", "")
            .replace("chalao", "")
            .replace("चलाओ", "")
            .replace("run", "")
            .replace("start", "")
            .trim()
        var selected: org.json.JSONObject? = null
        for (i in 0 until routines.length()) {
            val item = routines.optJSONObject(i) ?: continue
            val name = item.optString("name")
            if (name.isNotBlank() && (requested.contains(name.lowercase(Locale.ROOT)) ||
                    name.equals(requested, ignoreCase = true))) {
                selected = item
                break
            }
        }
        val routine = selected
        if (routine == null) {
            say("Boss, ye saved routine nahi mili. App mein Apni Routine banao button se pehle save karo.")
            return
        }
        var completed = 0
        if (routine.optBoolean("alarm")) {
            try {
                context.startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                completed++
            } catch (_: Exception) { }
        }
        if (routine.optBoolean("news")) {
            try {
                view("https://news.google.com/")
                completed++
            } catch (_: Exception) { }
        }
        if (routine.optBoolean("calendar")) {
            try {
                val calendarIntent = Intent(Intent.ACTION_INSERT).apply {
                    data = android.provider.CalendarContract.Events.CONTENT_URI
                    putExtra(android.provider.CalendarContract.Events.TITLE, routine.optString("name") + " planning")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(calendarIntent)
                completed++
            } catch (_: Exception) { }
        }
        if (completed == 0) say("Boss, routine ke steps open nahi ho paaye.")
        else say(routine.optString("name") + " routine shuru. " + completed + " step open hue. Calendar draft ko check karke khud save karna.")
    }

    private fun accessibilityOffMessage() {
        say("Boss, pehle Settings mein jaakar Jarvis ki Accessibility permission on karo.")
    }

    private fun say(text: String) {
        onSay(text)
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis")
    }

    private fun view(url: String) {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun openApp(name: String) {
        if (name.isBlank()) { say("Kaunsa app kholun, Boss?"); return }
        val pm = context.packageManager
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(main, 0)
        val match = apps.firstOrNull {
            it.loadLabel(pm).toString().lowercase(Locale.ROOT) == name
        } ?: apps.firstOrNull {
            val label = it.loadLabel(pm).toString().lowercase(Locale.ROOT)
            label.contains(name) || (label.length >= 3 && name.contains(label))
        }
        if (match == null) { say("$name naam ka app nahi mila, Boss."); return }
        val targetPackage = match.activityInfo.packageName
        if (!AppControlStore.isControlAllowed(context, targetPackage)) {
            SafetyCenter.record(context, "APP_CONTROL_BLOCKED")
            say("Boss, " + match.loadLabel(pm) + " aapne Jarvis ke liye allow nahi kiya. " +
                AppControlStore.reason(context, targetPackage) + ".")
            return
        }
        val launch = pm.getLaunchIntentForPackage(targetPackage)
        if (launch != null) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
            say("${match.loadLabel(pm)} khol diya.")
        }
    }

    private fun setTorch(on: Boolean) {
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = cm.cameraIdList.firstOrNull {
            cm.getCameraCharacteristics(it)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
        if (id == null) { say("Is phone mein torch nahi mili."); return }
        cm.setTorchMode(id, on)
        say(if (on) "Torch chalu kar di." else "Torch band kar di.")
    }

    private fun changeVolume(up: Boolean) {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val dir = if (up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
        repeat(3) { am.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, AudioManager.FLAG_SHOW_UI) }
        say(if (up) "Volume badha diya." else "Volume kam kar diya.")
    }


    // Schedules a local notification reminder; it never sends messages or performs actions.
    private fun setReminder(t: String) {
        val match = Regex("(?:in|after)\\s+(\\d+)\\s+(seconds?|secs?|minutes?|mins?|hours?|ghanta)s?|(?:\\b)(\\d+)\\s+(seconds?|secs?|minutes?|mins?|hours?|ghanta)s?\\s+baad")
            .find(t)
        if (match == null) {
            say("Boss, kitni der baad yaad dilana hai? Jaise: 10 minute baad pani peene yaad dilana.")
            return
        }
        val amount = (match.groupValues[1].ifBlank { match.groupValues[3] }).toLongOrNull()
        val unit = match.groupValues[2].ifBlank { match.groupValues[4] }
        if (amount == null || amount <= 0L || amount > 10080L) {
            say("Boss, reminder 1 minute se 7 din ke beech set karo.")
            return
        }
        val multiplier = when {
            unit.startsWith("hour") || unit == "ghanta" -> 3_600_000L
            unit.startsWith("sec") -> 1_000L
            else -> 60_000L
        }
        val delay = amount * multiplier
        val message = t.substring(match.range.last + 1)
            .replace(Regex("^(\\s*(to|ki|ke liye|remind|mujhe)\\s*)+"), "")
            .replace(Regex("\\s+baad$"), "")
            .replace(Regex("\\s+remind$"), "")
            .trim()
            .ifBlank { "Aapka Jarvis reminder" }
        val id = (System.currentTimeMillis() and 0x7fffffff).toInt()
        val triggerAt = System.currentTimeMillis() + delay
        val intent = Intent(context, ReminderReceiver::class.java)
            .putExtra(ReminderReceiver.EXTRA_MESSAGE, message)
            .putExtra(ReminderReceiver.EXTRA_ID, id)
        val pending = PendingIntent.getBroadcast(
            context, id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        val prefs = EncryptedSharedPreferences.create(
            context,
            "jarvis_secure",
            MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
        val saved = try { JSONArray(prefs.getString("scheduled_reminders", "[]") ?: "[]") }
            catch (_: Exception) { JSONArray() }
        saved.put(org.json.JSONObject().put("id", id).put("at", triggerAt).put("message", message))
        prefs.edit().putString("scheduled_reminders", saved.toString()).apply()
        val duration = if (unit.startsWith("hour") || unit == "ghanta") "$amount ghante" else if (unit.startsWith("sec")) "$amount second" else "$amount minute"
        say("Reminder set kar diya, Boss. $duration baad notification aayega: $message")
    }

    private fun setTimer(t: String) {
        val n = Regex("\\d+").find(t)?.value?.toIntOrNull()
        if (n == null) { say("Kitne minute ka timer lagaun, Boss?"); return }
        val secs = when {
            has(t, "ghanta", "hour") -> n * 3600
            has(t, "second", "sec") -> n
            else -> n * 60
        }
        context.startActivity(
            Intent(AlarmClock.ACTION_SET_TIMER)
                .putExtra(AlarmClock.EXTRA_LENGTH, secs)
                .putExtra(AlarmClock.EXTRA_MESSAGE, "Jarvis")
                .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        say("Timer laga diya, Boss.")
    }

    private fun tellTime(t: String) {
        if (has(t, "tarikh")) {
            val d = SimpleDateFormat("d MMMM yyyy", Locale("hi", "IN")).format(Date())
            say("Aaj ki tareekh $d hai.")
        } else {
            val s = SimpleDateFormat("h:mm a", Locale.ENGLISH).format(Date())
            say("Abhi $s baje hain, Boss.")
        }
    }

    // Opens a user-reviewed draft; Jarvis never sends messages silently.
    private fun composeMessage(t: String) {
        val body = query(t, "message", "sms", "whatsapp", "send", "text")
        val intent = if (has(t, "whatsapp")) {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                if (body.isNotBlank()) putExtra(Intent.EXTRA_TEXT, body)
                setPackage("com.whatsapp")
            }
        } else {
            Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")).apply {
                if (body.isNotBlank()) putExtra("sms_body", body)
            }
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(
            if (has(t, "whatsapp")) Intent.createChooser(intent, "WhatsApp par share karein")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            else intent
        )
        say("Message draft khol diya. Bhejne se pehle aap check kar lena.")
    }

    private fun openGmailScreen() {
        context.startActivity(
            Intent(context, GmailActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        say("Gmail screen khol di. Wahan client ID, connect aur inbox sab hai.")
    }

    /** Cached Gmail status — no network call happens inside a voice reply. */
    private fun reportInbox() {
        val snapshot = GmailAuth.snapshot(context)
        when {
            !snapshot.clientIdSaved ->
                say("Gmail connect nahi hai. Settings ke Gmail section mein apna Google Cloud " +
                    "client ID daalo, phir connect karo — bina uske main emails padh nahi sakta.")
            !snapshot.connected ->
                say("Client ID saved hai par Gmail connect nahi hai. Gmail screen khol kar OAuth " +
                    "consent do, phir inbox bata dunga.")
            else -> {
                val latest = if (snapshot.latest.isEmpty()) ""
                else ". Latest: " + snapshot.latest.take(3).joinToString(", ")
                val age = if (snapshot.syncedAt == 0L) "Abhi tak sync nahi hua"
                else "Last sync " + ((System.currentTimeMillis() - snapshot.syncedAt) / 60_000L)
                    .coerceAtLeast(0L) + " minute pehle"
                say("Inbox mein " + snapshot.unread + " unread hain" + latest + ". " + age + ".")
            }
        }
    }

    // Opens the email app with a draft for the user to review.
    private fun composeEmail(t: String) {
        val body = query(t, "email", "mail", "send", "likho")
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
            if (body.isNotBlank()) putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        say("Email draft khol diya. Bhejne se pehle aap check kar lena.")
    }

    // Calendar insertion opens the calendar app; the user confirms the event there.
    private fun createCalendarDraft(t: String) {
        val title = query(t, "calendar", "meeting", "event", "add", "create", "schedule")
            .ifBlank { "Jarvis reminder" }
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = android.provider.CalendarContract.Events.CONTENT_URI
            putExtra(android.provider.CalendarContract.Events.TITLE, title)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        say("Calendar event ka draft khol diya. Date aur time check karke save karna.")
    }

    private fun tellBattery() {
        val manager = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val level = manager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        if (level in 0..100) say("Battery $level percent hai, Boss.")
        else say("Boss, is phone par battery level nahi mil raha.")
    }

    private fun sayHelp() {
        say(
            "Boss, main torch, volume, battery, alarm, timer, reminder, call, message, email, " +
                "calendar, news, weather, apps, Wi-Fi, Bluetooth aur screen controls chala sakta hoon. " +
                "Hisaab bhi kar sakta hoon, jaise 25 plus 17. Baaki sawaalon ke liye cloud AI on karo."
        )
    }

    private fun dial(number: String) {
        context.startActivity(
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
        say("Dialer khol diya, call ka button aap dabana, Boss.")
    }

    private fun doCall(t: String) {
        val digits = t.filter { it.isDigit() }
        if (digits.length >= 5) { dial(digits); return }
        val name = query(t, "call", "phone", "dial", "lagao", "milao")
        if (name.isEmpty()) { say("Kisko call karun, Boss?"); return }
        var found: String? = null
        var foundName = ""
        try {
            val c = context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME
                ),
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " LIKE ?",
                arrayOf("%$name%"), null
            )
            c?.use { if (it.moveToFirst()) { found = it.getString(0); foundName = it.getString(1) } }
        } catch (_: SecurityException) {
            say("Boss, contacts padhne ki permission nahi hai. Settings mein Jarvis ko Contacts permission do, ya number bolkar call karwao.")
            return
        }
        val number = found
        if (number == null) say("$name naam ka contact nahi mila.")
        else { say("$foundName mil gaya."); dial(number) }
    }
}
