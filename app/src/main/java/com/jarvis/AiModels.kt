package com.jarvis

/**
 * Single place for cloud AI model IDs. Provider IDs elsewhere: 0 Claude, 1 Gemini, 2 OpenRouter.
 *
 * gemini-2.0-flash was shut down by Google on 2026-06-01, so Gemini requests must use a current model.
 */
object AiModels {
    const val CLAUDE = "claude-opus-5-5"
    const val GEMINI = "gemini-3.8-flash"
    const val OPENROUTER = "qwen/qwen3.6-plus-preview:free"
    const val GEMINI_URL =
        "https://generativelanguage.googleapis.com/v1beta/models/$GEMINI:generateContent"
}
