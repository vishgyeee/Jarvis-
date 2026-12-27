package com.jarvis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsCatalogTest {
    @Test fun everyEntryHasAUniqueStableId() {
        val ids = SettingsCatalog.entries.map { it.id }
        assertEquals(ids.size, ids.distinct().size)
        assertTrue(ids.isNotEmpty())
        SettingsCatalog.entries.forEach { assertTrue(it.title.isNotBlank()) }
    }

    @Test fun everySectionHasAtLeastOneEntry() {
        SettingsCatalog.Section.entries.forEach { section ->
            assertTrue(
                "section ${section.id} is empty",
                SettingsCatalog.entries.any { it.section == section }
            )
        }
    }

    @Test fun emptyQueryReturnsEverything() {
        assertEquals(SettingsCatalog.entries, SettingsCatalog.search(""))
        assertEquals(SettingsCatalog.entries, SettingsCatalog.search("   "))
    }

    @Test fun searchMatchesTitlesSummariesAndKeywords() {
        assertTrue(SettingsCatalog.search("voice").any { it.id == SettingsCatalog.VOICE_GENDER })
        assertTrue(SettingsCatalog.search("hinglish").any { it.id == SettingsCatalog.LANGUAGE })
        // Section keywords are included, so "pitch" still surfaces the pitch row.
        assertTrue(SettingsCatalog.search("pitch").any { it.id == SettingsCatalog.PITCH })
        val backup = SettingsCatalog.search("backup").map { it.id }
        assertTrue(backup.contains(SettingsCatalog.BACKUP_EXPORT))
        assertTrue(backup.contains(SettingsCatalog.BACKUP_IMPORT))
    }

    @Test fun multiTokenSearchRequiresEveryToken() {
        assertTrue(SettingsCatalog.search("voice pitch").any { it.id == SettingsCatalog.PITCH })
        assertTrue(SettingsCatalog.search("voice zzz").isEmpty())
    }

    @Test fun unknownQueryReturnsNothing() {
        assertTrue(SettingsCatalog.search("no-such-setting").isEmpty())
        assertTrue(SettingsCatalog.groupedSearch("no-such-setting").isEmpty())
    }

    @Test fun groupedSearchKeepsSectionOrderAndFilters() {
        val grouped = SettingsCatalog.groupedSearch("voice")
        assertTrue(grouped.isNotEmpty())
        val sectionIndexes = grouped.map { it.first.ordinal }
        assertEquals(sectionIndexes.sorted(), sectionIndexes)
        grouped.forEach { (_, rows) -> assertTrue(rows.isNotEmpty()) }
    }

    @Test fun entryLookupByStableIds() {
        assertEquals(SettingsCatalog.THEME, SettingsCatalog.entry(SettingsCatalog.THEME)!!.id)
        assertEquals(SettingsCatalog.Section.PRIVACY, SettingsCatalog.entry(SettingsCatalog.BACKUP_EXPORT)!!.section)
        assertNull(SettingsCatalog.entry("nope"))
    }

    @Test fun dangerousSettingsAreNotToggleRows() {
        // API keys and consent stay on the main screen; the catalogue only points at them.
        assertEquals(SettingsCatalog.Kind.ACTION, SettingsCatalog.entry(SettingsCatalog.AI_TEST)!!.kind)
        assertEquals(SettingsCatalog.Kind.INFO, SettingsCatalog.entry(SettingsCatalog.AI_STATUS)!!.kind)
        assertTrue(SettingsCatalog.entries.none { it.title.contains("api key", ignoreCase = true) && it.kind == SettingsCatalog.Kind.TOGGLE })
    }
}
