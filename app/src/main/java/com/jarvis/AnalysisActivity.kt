package com.jarvis

import android.app.Activity
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale

/**
 * AI Analysis & Predictions screen. Everything runs on-device: the numbers and text never
 * leave the phone, and predictions are clearly labelled as straight-line extrapolations.
 */
class AnalysisActivity : Activity() {

    private lateinit var numbersField: android.widget.EditText
    private lateinit var textField: android.widget.EditText
    private lateinit var resultView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        JarvisUi.applyTheme(AppSettings.isDarkTheme(this))
        val context = this
        val column = JarvisUi.column(context)

        column.addView(JarvisUi.title(context, "ANALYSIS LAB"))
        column.addView(JarvisUi.caption(context, "TRENDS  •  PREDICTIONS  •  TEXT INSIGHT"))

        column.addView(JarvisUi.heading(context, "1. NUMBERS"))
        numbersField = JarvisUi.field(context, "Values likho: 10, 20, 30, 45", multiline = true)
        column.addView(numbersField)
        column.addView(JarvisUi.actionButton(context, "ANALYSE NUMBERS", "Stats + trend + next 3 steps",
            0xFF59E4B8.toInt()) {
            analyseNumbers()
        })

        column.addView(JarvisUi.heading(context, "2. TEXT"))
        textField = JarvisUi.field(context, "Notes, message ya paragraph paste karo", multiline = true)
        column.addView(textField)
        column.addView(JarvisUi.actionButton(context, "ANALYSE TEXT", "Sentiment, keywords, action items",
            0xFFB78CFF.toInt()) {
            analyseText()
        })

        column.addView(JarvisUi.heading(context, "RESULT"))
        resultView = JarvisUi.body(context, "Abhi kuch analyse nahi kiya.")
        column.addView(JarvisUi.panel(context).apply { addView(resultView) })

        column.addView(JarvisUi.heading(context, "HONEST LIMITS"))
        column.addView(JarvisUi.body(context,
            "Prediction sirf pichle numbers ki seedhi line (least squares) aage badhata hai. " +
                "Market, mausam ya kisi bahar ki ghatna ka andaza nahi lagata. Text analysis " +
                "keyword counting hai — asli language model nahi. Koi data upload nahi hota."
        ))

        AiExplain.attach(this, column, AiTaskPolicy.ANALYSIS, "RESULT KO AI SE SAMJHAO") {
            resultView.text.toString()
        }

        setContentView(JarvisUi.screen(context, column))
    }

    private fun analyseNumbers() {
        val values = InputParsing.parseNumbers(numbersField.text.toString())
        if (values == null) {
            resultView.text = "Numbers samajh nahi aaye. Sirf digits, comma aur dot use karo (jaise 10, 20.5, 30)."
            return
        }
        val series = AnalysisEngine.summarize(values)
        if (series == null) {
            resultView.text = "Kam se kam 2 numbers chahiye. Aapne " + values.size + " diye."
            return
        }
        val text = StringBuilder()
        text.appendLine("Values: " + series.count)
        text.appendLine("Min " + fmt(series.minimum) + "  •  Max " + fmt(series.maximum))
        text.appendLine("Mean " + fmt(series.mean) + "  •  Median " + fmt(series.median))
        text.appendLine("Change: " + fmt(series.changePercent) + "% (" + series.trend + ")")
        AnalysisEngine.volatilityPercent(values)?.let {
            text.appendLine("Volatility: " + fmt(it) + "% (kam = zyada stable)")
        }
        val prediction = AnalysisEngine.predict(values)
        if (prediction == null) {
            text.appendLine()
            text.appendLine("Prediction ke liye kam se kam 3 numbers chahiye.")
        } else {
            text.appendLine()
            text.appendLine("Next values: " + prediction.nextValues.joinToString(", ") { fmt(it) })
            text.appendLine("Trend: " + prediction.direction + " (" + fmt(prediction.slopePerStep) + " per step)")
            text.appendLine("Pattern fit: " + prediction.fitPercent + "% — " + prediction.confidence)
            text.appendLine("Assumption: " + prediction.assumption)
        }
        resultView.text = text.toString().trim()
    }

    private fun analyseText() {
        val raw = textField.text.toString()
        if (raw.isBlank()) {
            resultView.text = "Pehle koi text likho ya paste karo."
            return
        }
        val insight = AnalysisEngine.analyzeText(raw)
        val text = StringBuilder()
        text.appendLine("Words: " + insight.words + "  •  Sentences: " + insight.sentences + "  •  Questions: " + insight.questions)
        text.appendLine("Sentiment: " + insight.sentiment + " (score " + insight.sentimentScore + ")")
        text.appendLine("Keywords: " + (if (insight.keywords.isEmpty()) "koi clear keyword nahi" else insight.keywords.joinToString(", ")))
        if (insight.actionItems.isEmpty()) {
            text.appendLine("Action items: koi 'todo' / 'action' line nahi mili")
        } else {
            text.appendLine("Action items:")
            insight.actionItems.forEach { text.appendLine("• " + InputParsing.abbreviate(it, 110)) }
        }
        resultView.text = text.toString().trim()
    }

    private fun fmt(value: Double): String =
        String.format(Locale.US, "%.2f", value)
}
