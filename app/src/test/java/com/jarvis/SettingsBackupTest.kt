package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsBackupTest {
    @Test fun defaultsCoverEveryAllowedField() {
        val defaults = SettingsBackup.defaults()
        assertEquals(SettingsBackup.fieldKeys().size, defaults.size)
        SettingsBackup.fieldKeys().forEach { assertTrue(defaults.containsKey(it)) }
    }

    @Test fun backupExportsOnlyAllowedKeys() {
        val json = SettingsBackup.export(
            mapOf(
                "theme_dark" to "false",
                "api_key_claude" to "sk-secret",
                "chat_history" to "[...]",
                "scheduled_reminders" to "[]"
            )
        )
        assertTrue(json.contains("theme_dark"))
        assertFalse(json.contains("sk-secret"))
        assertFalse(json.contains("chat_history"))
        assertFalse(json.contains("scheduled_reminders"))
        assertTrue(json.contains("\"version\":1"))
    }

    @Test fun exportAndImportRoundTrip() {
        val values = SettingsBackup.defaults().toMutableMap()
        values["theme_dark"] = "false"
        values["voice_language_mode"] = "2"
        values["voice_pitch"] = "1.15"
        values["dashboard_widget_order"] = "system,tasks"
        val result = SettingsBackup.parse(SettingsBackup.export(values))
        assertTrue(result.ok)
        assertTrue(result.rejected.isEmpty())
        assertEquals("false", result.values["theme_dark"])
        assertEquals("2", result.values["voice_language_mode"])
        assertEquals("1.15", result.values["voice_pitch"])
        assertEquals("system,tasks", result.values["dashboard_widget_order"])
    }

    @Test fun brokenJsonIsRejectedWithAMessage() {
        val broken = SettingsBackup.parse("{not json")
        assertFalse(broken.ok)
        assertTrue(broken.error!!.contains("JSON"))
        assertFalse(SettingsBackup.parse("").ok)
        assertFalse(SettingsBackup.parse("{\"version\":1}").ok)
    }

    @Test fun unsupportedVersionIsRejected() {
        val result = SettingsBackup.parse("{\"version\":99,\"settings\":{\"theme_dark\":\"true\"}}")
        assertFalse(result.ok)
        assertTrue(result.error!!.contains("version"))
    }

    @Test fun unknownAndOutOfRangeKeysAreReported() {
        val json = SettingsBackup.export(
            mapOf(
                "voice_language_mode" to "2",
                "voice_pitch" to "5.0",
                "voice_gender" to "9"
            )
        ) + ""
        val result = SettingsBackup.parse(json)
        assertTrue(result.ok)
        assertEquals("2", result.values["voice_language_mode"])
        assertFalse(result.values.containsKey("voice_pitch"))
        assertTrue(result.rejected.contains("voice_pitch"))
        assertTrue(result.rejected.contains("voice_gender"))

        val withUnknown = SettingsBackup.parse(
            "{\"version\":1,\"settings\":{\"theme_dark\":\"true\",\"api_key\":\"abc\"}}"
        )
        assertTrue(withUnknown.ok)
        assertTrue(withUnknown.rejected.contains("api_key"))
        assertFalse(withUnknown.values.containsKey("api_key"))
    }

    @Test fun coercionAcceptsOnlySafeValues() {
        val bool = SettingsBackup.field("theme_dark")!!
        assertEquals("true", SettingsBackup.coerce(bool, "1"))
        assertEquals("false", SettingsBackup.coerce(bool, "FALSE"))
        assertNull(SettingsBackup.coerce(bool, "yes"))

        val mode = SettingsBackup.field("voice_language_mode")!!
        assertEquals("2", SettingsBackup.coerce(mode, "2"))
        assertNull(SettingsBackup.coerce(mode, "9"))
        assertNull(SettingsBackup.coerce(mode, "two"))

        val pitch = SettingsBackup.field("voice_pitch")!!
        assertEquals("1.15", SettingsBackup.coerce(pitch, "1.15"))
        assertNull(SettingsBackup.coerce(pitch, "NaN"))

        val order = SettingsBackup.field("dashboard_widget_order")!!
        assertEquals("tasks,email", SettingsBackup.coerce(order, "tasks,email"))
        assertNull(SettingsBackup.coerce(order, "api_key=tasks"))
        assertNull(SettingsBackup.coerce(order, "x".repeat(1200)))
    }

    @Test fun oversizedBackupIsRejected() {
        assertFalse(SettingsBackup.parse("x".repeat(SettingsBackup.MAX_JSON_LENGTH + 10)).ok)
    }

    @Test fun describeExplainsWhatHappened() {
        val ok = SettingsBackup.parse("{\"version\":1,\"settings\":{\"theme_dark\":\"true\"}}")
        assertTrue(SettingsBackup.describe(ok).contains("restore"))
        val partial = SettingsBackup.parse(
            "{\"version\":1,\"settings\":{\"theme_dark\":\"true\",\"nope\":\"1\"}}"
        )
        assertTrue(SettingsBackup.describe(partial).contains("chhod"))
    }

    @Test fun secretLookingFieldsAreNeverInTheAllowList() {
        val keys = SettingsBackup.fieldKeys().map { it.lowercase() }
        listOf("key", "password", "token", "history", "memory", "reminder", "vault", "chat",
            "lock", "auth", "pin", "phrase").forEach { bad ->
            assertTrue("secret key leaked: $bad", keys.none { it.contains(bad) })
        }
    }
}
