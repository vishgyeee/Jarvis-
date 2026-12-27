package com.jarvis

import android.app.Activity
import android.app.KeyguardManager
import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.TextView

/**
 * App-lock screen: PIN check with attempt lockout, plus the phone's own lock
 * (PIN / pattern / password / attached fingerprint or face) as an alternative.
 */
class LockActivity : Activity() {

    companion object {
        private const val REQUEST_DEVICE_CREDENTIAL = 31
    }

    private lateinit var pinField: EditText
    private lateinit var message: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        JarvisUi.applyTheme(AppSettings.isDarkTheme(this))
        val context = this
        val column = JarvisUi.column(context)

        column.addView(JarvisUi.title(context, "JARVIS LOCKED"))
        column.addView(JarvisUi.caption(context, "PIN YA PHONE LOCK SE UNLOCK KARO"))

        message = JarvisUi.body(context, "")
        column.addView(message)

        pinField = JarvisUi.field(context, "PIN (4-8 digit)").apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            maxLines = 1
        }
        column.addView(pinField)

        column.addView(JarvisUi.actionButton(context, "UNLOCK", "PIN se kholo") {
            attemptUnlock()
        })

        val keyguard = getSystemService(KeyguardManager::class.java)
        if (keyguard?.isDeviceSecure == true) {
            column.addView(JarvisUi.actionButton(context, "PHONE LOCK SE UNLOCK", "Fingerprint / face / PIN", JarvisUi.ACCENT_SOFT) {
                openDeviceCredential()
            })
        }

        column.addView(JarvisUi.body(context,
            "PIN ka sirf salted hash phone par save hota hai. " +
                "Galat " + AppLockPolicy.MAX_ATTEMPTS + " koshishon par " +
                (AppLockPolicy.LOCKOUT_MS / 1000) + " second ka lockout lagta hai."
        ))

        setContentView(JarvisUi.screen(context, column))
        showState()
    }

    override fun onResume() {
        super.onResume()
        if (::message.isInitialized) showState()
    }

    private fun showState() {
        val lockedOut = AppLockManager.lockoutRemainingMs(this)
        message.text = when {
            lockedOut > 0 ->
                "Bahut zyada galat koshishein. " + ((lockedOut / 1000) + 1) + " second baad try karo."
            !AppLockManager.hasPin(this) ->
                "App lock enabled hai par PIN set nahi hai. Settings se PIN set karo."
            else ->
                "PIN daalo. Baaki koshishein: " + AppLockManager.attemptsRemaining(this) + "."
        }
    }

    private fun attemptUnlock() {
        val pin = pinField.text?.toString().orEmpty()
        if (pin.isBlank()) {
            message.text = "Pehle PIN likho."
            return
        }
        if (AppLockManager.lockoutRemainingMs(this) > 0) {
            showState()
            return
        }
        if (AppLockManager.verify(this, pin)) {
            openMain()
        } else {
            pinField.setText("")
            showState()
        }
    }

    private fun openDeviceCredential() {
        val keyguard = getSystemService(KeyguardManager::class.java)
        val intent = keyguard?.createConfirmDeviceCredentialIntent(
            "Jarvis unlock", "Phone lock se Jarvis kholo"
        )
        if (intent == null) {
            JarvisUi.toast(this, "Phone par screen lock set nahi hai. PIN use karo.")
            return
        }
        startActivityForResult(intent, REQUEST_DEVICE_CREDENTIAL)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_DEVICE_CREDENTIAL) {
            if (resultCode == RESULT_OK) {
                AppLockManager.markUnlocked(this)
                SafetyCenter.record(this, "APP_UNLOCKED_DEVICE_CREDENTIAL")
                openMain()
            } else {
                showState()
            }
        }
    }

    /** Back must not bypass the lock: the task goes to background instead. */
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        moveTaskToBack(true)
    }

    private fun openMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
