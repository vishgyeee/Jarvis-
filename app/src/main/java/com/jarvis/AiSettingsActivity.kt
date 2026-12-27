package com.jarvis

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.text.InputType
import android.widget.Button
import android.widget.LinearLayout
import java.util.Locale

/**
 * AI model settings: one card per task with provider, model, temperature and max tokens, plus
 * fallback provider, example prices and the local usage/cost counters.
 *
 * Every value written here goes through [AiModelStore], which clamps and validates it, so a broken
 * stored value can never reach a network request.
 */
class AiSettingsActivity : Activity() {

    private lateinit var listBox: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        JarvisUi.applyTheme(AppSettings.isDarkTheme(this))
        val context = this
        val column = JarvisUi.column(context)

        column.addView(JarvisUi.title(context, "AI MODEL SETTINGS"))
        column.addView(JarvisUi.caption(context, "HAR TASK KA APNA MODEL"))
        column.addView(JarvisUi.body(context,
            "Chat, analysis, engineering, simulation aur research — har task ka provider, model, " +
                "temperature aur max tokens alag set ho sakta hai. Provider AUTO par main screen ka " +
                "selection use hota hai."
        ))

        listBox = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        column.addView(listBox)

        column.addView(JarvisUi.heading(context, "HONEST LIMITS"))
        column.addView(JarvisUi.body(context, AiTaskPolicy.describe() + "\n\n" + AiUsage.describe()))

        setContentView(JarvisUi.screen(context, column))
        render()
    }

    override fun onResume() {
        super.onResume()
        if (::listBox.isInitialized) render()
    }

    private fun render() {
        val context = this
        listBox.removeAllViews()
        for (task in 0 until AiTaskPolicy.COUNT) {
            listBox.addView(taskCard(context, task))
            listBox.addView(JarvisUi.gap(context, 8))
        }
        listBox.addView(fallbackCard(context))
        listBox.addView(JarvisUi.gap(context, 8))
        listBox.addView(pricingCard(context))
        listBox.addView(JarvisUi.gap(context, 8))
        listBox.addView(usageCard(context))
        listBox.addView(JarvisUi.gap(context, 8))
    }

    private fun taskCard(context: Context, task: Int): LinearLayout {
        val route = AiRouter.route(context, task)
        val profile = route.profile
        val card = JarvisUi.panel(context)
        card.addView(JarvisUi.heading(context, AiTaskPolicy.label(task)))
        card.addView(JarvisUi.body(context, AiRouter.describe(route)))

        card.addView(buttonRow(
            context,
            JarvisUi.plainButton(context, "PROVIDER: " + providerLabel(profile)) {
                // AUTO -> Claude -> Gemini -> OpenRouter -> AUTO
                val next = when {
                    profile.autoProvider -> 0
                    profile.provider + 1 >= AiProviders.COUNT -> AiModelPolicy.AUTO_PROVIDER
                    else -> profile.provider + 1
                }
                AiModelStore.setProvider(context, task, next)
                render()
            },
            JarvisUi.plainButton(context, "MODEL") { editModel(context, task, profile.model) }
        ))

        card.addView(buttonRow(
            context,
            JarvisUi.plainButton(context, "TEMP " + String.format(Locale.US, "%.1f", profile.temperature)) {
                AiModelStore.setTemperature(context, task, AiModelPolicy.stepTemperature(profile.temperature, true))
                render()
            },
            JarvisUi.plainButton(context, "TEMP -") {
                AiModelStore.setTemperature(context, task, AiModelPolicy.stepTemperature(profile.temperature, false))
                render()
            },
            JarvisUi.plainButton(context, "TOKENS " + profile.maxTokens) {
                AiModelStore.setMaxTokens(context, task, AiModelPolicy.stepTokens(profile.maxTokens, true))
                render()
            },
            JarvisUi.plainButton(context, "TOKENS -") {
                AiModelStore.setMaxTokens(context, task, AiModelPolicy.stepTokens(profile.maxTokens, false))
                render()
            }
        ))

        card.addView(JarvisUi.plainButton(context, "IS TASK KO DEFAULT KARO") {
            AiModelStore.resetTask(context, task)
            render()
            JarvisUi.toast(context, AiTaskPolicy.label(task) + " default par reset ho gaya.")
        })
        return card
    }

    private fun providerLabel(profile: AiModelPolicy.Profile): String =
        if (profile.autoProvider) "AUTO (" + AiProviders.name(profile.provider) + ")"
        else AiProviders.name(profile.provider)

    private fun fallbackCard(context: Context): LinearLayout {
        val card = JarvisUi.panel(context)
        val fallback = AiModelStore.fallback(context)
        card.addView(JarvisUi.heading(context, "FALLBACK PROVIDER"))
        card.addView(JarvisUi.body(context,
            "Primary provider fail ho (network, quota, retired model) to Jarvis is provider ko try " +
                "karega — sirf tab jab uski API key saved ho.\nAbhi: " +
                (if (fallback == AiModelPolicy.AUTO_PROVIDER) "koi nahi (fallback OFF)"
                else AiProviders.name(fallback))
        ))
        card.addView(buttonRow(
            context,
            JarvisUi.plainButton(context, if (fallback == AiModelPolicy.AUTO_PROVIDER) "FALLBACK: OFF"
            else "FALLBACK: " + AiProviders.name(fallback)) {
                val next = when (fallback) {
                    AiModelPolicy.AUTO_PROVIDER -> 0
                    in 0 until AiProviders.COUNT - 1 -> fallback + 1
                    else -> AiModelPolicy.AUTO_PROVIDER
                }
                AiModelStore.setFallback(context, next)
                render()
            },
            JarvisUi.plainButton(context, "KEYS CHECK") {
                val lines = (0 until AiProviders.COUNT).map { index ->
                    AiProviders.name(index) + ": " + if (AiProviders.hasKey(context, index)) "key saved" else "key nahi"
                }
                JarvisUi.dialog(context, "API keys", lines.joinToString("\n"))
            }
        ))
        return card
    }

    private fun pricingCard(context: Context): LinearLayout {
        val card = JarvisUi.panel(context)
        card.addView(JarvisUi.heading(context, "COST KE LIYE PRICE (ESTIMATE)"))
        card.addView(JarvisUi.body(context,
            "Usage cost in example prices se calculate hoti hai. Provider ke actual bill ke liye " +
                "uska dashboard dekho — price change karne par sirf naye requests par asar padega."
        ))
        for (provider in 0 until AiProviders.COUNT) {
            card.addView(JarvisUi.body(context,
                AiProviders.name(provider) + ": $" + dollars(AiModelStore.priceIn(context, provider)) +
                    " in / $" + dollars(AiModelStore.priceOut(context, provider)) + " out per 1M tokens"
            ))
            card.addView(JarvisUi.plainButton(context, AiProviders.name(provider).uppercase() + " PRICE EDIT") {
                editPrice(context, provider)
            })
        }
        card.addView(JarvisUi.plainButton(context, "PRICE DEFAULT KARO") {
            AiModelStore.resetPrices(context)
            render()
            JarvisUi.toast(context, "Prices default par reset ho gayi.")
        })
        return card
    }

    private fun usageCard(context: Context): LinearLayout {
        val card = JarvisUi.panel(context)
        card.addView(JarvisUi.heading(context, "USAGE & COST (LOCAL)"))
        for (task in 0 until AiTaskPolicy.COUNT) {
            card.addView(JarvisUi.body(context,
                AiTaskPolicy.label(task) + ": " + AiUsage.format(AiModelStore.usage(context, task))
            ))
        }
        card.addView(JarvisUi.body(context, "TOTAL: " + AiUsage.format(AiModelStore.totalUsage(context))))
        card.addView(JarvisUi.plainButton(context, "USAGE RESET KARO") {
            AiModelStore.resetUsage(context)
            render()
            JarvisUi.toast(context, "Usage counters reset ho gaye.")
        })
        return card
    }

    private fun buttonRow(context: Context, vararg buttons: Button): LinearLayout {
        val row = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        for (button in buttons) {
            row.addView(button, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        return row
    }

    private fun editModel(context: Context, task: Int, current: String) {
        val field = JarvisUi.field(context, "Model ID").apply {
            setText(current)
            inputType = InputType.TYPE_CLASS_TEXT
            maxLines = 1
        }
        AlertDialog.Builder(context)
            .setTitle(AiTaskPolicy.label(task) + " model")
            .setMessage("Provider ka exact model ID likho (jaise claude-opus-5-5). Khali chhodne par " +
                "provider ka default model use hoga.")
            .setView(field)
            .setPositiveButton("SAVE") { _, _ ->
                if (!AiModelStore.setModel(context, task, field.text?.toString().orEmpty())) {
                    JarvisUi.toast(context, "Model ID theek nahi hai (letters chahiye, 120 se kam).")
                }
                render()
            }
            .setNegativeButton("CANCEL", null)
            .showJarvis3D()
    }

    private fun editPrice(context: Context, provider: Int) {
        val input = JarvisUi.field(context, "Input $ per 1M tokens").apply {
            setText(dollars(AiModelStore.priceIn(context, provider)))
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            maxLines = 1
        }
        val output = JarvisUi.field(context, "Output $ per 1M tokens").apply {
            setText(dollars(AiModelStore.priceOut(context, provider)))
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            maxLines = 1
        }
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(input)
            addView(output)
        }
        AlertDialog.Builder(context)
            .setTitle(AiProviders.name(provider) + " price")
            .setMessage("Dollar per 1M tokens. Free model ke liye 0 likho.")
            .setView(box)
            .setPositiveButton("SAVE") { _, _ ->
                val inMicros = parseDollars(input.text?.toString())
                val outMicros = parseDollars(output.text?.toString())
                if (inMicros == null || outMicros == null) {
                    JarvisUi.toast(context, "Price number mein likho (0 se 50).")
                } else {
                    AiModelStore.setPrice(context, provider, inMicros, outMicros)
                    render()
                }
            }
            .setNegativeButton("CANCEL", null)
            .showJarvis3D()
    }

    private fun dollars(micros: Int): String = String.format(Locale.US, "%.2f", micros / 1_000_000.0)

    private fun parseDollars(raw: String?): Int? {
        val value = raw?.trim()?.toDoubleOrNull() ?: return null
        if (value.isNaN() || value < 0 || value > 50) return null
        return Math.round(value * 1_000_000.0).toInt()
    }
}
