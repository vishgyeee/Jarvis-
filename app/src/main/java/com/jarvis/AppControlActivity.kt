package com.jarvis

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.text.InputType
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout

/**
 * Per-app control list. The user decides which apps Jarvis may open or drive.
 * Banking/UPI/wallet apps can never be added, whatever the user taps.
 */
class AppControlActivity : Activity() {

    private data class AppEntry(val label: String, val packageName: String, val sensitive: Boolean)

    private lateinit var searchField: EditText
    private lateinit var listBox: LinearLayout
    private lateinit var allowAllCheck: CheckBox
    private var apps: List<AppEntry> = emptyList()
    private var query: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        JarvisUi.applyTheme(AppSettings.isDarkTheme(this))
        val context = this
        val column = JarvisUi.column(context)

        column.addView(JarvisUi.title(context, "APP CONTROL"))
        column.addView(JarvisUi.caption(context, "KAUN SA APP JARVIS CHALA SAKTA HAI"))

        val masterCard = JarvisUi.panel(context)
        allowAllCheck = CheckBox(context).apply {
            text = "Saare apps allow karo (banking/UPI chhod kar)"
            textSize = 13.5f
            setTextColor(JarvisUi.TEXT)
            isChecked = AppControlStore.allowAll(context)
            setOnCheckedChangeListener { _, checked ->
                AppControlStore.setAllowAll(context, checked)
                renderList()
            }
        }
        masterCard.addView(allowAllCheck)
        masterCard.addView(JarvisUi.body(context,
            "Off karne par sirf niche tick kiye gaye apps chalu honge. Banking, UPI aur wallet apps " +
                "kisi bhi haal mein Jarvis khud control nahi karta — wahan aap khud app khol sakte ho."
        ))
        column.addView(masterCard)

        searchField = JarvisUi.field(context, "App search karo...").apply {
            inputType = InputType.TYPE_CLASS_TEXT
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: android.text.Editable?) {
                    query = s?.toString().orEmpty()
                    renderList()
                }
            })
        }
        column.addView(searchField)

        listBox = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        column.addView(listBox)

        column.addView(JarvisUi.plainButton(context, "Default par reset karo") {
            AppControlStore.reset(context)
            renderList()
            JarvisUi.toast(context, "App control default par reset ho gaya.")
        })

        setContentView(JarvisUi.screen(context, column))
        loadApps()
        renderList()
    }

    private fun loadApps() {
        apps = try {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            packageManager.queryIntentActivities(intent, 0)
                .map { info ->
                    val pkg = info.activityInfo?.packageName.orEmpty()
                    AppEntry(
                        label = info.loadLabel(packageManager).toString(),
                        packageName = pkg,
                        sensitive = AppControlPolicy.isSensitivePackage(pkg) ||
                            AppControlPolicy.isSensitivePackage(info.loadLabel(packageManager).toString())
                    )
                }
                .filter { it.packageName.isNotEmpty() }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
                .take(300)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun renderList() {
        val context = this
        listBox.removeAllViews()
        val allowAll = AppControlStore.allowAll(context)
        if (allowAllCheck.isChecked != allowAll) allowAllCheck.isChecked = allowAll
        val allowed = AppControlStore.allowed(context)
        val needle = query.trim().lowercase()
        val filtered = if (needle.isEmpty()) apps
        else apps.filter {
            it.label.lowercase().contains(needle) || it.packageName.lowercase().contains(needle)
        }

        if (filtered.isEmpty()) {
            listBox.addView(JarvisUi.body(context, "Koi app nahi mila."))
            return
        }

        filtered.forEach { app ->
            val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            val check = CheckBox(context).apply {
                text = app.label
                textSize = 13f
                setTextColor(JarvisUi.TEXT)
                isChecked = AppControlPolicy.canControl(app.packageName, allowed, allowAll)
                if (app.sensitive) {
                    isEnabled = false
                    text = app.label + "  (banking/UPI — blocked)"
                } else {
                    setOnCheckedChangeListener { _, checked ->
                        if (AppControlStore.allowAll(context)) {
                        // Preserve the currently visible safe apps when switching from allow-all.
                        // The clicked checkbox then applies the user's actual change.
                        val selected = apps.filterNot { it.sensitive }
                            .map { it.packageName }.toSet()
                        val next = if (checked) selected else selected - app.packageName
                        AppControlStore.setSelectedPackages(context, next)
                        allowAllCheck.isChecked = false
                    } else {
                        AppControlStore.setAllowed(context, app.packageName, checked)
                    }
                    }
                }
            }
            row.addView(check, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            listBox.addView(row)
        }
        listBox.addView(JarvisUi.gap(context, 8))
        listBox.addView(JarvisUi.body(context,
            filtered.size.toString() + " apps dikh rahe hain (total " + apps.size + ")."
        ))
    }
}
