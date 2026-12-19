package com.pitaka.app.data.sync

import com.pitaka.app.data.backup.CategoryBackupDto
import com.pitaka.app.data.backup.LabelBackupDto
import com.pitaka.app.data.backup.PitakaBackupData
import com.pitaka.app.data.backup.TransactionBackupDto
import com.pitaka.app.data.backup.TransactionLabelBackupDto
import com.pitaka.app.data.backup.WalletBackupDto
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.Base64
import java.util.zip.GZIPOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncPayloadCodecTest {

    @Test
    fun contentHashIgnoresExportedTimestampAndRowOrdering() {
        val baseData = sampleLedgerData()
        val reorderedData = baseData.copy(
            wallets = baseData.wallets.reversed(),
            transactions = baseData.transactions.reversed(),
        )
        val payloadA = SyncPayload(
            exportedAtMillis = 1_000L,
            ledgerData = baseData,
            preferences = SyncedPreferencesDto(
                themeMode = "DARK",
                themePalette = "COBALT",
                showLoggingStreak = true,
                noSpendEpochDays = listOf(20_002L, 20_001L),
                dismissedRoutineSuggestions = listOf("b", "a"),
            ),
        )
        val payloadB = SyncPayload(
            exportedAtMillis = 999_999L,
            ledgerData = reorderedData,
            preferences = SyncedPreferencesDto(
                themeMode = "DARK",
                themePalette = "COBALT",
                showLoggingStreak = true,
                noSpendEpochDays = listOf(20_001L, 20_002L),
                dismissedRoutineSuggestions = listOf("a", "b"),
            ),
        )

        val hashA = SyncPayloadCodec.computeContentHash(payloadA)
        val hashB = SyncPayloadCodec.computeContentHash(payloadB)
        assertEquals(64, hashA.length)
        assertEquals(hashA, hashB)
    }

    @Test
    fun encodeChunkAndReassembleRoundTripSupportsMultipleChunks() {
        val payload = SyncPayload(
            exportedAtMillis = 123_456L,
            ledgerData = sampleLedgerData(extraTransactions = 40),
            preferences = SyncedPreferencesDto(
                themeMode = "SYSTEM",
                themePalette = "EMERALD",
                showLoggingStreak = false,
                profileDisplayName = "Juan",
                profileTagline = "Ipon mode",
            ),
        )

        val encoded = SyncPayloadCodec.encodeAndChunk(payload, maxChunkChars = 250)
        assertTrue("Expected multiple chunks for small maxChunkChars", encoded.chunks.size > 1)
        assertTrue(encoded.totalByteLength > 0)

        val decoded = SyncPayloadCodec.reassembleAndDecode(
            chunks = encoded.chunks,
            expectedContentHash = encoded.contentHash,
        )
        assertEquals(payload.exportedAtMillis, decoded.exportedAtMillis)
        assertEquals(payload.preferences.profileDisplayName, decoded.preferences.profileDisplayName)
        assertEquals(payload.ledgerData.transactions.size, decoded.ledgerData.transactions.size)
        assertEquals(encoded.contentHash, SyncPayloadCodec.computeContentHash(decoded))
    }

    @Test
    fun reassembleRejectsChecksumMismatch() {
        val payload = SyncPayload(
            exportedAtMillis = 1_000L,
            ledgerData = sampleLedgerData(),
            preferences = SyncedPreferencesDto(
                themeMode = "LIGHT",
                themePalette = "COBALT",
                showLoggingStreak = true,
            ),
        )
        val encoded = SyncPayloadCodec.encodeAndChunk(payload)
        val wrongHash = "0".repeat(64)
        assertNotEquals(wrongHash, encoded.contentHash)

        assertThrows(SyncPayloadException::class.java) {
            SyncPayloadCodec.reassembleAndDecode(
                chunks = encoded.chunks,
                expectedContentHash = wrongHash,
            )
        }
    }

    @Test
    fun canonicalizeAndRoundTripPreservesLabelsAndTransactionLabels() {
        val labels = listOf(
            LabelBackupDto(id = "lbl_b", name = "Work", toneIndex = 2, createdAtMillis = 2_000L),
            LabelBackupDto(id = "lbl_a", name = "Urgent", toneIndex = 1, createdAtMillis = 1_000L),
        )
        val crossRefs = listOf(
            TransactionLabelBackupDto(transactionId = "tx_2", labelId = "lbl_b"),
            TransactionLabelBackupDto(transactionId = "tx_1", labelId = "lbl_b"),
            TransactionLabelBackupDto(transactionId = "tx_1", labelId = "lbl_a"),
        )
        val base = sampleLedgerData()
        val withLabels = base.copy(labels = labels, transactionLabels = crossRefs)
        val reordered = base.copy(labels = labels.reversed(), transactionLabels = crossRefs.reversed())

        val payloadA = SyncPayload(
            exportedAtMillis = 1_000L,
            ledgerData = withLabels,
            preferences = SyncedPreferencesDto("LIGHT", "COBALT", true),
        )
        val payloadB = SyncPayload(
            exportedAtMillis = 2_000L,
            ledgerData = reordered,
            preferences = SyncedPreferencesDto("LIGHT", "COBALT", true),
        )
        val payloadWithoutLabels = payloadA.copy(ledgerData = base)

        val canonical = SyncPayloadCodec.canonicalizeLedgerData(withLabels)
        assertEquals(listOf("lbl_a", "lbl_b"), canonical.labels.map { it.id })
        assertEquals(
            listOf("tx_1" to "lbl_a", "tx_1" to "lbl_b", "tx_2" to "lbl_b"),
            canonical.transactionLabels.map { it.transactionId to it.labelId },
        )
        assertEquals(
            SyncPayloadCodec.computeContentHash(payloadA),
            SyncPayloadCodec.computeContentHash(payloadB),
        )
        assertNotEquals(
            SyncPayloadCodec.computeContentHash(payloadWithoutLabels),
            SyncPayloadCodec.computeContentHash(payloadA),
        )

        val encoded = SyncPayloadCodec.encodeAndChunk(payloadA)
        val decoded = SyncPayloadCodec.reassembleAndDecode(encoded.chunks, encoded.contentHash)
        assertEquals(2, decoded.ledgerData.labels.size)
        assertEquals(3, decoded.ledgerData.transactionLabels.size)
    }

    @Test
    fun reassembleAcceptsLegacySnapshotMissingNewlyAddedDefaultFields() {
        // Simulates an older app snapshot written before v8 fields (labels, transactionLabels,
        // excludeFromTotal, creditLimitCentavos, statementDayOfMonth, dueDayOfMonth, receiptFileName,
        // periodType, rolloverEnabled) existed.
        val legacyLedgerJson =
            """{"wallets":[{"id":"wallet_cash","name":"Cash","kind":"CASH","openingBalanceCentavos":50000,"isArchived":false,"sortOrder":0}],"categories":[{"id":"cat_food","name":"Food","direction":"EXPENSE","iconKey":"restaurant","isSystem":false,"sortOrder":0}],"savingsGoals":[],"savingsGoalAllocations":[],"billRules":[],"billOccurrences":[],"people":[],"debts":[],"debtPayments":[],"transactions":[{"id":"tx_1","type":"EXPENSE","amountCentavos":1500,"walletId":"wallet_cash","categoryId":"cat_food","transferGroupId":null,"billOccurrenceId":null,"debtPaymentId":null,"note":"Lunch","occurredAtMillis":1700000000000,"createdAtMillis":1700000000000}],"entryTemplates":[],"categoryBudgets":[{"categoryId":"cat_food","monthlyLimitCentavos":100000,"updatedAtMillis":1700000000000}],"routineRules":[],"routineOccurrences":[]}"""
        val legacyPrefsJson =
            """{"themeMode":"DARK","themePalette":"COBALT","showLoggingStreak":true,"noSpendEpochDays":[],"profileDisplayName":"Juan","profileTagline":"","profileAvatarToneIndex":0,"billRemindersEnabled":true,"billReminderHour":8,"utangRemindersEnabled":true,"utangReminderHour":9,"dailyNudgeEnabled":false,"dailyNudgeHour":20,"weeklyRecapEnabled":true,"weeklyRecapHour":18,"savingsRemindersEnabled":true,"savingsReminderHour":9,"dismissedRoutineSuggestions":[]}"""

        val legacyHashBody =
            """{"formatVersion":1,"ledgerSchemaVersion":1,"ledgerData":$legacyLedgerJson,"preferences":$legacyPrefsJson}"""
        val legacyRawPayload =
            """{"formatVersion":1,"ledgerSchemaVersion":1,"exportedAtMillis":1700000000000,"ledgerData":$legacyLedgerJson,"preferences":$legacyPrefsJson}"""

        val legacyHash = sha256Hex(legacyHashBody.toByteArray(Charsets.UTF_8))
        val legacyChunk = Base64.getEncoder().encodeToString(gzipBytes(legacyRawPayload.toByteArray(Charsets.UTF_8)))

        val decoded = SyncPayloadCodec.reassembleAndDecode(
            chunks = listOf(legacyChunk),
            expectedContentHash = legacyHash,
        )
        assertEquals(1, decoded.ledgerData.transactions.size)
        assertEquals("Lunch", decoded.ledgerData.transactions.single().note)
        assertEquals(emptyList<LabelBackupDto>(), decoded.ledgerData.labels)
        assertEquals(emptyList<TransactionLabelBackupDto>(), decoded.ledgerData.transactionLabels)
        assertEquals(false, decoded.ledgerData.wallets.single().excludeFromTotal)
        assertEquals(null, decoded.preferences.overallMonthlyBudgetCapCentavos)
        assertEquals(null, decoded.preferences.homeLayoutPreferences)

        // Tampering with legacy JSON must still be rejected
        val tamperedPayload = legacyRawPayload.replace("1500", "9999")
        val tamperedChunk = Base64.getEncoder().encodeToString(gzipBytes(tamperedPayload.toByteArray(Charsets.UTF_8)))
        assertThrows(SyncPayloadException::class.java) {
            SyncPayloadCodec.reassembleAndDecode(
                chunks = listOf(tamperedChunk),
                expectedContentHash = legacyHash,
            )
        }
    }

    @Test
    fun encodeAndDecode_preservesOverallBudgetCapAndHomeLayoutPreferences() {
        val basePayload = SyncPayload(
            exportedAtMillis = 1_700_000_000_000L,
            ledgerData = sampleLedgerData(),
            preferences = SyncedPreferencesDto(
                themeMode = "DARK",
                themePalette = "EMERALD",
                showLoggingStreak = true,
                overallMonthlyBudgetCapCentavos = 1_500_000L,
                homeLayoutPreferences = SyncedHomeLayoutDto(
                    showUpcomingCard = false,
                    showBudgetsCard = true,
                    showAlkansyaCard = true,
                    showRoutineSuggestions = false,
                ),
            ),
        )
        val differentCap = basePayload.copy(
            preferences = basePayload.preferences.copy(overallMonthlyBudgetCapCentavos = 2_000_000L),
        )
        assertNotEquals(
            SyncPayloadCodec.computeContentHash(basePayload),
            SyncPayloadCodec.computeContentHash(differentCap),
        )

        val encoded = SyncPayloadCodec.encodeAndChunk(basePayload)
        val decoded = SyncPayloadCodec.reassembleAndDecode(encoded.chunks, encoded.contentHash)
        assertEquals(1_500_000L, decoded.preferences.overallMonthlyBudgetCapCentavos)
        assertEquals(
            SyncedHomeLayoutDto(
                showUpcomingCard = false,
                showBudgetsCard = true,
                showAlkansyaCard = true,
                showRoutineSuggestions = false,
            ),
            decoded.preferences.homeLayoutPreferences,
        )
    }

    private fun gzipBytes(input: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(input) }
        return out.toByteArray()
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    private fun sampleLedgerData(extraTransactions: Int = 2): PitakaBackupData {
        val txns = (1..extraTransactions).map { idx ->
            TransactionBackupDto(
                id = "tx_$idx",
                type = "EXPENSE",
                amountCentavos = idx * 1_500L,
                walletId = "wallet_cash",
                categoryId = "cat_food",
                transferGroupId = null,
                billOccurrenceId = null,
                debtPaymentId = null,
                note = "Lunch entry #$idx",
                occurredAtMillis = 1_700_000_000_000L + idx * 1_000L,
                createdAtMillis = 1_700_000_000_000L + idx * 1_000L,
            )
        }
        return PitakaBackupData(
            wallets = listOf(
                WalletBackupDto("wallet_cash", "Cash", "CASH", 50_000L, false, 0),
                WalletBackupDto("wallet_gcash", "GCash", "EWALLET", 25_000L, false, 1),
            ),
            categories = listOf(
                CategoryBackupDto("cat_food", "Food", "EXPENSE", "restaurant", false, 0),
            ),
            savingsGoals = emptyList(),
            savingsGoalAllocations = emptyList(),
            billRules = emptyList(),
            billOccurrences = emptyList(),
            people = emptyList(),
            debts = emptyList(),
            debtPayments = emptyList(),
            transactions = txns,
        )
    }
}
