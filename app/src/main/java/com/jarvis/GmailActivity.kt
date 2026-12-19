package com.jarvis

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Gmail connect screen: client ID, OAuth consent, inbox preview and a confirmed send.
 *
 * No server, no bundled credentials: the user brings their own Google Cloud OAuth client ID.
 * Sending always needs a one-time approval token, so a stray tap cannot mail anybody.
 */
class GmailActivity : Activity() {

    private lateinit var statusCard: LinearLayout
    private lateinit var inboxCard: LinearLayout
    private lateinit var clientField: EditText
    private var busy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        JarvisUi.applyTheme(AppSettings.isDarkTheme(this))
        val context = this
        val column = JarvisUi.column(context)

        column.addView(JarvisUi.title(context, "GMAIL"))
        column.addView(JarvisUi.caption(context, "AAPKE APNE GOOGLE CLOUD CLIENT ID SE"))

        column.addView(JarvisUi.heading(context, "1. OAUTH CLIENT ID"))
        column.addView(JarvisUi.body(context,
            "Google Cloud Console → APIs & Services → Credentials → OAuth client ID (type: Android ya " +
                "Desktop, PKCE). Client ID yahan paste karo aur usi project mein ye redirect URI " +
                "register karo:\n" + GmailPolicy.REDIRECT_URI + "\n\nScope: " + GmailPolicy.SCOPE +
                "\n\nBina client ID ke connect nahi hoga — main nakli inbox nahi dikhata."
        ))
        clientField = JarvisUi.field(context, "…apps.googleusercontent.com").apply {
            inputType = InputType.TYPE_CLASS_TEXT
            maxLines = 1
            setText(GmailAuth.clientId(context))
        }
        column.addView(clientField)
        column.addView(JarvisUi.actionButton(context, "CLIENT ID SAVE", "Sirf phone par encrypted", JarvisUi.ACCENT_SOFT) {
            if (GmailAuth.saveClientId(this, clientField.text?.toString().orEmpty())) {
                JarvisUi.toast(this, "Client ID save ho gaya.")
                render()
            } else {
                JarvisUi.toast(this, "Client ID …apps.googleusercontent.com jaisa hona chahiye.")
            }
        })

        column.addView(JarvisUi.heading(context, "2. STATUS"))
        statusCard = JarvisUi.panel(context)
        column.addView(statusCard)

        column.addView(JarvisUi.heading(context, "3. INBOX"))
        inboxCard = JarvisUi.panel(context)
        column.addView(inboxCard)

        column.addView(JarvisUi.heading(context, "4. MAIL BHEJO"))
        column.addView(JarvisUi.body(context,
            "Bhejne se pehle aapko ek confirmation dikhega (To, Subject, body). Emergency stop ON ho " +
                "ya voice authentication enable ho aur session na ho to bhejna band rahega."
        ))
        column.addView(JarvisUi.actionButton(context, "MAIL LIKHO", "Confirm karke bhejo", JarvisUi.ACCENT_SOFT) {
            composeMail()
        })

        column.addView(JarvisUi.heading(context, "HONEST LIMITS"))
        column.addView(JarvisUi.body(context,
            GmailPolicy.describe() + "\n\nIs module ka code poora hai par aapke client ID ke bina live " +
                "verify nahi ho sakta. Inbox preview me sirf latest messages dikhte hain; attachments, " +
                "labels aur search filters abhi UI me nahi hain."
        ))

        setContentView(JarvisUi.screen(context, column))
        render()
        showInboxPreview()
        handleRedirect(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleRedirect(intent)
    }

    override fun onResume() {
        super.onResume()
        if (::statusCard.isInitialized) render()
    }

    /** Called by the browser redirect (`com.jarvis.app://oauth2redirect?...`). */
    private fun handleRedirect(intent: Intent?) {
        val data = intent?.data?.toString().orEmpty()
        if (!data.startsWith(GmailPolicy.REDIRECT_SCHEME, ignoreCase = true)) return
        val expected = GmailAuth.snapshot(this).clientIdSaved
        if (!expected) {
            JarvisUi.toast(this, "Pehle client ID save karo.")
            return
        }
        runBusy("Google se permission check ho rahi hai…") {
            val result = GmailClient.exchangeRedirect(this, data)
            runOnUiThread {
                busy = false
                when (result.result) {
                    GmailAuth.CompleteResult.CONNECTED -> {
                        JarvisUi.toast(this, "Gmail connect ho gaya, Boss.")
                        refreshAccount()
                    }
                    else -> {
                        JarvisUi.toast(this, result.message.ifBlank { "Connect nahi hua." })
                        render()
                    }
                }
            }
        }
    }

    private fun render() {
        val context = this
        statusCard.removeAllViews()
        val snapshot = GmailAuth.snapshot(context)
        statusCard.addView(JarvisUi.heading(context,
            when {
                !snapshot.clientIdSaved -> "CLIENT ID SAVE NAHI HAI"
                snapshot.connected -> "CONNECTED" + (if (snapshot.account.isNotBlank()) " • " + snapshot.account else "")
                else -> "CLIENT ID SAVED • NOT CONNECTED"
            }
        ))
        statusCard.addView(JarvisUi.body(context,
            "Unread: " + snapshot.unread +
                "  •  Last sync: " + if (snapshot.syncedAt == 0L) "kabhi nahi" else timeAgo(snapshot.syncedAt) +
                "\nTokens sirf is phone par encrypted rehte hain. " +
                (if (snapshot.latest.isEmpty()) "" else "\n\nLatest:\n" + snapshot.latest.joinToString("\n"))
        ))

        if (snapshot.connected) {
            statusCard.addView(JarvisUi.plainButton(context, "SYNC INBOX") {
                runBusy("Inbox sync ho rahi hai…") {
                    try {
                        GmailClient.sync(this)
                        if (GmailAuth.account(this).isBlank()) GmailClient.accountEmail(this)
                        runOnUiThread { busy = false; render(); showInboxPreview() }
                    } catch (error: Exception) {
                        runOnUiThread { busy = false; JarvisUi.toast(this, error.message ?: "Sync fail.") }
                    }
                }
            })
            statusCard.addView(JarvisUi.plainButton(context, "DISCONNECT GMAIL") {
                AlertDialog.Builder(context)
                    .setTitle("Gmail disconnect?")
                    .setMessage("Access token aur cached subject list phone se delete ho jayenge.")
                    .setPositiveButton("DISCONNECT") { _, _ ->
                        GmailAuth.disconnect(context)
                        render()
                        showInboxPreview()
                        JarvisUi.toast(context, "Gmail disconnect ho gaya.")
                    }
                    .setNegativeButton("CANCEL", null)
                    .showJarvis3D()
            })
        } else {
            statusCard.addView(JarvisUi.plainButton(context, "CONNECT GMAIL") {
                if (!GmailAuth.hasClientId(context)) {
                    JarvisUi.toast(context, "Pehle client ID save karo.")
                    return@plainButton
                }
                val url = GmailAuth.beginAuth(context)
                if (url == null) {
                    JarvisUi.toast(context, "Auth URL ban nahi saka — client ID check karo.")
                    return@plainButton
                }
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    JarvisUi.toast(context, "Browser mein Google login complete karo, phir yahan wapas aao.")
                } catch (_: Exception) {
                    JarvisUi.toast(context, "Browser nahi mila. Gmail ko browser wale device par connect karo.")
                }
            })
        }
    }

    private fun showInboxPreview() {
        val context = this
        inboxCard.removeAllViews()
        val snapshot = GmailAuth.snapshot(context)
        if (!snapshot.connected) {
            inboxCard.addView(JarvisUi.body(context,
                "Connect karne ke baad yahan latest messages dikhenge. Abhi Gmail padha nahi ja sakta."
            ))
            return
        }
        if (snapshot.latest.isEmpty()) {
            inboxCard.addView(JarvisUi.body(context, "Koi cached message nahi. SYNC INBOX dabao."))
            return
        }
        snapshot.latest.forEach { line ->
            inboxCard.addView(JarvisUi.body(context, line))
        }
        inboxCard.addView(JarvisUi.plainButton(context, "POORA INBOX LOAD KARO") { loadInbox() })
    }

    private fun loadInbox() {
        val context = this
        runBusy("Inbox load ho raha hai…") {
            try {
                val messages = GmailClient.inbox(this, 8)
                runOnUiThread {
                    busy = false
                    inboxCard.removeAllViews()
                    if (messages.isEmpty()) {
                        inboxCard.addView(JarvisUi.body(context, "Inbox khaali hai ya messages nahi mile."))
                    } else {
                        messages.forEach { message -> inboxCard.addView(messageCard(message)) }
                    }
                }
            } catch (error: Exception) {
                runOnUiThread {
                    busy = false
                    inboxCard.removeAllViews()
                    inboxCard.addView(JarvisUi.body(context, error.message ?: "Inbox load nahi hua."))
                }
            }
        }
    }

    private fun messageCard(message: GmailParser.MailSummary): LinearLayout {
        val card = JarvisUi.panel(this)
        card.addView(JarvisUi.heading(this, (if (message.unread) "● " else "") + message.subject))
        card.addView(JarvisUi.body(this,
            message.from + "\n" + message.snippet +
                if (message.body.isBlank()) "" else "\n\n" + message.body.take(600)
        ))
        return card
    }

    private fun composeMail() {
        val context = this
        if (!GmailAuth.snapshot(context).connected) {
            JarvisUi.toast(context, "Pehle Gmail connect karo.")
            return
        }
        val decision = SafetyCenter.evaluate(context, "send_email_gmail")
        if (decision == SafetyCenter.Decision.DENY) {
            JarvisUi.toast(context,
                if (SafetyCenter.isKillSwitchActive(context)) "Emergency stop active hai."
                else "Voice authentication session nahi hai — pehle passphrase bolo."
            )
            return
        }
        val to = JarvisUi.field(context, "To (email address)").apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            maxLines = 1
        }
        val subject = JarvisUi.field(context, "Subject").apply { maxLines = 1 }
        val body = JarvisUi.field(context, "Message", multiline = true)
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(to)
            addView(subject)
            addView(body)
        }
        AlertDialog.Builder(context)
            .setTitle("Naya mail")
            .setView(box)
            .setPositiveButton("REVIEW") { _, _ ->
                confirmAndSend(
                    to.text?.toString().orEmpty().trim(),
                    subject.text?.toString().orEmpty().trim(),
                    body.text?.toString().orEmpty()
                )
            }
            .setNegativeButton("CANCEL", null)
            .showJarvis3D()
    }

    private fun confirmAndSend(to: String, subject: String, body: String) {
        val context = this
        if (!GmailParser.isProbablyEmail(to)) {
            JarvisUi.toast(context, "Email address theek nahi hai.")
            return
        }
        if (body.isBlank()) {
            JarvisUi.toast(context, "Message khaali hai.")
            return
        }
        AlertDialog.Builder(context)
            .setTitle("Ye mail bhejna hai?")
            .setMessage("To: " + to + "\nSubject: " + subject.ifBlank { "(no subject)" } +
                "\n\n" + body.take(1_200))
            .setPositiveButton("BHEJ DO") { _, _ ->
                if (SafetyCenter.evaluate(context, "send_email_gmail") != SafetyCenter.Decision.REQUIRE_APPROVAL) {
                    JarvisUi.toast(context, "Bhejna block ho gaya (safety setting badal gayi).")
                    return@setPositiveButton
                }
                val token = SafetyCenter.issueOneTimeApproval(context, "send_email_gmail", true)
                if (token == null ||
                    !SafetyCenter.consumeOneTimeApproval(context, "send_email_gmail", token)
                ) {
                    JarvisUi.toast(context, "Approval token nahi mila — mail nahi bheja.")
                    return@setPositiveButton
                }
                runBusy("Mail ja raha hai…") {
                    try {
                        GmailClient.send(context, to, subject, body)
                        runOnUiThread {
                            busy = false
                            JarvisUi.toast(context, "Mail bhej diya.")
                            render()
                        }
                    } catch (error: Exception) {
                        runOnUiThread {
                            busy = false
                            JarvisUi.toast(context, error.message ?: "Mail nahi gaya.")
                        }
                    }
                }
            }
            .setNegativeButton("CANCEL", null)
            .showJarvis3D()
    }

    private fun refreshAccount() {
        runBusy("Account check ho raha hai…") {
            try {
                GmailClient.accountEmail(this)
                GmailClient.sync(this)
                runOnUiThread {
                    busy = false
                    render()
                    showInboxPreview()
                }
            } catch (error: Exception) {
                runOnUiThread {
                    busy = false
                    render()
                    JarvisUi.toast(this, error.message ?: "Account check fail.")
                }
            }
        }
    }

    private fun runBusy(message: String, work: () -> Unit) {
        if (busy) {
            JarvisUi.toast(this, "Ek kaam chal raha hai — thoda ruko.")
            return
        }
        busy = true
        JarvisUi.toast(this, message)
        Thread {
            try {
                work()
            } catch (error: Exception) {
                runOnUiThread {
                    busy = false
                    JarvisUi.toast(this, error.message ?: "Kuch galat ho gaya.")
                }
            }
        }.start()
    }

    private fun timeAgo(at: Long): String {
        val minutes = ((System.currentTimeMillis() - at) / 60_000L).coerceAtLeast(0L)
        return when {
            minutes < 1 -> "abhi"
            minutes < 60 -> minutes.toString() + " min pehle"
            else -> {
                val format = SimpleDateFormat("dd MMM HH:mm", Locale.getDefault())
                format.format(Date(at))
            }
        }
    }
}
