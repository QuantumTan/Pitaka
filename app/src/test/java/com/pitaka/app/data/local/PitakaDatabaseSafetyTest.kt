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

        val schemaV8 = findSchemaFile(8)
        val jsonV8 = schemaV8.readText()
        assertTrue("Expected schema version 8 in 8.json", jsonV8.contains("\"version\": 8"))
        assertTrue("Expected excludeFromTotal column in 8.json", jsonV8.contains("\"columnName\": \"excludeFromTotal\""))
        assertTrue("Expected creditLimitCentavos column in 8.json", jsonV8.contains("\"columnName\": \"creditLimitCentavos\""))
        assertTrue("Expected labels table in 8.json", jsonV8.contains("\"tableName\": \"labels\""))
        assertTrue("Expected transaction_labels table in 8.json", jsonV8.contains("\"tableName\": \"transaction_labels\""))
        assertTrue("Expected periodType column in 8.json", jsonV8.contains("\"columnName\": \"periodType\""))
        assertTrue("Expected rolloverEnabled column in 8.json", jsonV8.contains("\"columnName\": \"rolloverEnabled\""))

        val schemaV9 = findSchemaFile(9)
        val jsonV9 = schemaV9.readText()
        assertTrue("Expected schema version 9 in 9.json", jsonV9.contains("\"version\": 9"))
        assertTrue(
            "Expected transactions isArchived index in 9.json",
            jsonV9.contains("index_transactions_isArchived_occurredAtMillis"),
        )

        val schemaV10 = findSchemaFile(10)
        val jsonV10 = schemaV10.readText()
        assertTrue("Expected schema version 10 in 10.json", jsonV10.contains("\"version\": 10"))
        assertTrue("Expected challenges table in 10.json", jsonV10.contains("\"tableName\": \"challenges\""))
        assertTrue("Expected challenge_rules table in 10.json", jsonV10.contains("\"tableName\": \"challenge_rules\""))
        assertTrue("Expected challenge_slips table in 10.json", jsonV10.contains("\"tableName\": \"challenge_slips\""))
    }

    @Test
    fun databaseConfig_neverAllowsDestructiveMigration() {
        assertFalse(
            "Production database must never use destructive migration",
            PitakaDatabase.ALLOW_DESTRUCTIVE_MIGRATION,
        )
        assertEquals("pitaka.db", PitakaDatabase.DATABASE_NAME)
        assertEquals(9, PitakaMigrations.ALL.size)
        assertEquals(6, PitakaMigrations.MIGRATION_6_7.startVersion)
        assertEquals(7, PitakaMigrations.MIGRATION_6_7.endVersion)
        assertEquals(7, PitakaMigrations.MIGRATION_7_8.startVersion)
        assertEquals(8, PitakaMigrations.MIGRATION_7_8.endVersion)
        assertEquals(8, PitakaMigrations.MIGRATION_8_9.startVersion)
        assertEquals(9, PitakaMigrations.MIGRATION_8_9.endVersion)
        assertEquals(9, PitakaMigrations.MIGRATION_9_10.startVersion)
        assertEquals(10, PitakaMigrations.MIGRATION_9_10.endVersion)
    }

    private fun findSchemaFile(version: Int): File {
        return listOf(
            File("schemas/com.pitaka.app.data.local.PitakaDatabase/$version.json"),
            File("app/schemas/com.pitaka.app.data.local.PitakaDatabase/$version.json"),
        ).firstOrNull { it.exists() }
            ?: error("Exported Room schema $version.json was not found; ensure exportSchema = true")
    }
}
