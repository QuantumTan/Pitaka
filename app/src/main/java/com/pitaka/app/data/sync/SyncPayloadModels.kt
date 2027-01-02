package com.pitaka.app.data.sync

import com.pitaka.app.data.backup.PitakaBackupData
import com.pitaka.app.data.backup.PitakaBackupManager
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.Base64
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

@Serializable
data class SyncPayload(
    val formatVersion: Int = CURRENT_FORMAT_VERSION,
    val ledgerSchemaVersion: Int = PitakaBackupManager.CURRENT_SCHEMA_VERSION,
    val exportedAtMillis: Long,
    val ledgerData: PitakaBackupData,
    val preferences: SyncedPreferencesDto,
) {
    companion object {
        const val CURRENT_FORMAT_VERSION = 1
    }
}

@Serializable
data class SyncedHomeLayoutDto(
    val showUpcomingCard: Boolean = true,
    val showBudgetsCard: Boolean = false,
    val showAlkansyaCard: Boolean = false,
    val showRoutineSuggestions: Boolean = true,
    val showChallengeCard: Boolean = true,
)

@Serializable
data class SyncedPreferencesDto(
    val themeMode: String,
    val themePalette: String,
    val showLoggingStreak: Boolean,
    val noSpendEpochDays: List<Long> = emptyList(),
    val profileDisplayName: String = "",
    val profileTagline: String = "",
    val profileAvatarToneIndex: Int = 0,
    val billRemindersEnabled: Boolean = true,
    val billReminderHour: Int = 8,
    val utangRemindersEnabled: Boolean = true,
    val utangReminderHour: Int = 9,
    val dailyNudgeEnabled: Boolean = false,
    val dailyNudgeHour: Int = 20,
    val weeklyRecapEnabled: Boolean = true,
    val weeklyRecapHour: Int = 18,
    val savingsRemindersEnabled: Boolean = true,
    val savingsReminderHour: Int = 9,
    val challengeRemindersEnabled: Boolean = true,
    val challengeReminderHour: Int = 19,
    val dismissedRoutineSuggestions: List<String> = emptyList(),
    val overallMonthlyBudgetCapCentavos: Long? = null,
    val homeLayoutPreferences: SyncedHomeLayoutDto? = null,
)

data class EncodedSyncPayload(
    val contentHash: String,
    val chunks: List<String>,
    val totalByteLength: Int,
)

class SyncPayloadException(message: String, cause: Throwable? = null) : IllegalArgumentException(message, cause)

object SyncPayloadCodec {
    const val MAX_CHUNK_CHARS = 650_000
    const val MAX_CHUNKS = 25

    private val compactJson = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    @Serializable
    private data class HashEnvelope(
        val formatVersion: Int,
        val ledgerSchemaVersion: Int,
        val ledgerData: PitakaBackupData,
        val preferences: SyncedPreferencesDto,
    )

    fun computeContentHash(payload: SyncPayload): String {
        val canonicalBody = HashEnvelope(
            formatVersion = payload.formatVersion,
            ledgerSchemaVersion = payload.ledgerSchemaVersion,
            ledgerData = canonicalizeLedgerData(payload.ledgerData),
            preferences = canonicalizePreferences(payload.preferences),
        )
        val raw = compactJson.encodeToString(canonicalBody)
        return sha256Hex(raw.toByteArray(Charsets.UTF_8))
    }

    fun encodeAndChunk(
        payload: SyncPayload,
        maxChunkChars: Int = MAX_CHUNK_CHARS,
    ): EncodedSyncPayload {
        require(maxChunkChars > 0) { "maxChunkChars must be positive" }
        val normalized = payload.copy(
            ledgerData = canonicalizeLedgerData(payload.ledgerData),
            preferences = canonicalizePreferences(payload.preferences),
        )
        val contentHash = computeContentHash(normalized)
        val jsonBytes = compactJson.encodeToString(normalized).toByteArray(Charsets.UTF_8)
        val compressed = gzip(jsonBytes)
        val encoded = Base64.getEncoder().encodeToString(compressed)
        val chunks = encoded.chunked(maxChunkChars)
        if (chunks.isEmpty() || chunks.size > MAX_CHUNKS) {
            throw SyncPayloadException("Sync payload exceeds supported cloud snapshot size (${chunks.size} chunks)")
        }
        return EncodedSyncPayload(
            contentHash = contentHash,
            chunks = chunks,
            totalByteLength = compressed.size,
        )
    }

    fun reassembleAndDecode(
        chunks: List<String>,
        expectedContentHash: String?,
    ): SyncPayload {
        if (chunks.isEmpty()) {
            throw SyncPayloadException("Cloud snapshot is missing data chunks")
        }
        val combinedBase64 = chunks.joinToString(separator = "")
        val compressed = try {
            Base64.getDecoder().decode(combinedBase64)
        } catch (e: Exception) {
            throw SyncPayloadException("Cloud snapshot could not be decoded", e)
        }
        val rawJson = try {
            gunzip(compressed).toString(Charsets.UTF_8)
        } catch (e: Exception) {
            throw SyncPayloadException("Cloud snapshot could not be decompressed", e)
        }
        val payload = try {
            compactJson.decodeFromString<SyncPayload>(rawJson)
        } catch (e: Exception) {
            throw SyncPayloadException("Cloud snapshot format is invalid", e)
        }
        if (payload.formatVersion != SyncPayload.CURRENT_FORMAT_VERSION) {
            throw SyncPayloadException("Unsupported cloud sync format version ${payload.formatVersion}")
        }
        if (payload.ledgerSchemaVersion != PitakaBackupManager.CURRENT_SCHEMA_VERSION) {
            throw SyncPayloadException("Unsupported cloud ledger schema version ${payload.ledgerSchemaVersion}")
        }
        if (!expectedContentHash.isNullOrBlank()) {
            val actualHash = computeContentHash(payload)
            val hashValid = actualHash.equals(expectedContentHash, ignoreCase = true) ||
                matchesRawHashEnvelope(rawJson = rawJson, expectedContentHash = expectedContentHash)
            if (!hashValid) {
                throw SyncPayloadException("Cloud snapshot checksum verification failed")
            }
        }
        return payload
    }

    private fun matchesRawHashEnvelope(
        rawJson: String,
        expectedContentHash: String,
    ): Boolean {
        val root = runCatching { compactJson.parseToJsonElement(rawJson) as? JsonObject }.getOrNull()
            ?: return false
        val formatVersion = root["formatVersion"] ?: return false
        val ledgerSchemaVersion = root["ledgerSchemaVersion"] ?: return false
        val ledgerData = root["ledgerData"] ?: return false
        val preferences = root["preferences"] ?: return false
        val rawEnvelope = JsonObject(
            linkedMapOf(
                "formatVersion" to formatVersion,
                "ledgerSchemaVersion" to ledgerSchemaVersion,
                "ledgerData" to ledgerData,
                "preferences" to preferences,
            ),
        )
        val rawCompact = compactJson.encodeToString(JsonObject.serializer(), rawEnvelope)
        val rawHash = sha256Hex(rawCompact.toByteArray(Charsets.UTF_8))
        return rawHash.equals(expectedContentHash, ignoreCase = true)
    }

    fun serializeGzipped(payload: SyncPayload): ByteArray {
        val raw = compactJson.encodeToString(payload).toByteArray(Charsets.UTF_8)
        return gzip(raw)
    }

    fun deserializeGzipped(bytes: ByteArray): SyncPayload {
        val raw = gunzip(bytes).toString(Charsets.UTF_8)
        return compactJson.decodeFromString(raw)
    }

    fun canonicalizeLedgerData(data: PitakaBackupData): PitakaBackupData = PitakaBackupData(
        wallets = data.wallets.sortedBy { it.id },
        categories = data.categories.sortedBy { it.id },
        savingsGoals = data.savingsGoals.sortedBy { it.id },
        savingsGoalAllocations = data.savingsGoalAllocations.sortedBy { it.id },
        billRules = data.billRules.sortedBy { it.id },
        billOccurrences = data.billOccurrences.sortedBy { it.id },
        people = data.people.sortedBy { it.id },
        debts = data.debts.sortedBy { it.id },
        debtPayments = data.debtPayments.sortedBy { it.id },
        transactions = data.transactions.sortedBy { it.id },
        entryTemplates = data.entryTemplates.sortedBy { it.id },
        categoryBudgets = data.categoryBudgets.sortedBy { it.categoryId },
        routineRules = data.routineRules.sortedBy { it.id },
        routineOccurrences = data.routineOccurrences.sortedBy { it.id },
        labels = data.labels.sortedBy { it.id },
        transactionLabels = data.transactionLabels.sortedWith(
            compareBy({ it.transactionId }, { it.labelId }),
        ),
        challenges = data.challenges.sortedBy { it.id },
        challengeRules = data.challengeRules.sortedBy { it.id },
        challengeSlips = data.challengeSlips.sortedBy { it.id },
    )

    fun canonicalizePreferences(prefs: SyncedPreferencesDto): SyncedPreferencesDto = prefs.copy(
        noSpendEpochDays = prefs.noSpendEpochDays.distinct().sorted(),
        dismissedRoutineSuggestions = prefs.dismissedRoutineSuggestions.distinct().sorted(),
    )

    private fun gzip(input: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(input) }
        return out.toByteArray()
    }

    private fun gunzip(input: ByteArray): ByteArray {
        GZIPInputStream(ByteArrayInputStream(input)).use { return it.readBytes() }
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString(separator = "") { b -> "%02x".format(b) }
    }
}
