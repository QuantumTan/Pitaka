package com.pitaka.app.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PitakaDatabaseSafetyTest {

    @Test
    fun exportedSchemaV1_existsAndContainsAllTenCoreTables() {
        val schemaFile = listOf(
            File("schemas/com.pitaka.app.data.local.PitakaDatabase/1.json"),
            File("app/schemas/com.pitaka.app.data.local.PitakaDatabase/1.json"),
        ).firstOrNull { it.exists() }
            ?: error("Exported Room schema 1.json was not found; ensure exportSchema = true")

        val json = schemaFile.readText()
        assertTrue("Expected schema version 1 in 1.json", json.contains("\"version\": 1"))

        val expectedTables = listOf(
            "wallets",
            "savings_goals",
            "savings_goal_allocations",
            "categories",
            "transactions",
            "bill_rules",
            "bill_occurrences",
            "people",
            "debts",
            "debt_payments",
        )
        expectedTables.forEach { table ->
            assertTrue("Expected table '$table' in exported schema 1.json", json.contains("\"tableName\": \"$table\""))
        }
    }

    @Test
    fun databaseConfig_neverAllowsDestructiveMigration() {
        assertFalse(
            "Production database must never use destructive migration",
            PitakaDatabase.ALLOW_DESTRUCTIVE_MIGRATION,
        )
        assertEquals("pitaka.db", PitakaDatabase.DATABASE_NAME)
        assertEquals(0, PitakaMigrations.ALL.size)
    }
}
