package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AiTaskPolicyTest {
    @Test fun everyTaskHasALabelAndKey() {
        assertEquals(AiTaskPolicy.COUNT, (0 until AiTaskPolicy.COUNT).map { AiTaskPolicy.label(it) }.toSet().size)
        assertEquals(AiTaskPolicy.COUNT, (0 until AiTaskPolicy.COUNT).map { AiTaskPolicy.key(it) }.toSet().size)
        assertEquals("chat", AiTaskPolicy.key(AiTaskPolicy.CHAT))
        assertEquals("research", AiTaskPolicy.key(AiTaskPolicy.RESEARCH))
    }

    @Test fun unknownTasksClampToTheLastOne() {
        assertEquals(AiTaskPolicy.CHAT, AiTaskPolicy.normalize(-4))
        assertEquals(AiTaskPolicy.RESEARCH, AiTaskPolicy.normalize(99))
        assertEquals(AiTaskPolicy.ANALYSIS, AiTaskPolicy.normalize(AiTaskPolicy.ANALYSIS))
    }

    @Test fun keysAreSafePreferenceNames() {
        (0 until AiTaskPolicy.COUNT).forEach { task ->
            val key = AiTaskPolicy.key(task)
            assertTrue(key, key.all { it.isLetterOrDigit() })
            assertTrue(key, key.isNotBlank())
        }
    }

    @Test fun descriptionSaysCostIsAnEstimate() {
        val text = AiTaskPolicy.describe()
        assertTrue(text.contains("temperature"))
        assertTrue(text.contains("estimate") || text.contains("andaza"))
        assertTrue(text.contains("task"))
    }
}
