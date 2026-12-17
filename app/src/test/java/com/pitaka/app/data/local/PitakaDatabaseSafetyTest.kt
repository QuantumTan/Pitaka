package com.pitaka.app.data.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PitakaDatabaseSafetyTest {

    @Test
    fun exportedSchemasV1ToV7_existAndContainAllExpectedTables() {
        val schemaV1 = findSchemaFile(1)
        val jsonV1 = schemaV1.readText()
        assertTrue("Expected schema version 1 in 1.json", jsonV1.contains("\"version\": 1"))

        val schemaV7 = findSchemaFile(7)
        val jsonV7 = schemaV7.readText()
        assertTrue("Expected schema version 7 in 7.json", jsonV7.contains("\"version\": 7"))

        val coreTables = listOf(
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
        coreTables.forEach { table ->
            assertTrue("Expected table '$table' in 1.json", jsonV1.contains("\"tableName\": \"$table\""))
            assertTrue("Expected table '$table' in 7.json", jsonV7.contains("\"tableName\": \"$table\""))
        }

        assertTrue("Expected entry_templates table in 7.json", jsonV7.contains("\"tableName\": \"entry_templates\""))
        assertTrue("Expected category_budgets table in 7.json", jsonV7.contains("\"tableName\": \"category_budgets\""))
        assertTrue("Expected receiptFileName column in 7.json", jsonV7.contains("\"columnName\": \"receiptFileName\""))
        assertTrue("Expected routine_rules table in 7.json", jsonV7.contains("\"tableName\": \"routine_rules\""))
        assertTrue("Expected routine_occurrences table in 7.json", jsonV7.contains("\"tableName\": \"routine_occurrences\""))
        assertFalse("sync_outbox must be removed in offline-only v7", jsonV7.contains("\"tableName\": \"sync_outbox\""))
        assertFalse("sync_state must be removed in offline-only v7", jsonV7.contains("\"tableName\": \"sync_state\""))
    }

    @Test
    fun databaseConfig_neverAllowsDestructiveMigration() {
        assertFalse(
            "Production database must never use destructive migration",
            PitakaDatabase.ALLOW_DESTRUCTIVE_MIGRATION,
        )
        assertEquals("pitaka.db", PitakaDatabase.DATABASE_NAME)
        assertEquals(6, PitakaMigrations.ALL.size)
        assertEquals(6, PitakaMigrations.MIGRATION_6_7.startVersion)
        assertEquals(7, PitakaMigrations.MIGRATION_6_7.endVersion)
    }

    private fun findSchemaFile(version: Int): File {
        return listOf(
            File("schemas/com.pitaka.app.data.local.PitakaDatabase/$version.json"),
            File("app/schemas/com.pitaka.app.data.local.PitakaDatabase/$version.json"),
        ).firstOrNull { it.exists() }
            ?: error("Exported Room schema $version.json was not found; ensure exportSchema = true")
    }
}
