package com.jarvis

/**
 * The tasks that can each be pointed at a different AI model.
 *
 * The list is stable and small on purpose: every entry is a real call-site in the app, so
 * "model per task" never means a cosmetic dropdown that nothing reads.
 */
object AiTaskPolicy {
    const val CHAT = 0
    const val ANALYSIS = 1
    const val ENGINEERING = 2
    const val SIMULATION = 3
    const val RESEARCH = 4
    const val COUNT = 5

    fun normalize(task: Int): Int = task.coerceIn(0, COUNT - 1)

    fun label(task: Int): String = when (normalize(task)) {
        CHAT -> "Chat & voice replies"
        ANALYSIS -> "Analysis & predictions"
        ENGINEERING -> "Engineering assistant"
        SIMULATION -> "Scenario simulator"
        else -> "Research & explain"
    }

    fun key(task: Int): String = when (normalize(task)) {
        CHAT -> "chat"
        ANALYSIS -> "analysis"
        ENGINEERING -> "engineering"
        SIMULATION -> "simulation"
        else -> "research"
    }

    fun describe(): String =
        "Har task (chat, analysis, engineering, simulation, research) ka model, temperature aur " +
            "max tokens alag set ho sakta hai. Token count provider ke response se liya jaata hai; " +
            "jab provider usage na de to text length se andaza lagta hai, isliye cost estimate hai — " +
            "bill ki guarantee nahi."
}
