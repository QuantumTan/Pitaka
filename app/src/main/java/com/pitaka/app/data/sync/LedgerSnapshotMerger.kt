package com.pitaka.app.data.sync

import com.pitaka.app.data.backup.BillOccurrenceBackupDto
import com.pitaka.app.data.backup.BillRuleBackupDto
import com.pitaka.app.data.backup.CategoryBackupDto
import com.pitaka.app.data.backup.CategoryBudgetBackupDto
import com.pitaka.app.data.backup.DebtBackupDto
import com.pitaka.app.data.backup.DebtPaymentBackupDto
import com.pitaka.app.data.backup.EntryTemplateBackupDto
import com.pitaka.app.data.backup.LabelBackupDto
import com.pitaka.app.data.backup.PersonBackupDto
import com.pitaka.app.data.backup.PitakaBackupData
import com.pitaka.app.data.backup.RoutineOccurrenceBackupDto
import com.pitaka.app.data.backup.RoutineRuleBackupDto
import com.pitaka.app.data.backup.SavingsGoalAllocationBackupDto
import com.pitaka.app.data.backup.SavingsGoalBackupDto
import com.pitaka.app.data.backup.TransactionBackupDto
import com.pitaka.app.data.backup.TransactionLabelBackupDto
import com.pitaka.app.data.backup.WalletBackupDto
import com.pitaka.app.domain.model.RoutineOccurrenceStatus
import com.pitaka.app.domain.model.TransactionType
import java.util.Locale
import kotlin.math.max

/**
 * Deterministic 3-way and 2-way snapshot merger across all 16 Pitaka ledger tables
 * plus synced preferences, enforcing all Room Foreign Key and UNIQUE constraints
 * (including `people.normalizedName`, `labels.name`, and `routine_occurrences(routineRuleId, scheduledEpochDay)`).
 */
object LedgerSnapshotMerger {

    fun mergeThreeWay(
        base: SyncPayload,
        local: SyncPayload,
        remote: SyncPayload,
        mergedAtMillis: Long = max(local.exportedAtMillis, remote.exportedAtMillis),
    ): SyncPayload {
        val localIsNewer = local.exportedAtMillis > remote.exportedAtMillis
        val mergedData = mergeLedgerData(
            base = base.ledgerData,
            local = local.ledgerData,
            remote = remote.ledgerData,
            localIsNewer = localIsNewer,
        )
        val mergedPrefs = mergePreferencesThreeWay(
            base = base.preferences,
            local = local.preferences,
            remote = remote.preferences,
            localIsNewer = localIsNewer,
        )
        return SyncPayload(
            formatVersion = SyncPayload.CURRENT_FORMAT_VERSION,
            ledgerSchemaVersion = max(local.ledgerSchemaVersion, remote.ledgerSchemaVersion),
            exportedAtMillis = mergedAtMillis,
            ledgerData = SyncPayloadCodec.canonicalizeLedgerData(mergedData),
            preferences = SyncPayloadCodec.canonicalizePreferences(mergedPrefs),
        )
    }

    fun mergeTwoWay(
        local: SyncPayload,
        remote: SyncPayload,
        mergedAtMillis: Long = max(local.exportedAtMillis, remote.exportedAtMillis),
    ): SyncPayload {
        val localIsNewer = local.exportedAtMillis > remote.exportedAtMillis
        val mergedData = mergeLedgerData(
            base = null,
            local = local.ledgerData,
            remote = remote.ledgerData,
            localIsNewer = localIsNewer,
        )
        val mergedPrefs = mergePreferencesTwoWay(
            local = local.preferences,
            remote = remote.preferences,
            localIsNewer = localIsNewer,
        )
        return SyncPayload(
            formatVersion = SyncPayload.CURRENT_FORMAT_VERSION,
            ledgerSchemaVersion = max(local.ledgerSchemaVersion, remote.ledgerSchemaVersion),
            exportedAtMillis = mergedAtMillis,
            ledgerData = SyncPayloadCodec.canonicalizeLedgerData(mergedData),
            preferences = SyncPayloadCodec.canonicalizePreferences(mergedPrefs),
        )
    }

    private fun mergeLedgerData(
        base: PitakaBackupData?,
        local: PitakaBackupData,
        remote: PitakaBackupData,
        localIsNewer: Boolean,
    ): PitakaBackupData {
        val wallets = mergeList(
            base = base?.wallets,
            local = local.wallets,
            remote = remote.wallets,
            keyOf = { it.id },
            resolveConflict = { l, r ->
                if (base == null) {
                    when {
                        l.openingBalanceCentavos == 0L && r.openingBalanceCentavos != 0L -> r
                        r.openingBalanceCentavos == 0L && l.openingBalanceCentavos != 0L -> l
                        localIsNewer -> l
                        else -> r
                    }
                } else {
                    if (localIsNewer) l else r
                }
            },
        ).associateBy { it.id }.toMutableMap()

        val categories = mergeList(
            base = base?.categories,
            local = local.categories,
            remote = remote.categories,
            keyOf = { it.id },
            resolveConflict = { l, r -> if (localIsNewer) l else r },
        ).associateBy { it.id }.toMutableMap()

        val savingsGoals = mergeList(
            base = base?.savingsGoals,
            local = local.savingsGoals,
            remote = remote.savingsGoals,
            keyOf = { it.id },
            resolveConflict = { l, r -> if (localIsNewer) l else r },
        ).associateBy { it.id }.toMutableMap()

        val savingsGoalAllocations = mergeList(
            base = base?.savingsGoalAllocations,
            local = local.savingsGoalAllocations,
            remote = remote.savingsGoalAllocations,
            keyOf = { it.id },
            resolveConflict = { l, r ->
                when {
                    l.occurredAtMillis > r.occurredAtMillis -> l
                    r.occurredAtMillis > l.occurredAtMillis -> r
                    localIsNewer -> l
                    else -> r
                }
            },
        ).associateBy { it.id }.toMutableMap()

        val billRules = mergeList(
            base = base?.billRules,
            local = local.billRules,
            remote = remote.billRules,
            keyOf = { it.id },
            resolveConflict = { l, r -> if (localIsNewer) l else r },
        ).associateBy { it.id }.toMutableMap()

        val billOccurrences = mergeList(
            base = base?.billOccurrences,
            local = local.billOccurrences,
            remote = remote.billOccurrences,
            keyOf = { it.id },
            resolveConflict = { l, r ->
                val lPaid = l.paidAtMillis ?: -1L
                val rPaid = r.paidAtMillis ?: -1L
                when {
                    lPaid > rPaid -> l
                    rPaid > lPaid -> r
                    localIsNewer -> l
                    else -> r
                }
            },
        ).associateBy { it.id }.toMutableMap()

        val rawPeople = mergeList(
            base = base?.people,
            local = local.people,
            remote = remote.people,
            keyOf = { it.id },
            resolveConflict = { l, r -> if (localIsNewer) l else r },
        )

        val rawDebts = mergeList(
            base = base?.debts,
            local = local.debts,
            remote = remote.debts,
            keyOf = { it.id },
            resolveConflict = { l, r -> if (localIsNewer) l else r },
        )

        val debtPayments = mergeList(
            base = base?.debtPayments,
            local = local.debtPayments,
            remote = remote.debtPayments,
            keyOf = { it.id },
            resolveConflict = { l, r ->
                if (l.paidAtMillis > r.paidAtMillis) l
                else if (r.paidAtMillis > l.paidAtMillis) r
                else if (localIsNewer) l else r
            },
        ).associateBy { it.id }.toMutableMap()

        val transactions = mergeList(
            base = base?.transactions,
            local = local.transactions,
            remote = remote.transactions,
            keyOf = { it.id },
            resolveConflict = { l, r -> if (localIsNewer) l else r },
        ).associateBy { it.id }.toMutableMap()

        val entryTemplates = mergeList(
            base = base?.entryTemplates,
            local = local.entryTemplates,
            remote = remote.entryTemplates,
            keyOf = { it.id },
            resolveConflict = { l, r ->
                when {
                    l.useCount > r.useCount -> l
                    r.useCount > l.useCount -> r
                    localIsNewer -> l
                    else -> r
                }
            },
        ).associateBy { it.id }.toMutableMap()

        val categoryBudgets = mergeList(
            base = base?.categoryBudgets,
            local = local.categoryBudgets,
            remote = remote.categoryBudgets,
            keyOf = { it.categoryId },
            resolveConflict = { l, r ->
                when {
                    l.updatedAtMillis > r.updatedAtMillis -> l
                    r.updatedAtMillis > l.updatedAtMillis -> r
                    localIsNewer -> l
                    else -> r
                }
            },
        ).associateBy { it.categoryId }.toMutableMap()

        val routineRules = mergeList(
            base = base?.routineRules,
            local = local.routineRules,
            remote = remote.routineRules,
            keyOf = { it.id },
            resolveConflict = { l, r -> if (localIsNewer) l else r },
        ).associateBy { it.id }.toMutableMap()

        val rawRoutineOccurrences = mergeList(
            base = base?.routineOccurrences,
            local = local.routineOccurrences,
            remote = remote.routineOccurrences,
            keyOf = { it.id },
            resolveConflict = { l, r -> pickBetterRoutineOccurrence(l, r, localIsNewer) },
        )

        val rawLabels = mergeList(
            base = base?.labels,
            local = local.labels,
            remote = remote.labels,
            keyOf = { it.id },
            resolveConflict = { l, r -> if (localIsNewer) l else r },
        )

        val rawTransactionLabels = mergeList(
            base = base?.transactionLabels,
            local = local.transactionLabels,
            remote = remote.transactionLabels,
            keyOf = { it.transactionId to it.labelId },
            resolveConflict = { l, _ -> l },
        )

        // Lookup pools for parent-revival if a child references a parent deleted on the other device
        val allWallets = buildPool(remote.wallets, local.wallets, base?.wallets) { it.id }
        val allCategories = buildPool(remote.categories, local.categories, base?.categories) { it.id }
        val allSavingsGoals = buildPool(remote.savingsGoals, local.savingsGoals, base?.savingsGoals) { it.id }
        val allBillRules = buildPool(remote.billRules, local.billRules, base?.billRules) { it.id }
        val allBillOccurrences = buildPool(remote.billOccurrences, local.billOccurrences, base?.billOccurrences) { it.id }
        val allPeople = buildPool(remote.people, local.people, base?.people) { it.id }
        val allDebts = buildPool(remote.debts, local.debts, base?.debts) { it.id }
        val allDebtPayments = buildPool(remote.debtPayments, local.debtPayments, base?.debtPayments) { it.id }
        val allTransactions = buildPool(remote.transactions, local.transactions, base?.transactions) { it.id }
        val allRoutineRules = buildPool(remote.routineRules, local.routineRules, base?.routineRules) { it.id }
        val allLabels = buildPool(remote.labels, local.labels, base?.labels) { it.id }

        // 1. Deduplicate people by unique `normalizedName` and remap debt personIds
        val peopleByNormalized = LinkedHashMap<String, PersonBackupDto>()
        val personIdRemap = HashMap<String, String>()
        // Remote entries win canonical ID when two devices created the same person offline
        val remotePersonIds = remote.people.mapTo(HashSet()) { it.id }
        val orderedPeople = rawPeople.sortedByDescending { it.id in remotePersonIds }
        for (person in orderedPeople) {
            val norm = person.normalizedName
            val existing = peopleByNormalized[norm]
            if (existing == null) {
                peopleByNormalized[norm] = person
            } else {
                personIdRemap[person.id] = existing.id
            }
        }
        val people = peopleByNormalized.values.associateBy { it.id }.toMutableMap()

        val debts = rawDebts.map { debt ->
            val remappedPersonId = personIdRemap[debt.personId] ?: debt.personId
            if (remappedPersonId != debt.personId) debt.copy(personId = remappedPersonId) else debt
        }.associateBy { it.id }.toMutableMap()

        // 2. Deduplicate routine occurrences by unique `(routineRuleId, scheduledEpochDay)`
        val routineOccByKey = LinkedHashMap<Pair<String, Long>, RoutineOccurrenceBackupDto>()
        for (occ in rawRoutineOccurrences) {
            val key = occ.routineRuleId to occ.scheduledEpochDay
            val existing = routineOccByKey[key]
            routineOccByKey[key] = if (existing == null) {
                occ
            } else {
                pickBetterRoutineOccurrence(existing, occ, localIsNewer)
            }
        }
        val routineOccurrences = routineOccByKey.values.associateBy { it.id }.toMutableMap()

        // 2b. Deduplicate labels by case-insensitive `name` (respecting UNIQUE INDEX index_labels_name)
        // and remap transactionLabels labelIds
        val labelsByNormalized = LinkedHashMap<String, LabelBackupDto>()
        val labelIdRemap = HashMap<String, String>()
        val remoteLabelIds = remote.labels.mapTo(HashSet()) { it.id }
        val orderedLabels = rawLabels.sortedByDescending { it.id in remoteLabelIds }
        for (label in orderedLabels) {
            val norm = label.name.trim().lowercase(Locale.ROOT)
            val existing = labelsByNormalized[norm]
            if (existing == null) {
                labelsByNormalized[norm] = label
            } else {
                labelIdRemap[label.id] = existing.id
            }
        }
        val labels = labelsByNormalized.values.associateBy { it.id }.toMutableMap()

        val transactionLabels = LinkedHashMap<Pair<String, String>, TransactionLabelBackupDto>()
        for (tl in rawTransactionLabels) {
            val remappedLabelId = labelIdRemap[tl.labelId] ?: tl.labelId
            val updated = if (remappedLabelId != tl.labelId) tl.copy(labelId = remappedLabelId) else tl
            transactionLabels[updated.transactionId to updated.labelId] = updated
        }

        // 3. Parent-revival pass (children -> parents) to guarantee 100% FK validity
        // 3a. Routine occurrences -> Routine rules & optional transaction
        for (occ in routineOccurrences.values.toList()) {
            if (occ.routineRuleId !in routineRules) {
                val revived = allRoutineRules[occ.routineRuleId]
                if (revived != null) {
                    routineRules[revived.id] = revived
                } else {
                    routineOccurrences.remove(occ.id)
                    continue
                }
            }
            val txId = occ.transactionId
            if (txId != null && txId !in transactions) {
                val revivedTx = allTransactions[txId]
                if (revivedTx != null) {
                    transactions[revivedTx.id] = revivedTx
                } else {
                    routineOccurrences[occ.id] = occ.copy(transactionId = null)
                }
            }
        }

        // 3b. Transactions -> optional debtPayment & billOccurrence
        for (tx in transactions.values.toList()) {
            val dpId = tx.debtPaymentId
            if (dpId != null && dpId !in debtPayments) {
                val revivedDp = allDebtPayments[dpId]
                if (revivedDp != null) {
                    debtPayments[revivedDp.id] = revivedDp
                } else {
                    transactions[tx.id] = tx.copy(debtPaymentId = null)
                }
            }
            val boId = tx.billOccurrenceId
            if (boId != null && boId !in billOccurrences) {
                val revivedBo = allBillOccurrences[boId]
                if (revivedBo != null) {
                    billOccurrences[revivedBo.id] = revivedBo
                } else {
                    transactions[tx.id] = transactions[tx.id]!!.copy(billOccurrenceId = null)
                }
            }
        }

        // 3c. Debt payments -> Debts
        for (dp in debtPayments.values.toList()) {
            if (dp.debtId !in debts) {
                val revivedDebt = allDebts[dp.debtId]
                if (revivedDebt != null) {
                    val remappedPid = personIdRemap[revivedDebt.personId] ?: revivedDebt.personId
                    debts[revivedDebt.id] = revivedDebt.copy(personId = remappedPid)
                } else {
                    debtPayments.remove(dp.id)
                }
            }
        }

        // 3d. Debts -> People & optional originTransaction
        for (debt in debts.values.toList()) {
            if (debt.personId !in people) {
                val revivedPerson = allPeople[debt.personId]
                if (revivedPerson != null) {
                    val existingByNorm = people.values.firstOrNull { it.normalizedName == revivedPerson.normalizedName }
                    if (existingByNorm != null) {
                        debts[debt.id] = debt.copy(personId = existingByNorm.id)
                    } else {
                        people[revivedPerson.id] = revivedPerson
                    }
                } else {
                    debts.remove(debt.id)
                    debtPayments.entries.removeAll { it.value.debtId == debt.id }
                    continue
                }
            }
            val originTxId = debt.originTransactionId
            if (originTxId != null && originTxId !in transactions) {
                val revivedTx = allTransactions[originTxId]
                if (revivedTx != null) {
                    transactions[revivedTx.id] = revivedTx
                } else {
                    debts[debt.id] = debts[debt.id]!!.copy(originTransactionId = null)
                }
            }
        }

        // 3e. Bill occurrences -> Bill rules
        for (bo in billOccurrences.values.toList()) {
            if (bo.billRuleId !in billRules) {
                val revivedRule = allBillRules[bo.billRuleId]
                if (revivedRule != null) {
                    billRules[revivedRule.id] = revivedRule
                } else {
                    billOccurrences.remove(bo.id)
                }
            }
        }

        // 3f. Savings goal allocations -> Savings goals
        for (alloc in savingsGoalAllocations.values.toList()) {
            if (alloc.goalId !in savingsGoals) {
                val revivedGoal = allSavingsGoals[alloc.goalId]
                if (revivedGoal != null) {
                    savingsGoals[revivedGoal.id] = revivedGoal
                } else {
                    savingsGoalAllocations.remove(alloc.id)
                }
            }
        }

        // 3g. Revive wallets & categories referenced by any surviving entity
        fun ensureWallet(walletId: String): Boolean {
            if (walletId in wallets) return true
            val revived = allWallets[walletId] ?: return false
            wallets[revived.id] = revived
            return true
        }

        fun ensureCategory(categoryId: String): Boolean {
            if (categoryId in categories) return true
            val revived = allCategories[categoryId] ?: return false
            categories[revived.id] = revived
            return true
        }

        for (goal in savingsGoals.values.toList()) {
            if (!ensureWallet(goal.walletId)) {
                savingsGoals.remove(goal.id)
                savingsGoalAllocations.entries.removeAll { it.value.goalId == goal.id }
            }
        }

        for (rule in billRules.values.toList()) {
            if (!ensureCategory(rule.categoryId)) {
                billRules.remove(rule.id)
                billOccurrences.entries.removeAll { it.value.billRuleId == rule.id }
                continue
            }
            val wId = rule.defaultWalletId
            if (wId != null && !ensureWallet(wId)) {
                billRules[rule.id] = rule.copy(defaultWalletId = null)
            }
        }

        for (rule in routineRules.values.toList()) {
            if (!ensureCategory(rule.categoryId)) {
                routineRules.remove(rule.id)
                routineOccurrences.entries.removeAll { it.value.routineRuleId == rule.id }
                continue
            }
            val wId = rule.defaultWalletId
            if (wId != null && !ensureWallet(wId)) {
                routineRules[rule.id] = rule.copy(defaultWalletId = null)
            }
        }

        for (tpl in entryTemplates.values.toList()) {
            if (!ensureCategory(tpl.categoryId)) {
                entryTemplates.remove(tpl.id)
                continue
            }
            val wId = tpl.walletId
            if (wId != null && !ensureWallet(wId)) {
                entryTemplates[tpl.id] = tpl.copy(walletId = null)
            }
        }

        for (budget in categoryBudgets.values.toList()) {
            if (!ensureCategory(budget.categoryId)) {
                categoryBudgets.remove(budget.categoryId)
            }
        }

        for (tx in transactions.values.toList()) {
            if (!ensureWallet(tx.walletId)) {
                transactions.remove(tx.id)
                continue
            }
            val catId = tx.categoryId
            if (catId != null && !ensureCategory(catId)) {
                transactions[tx.id] = tx.copy(categoryId = null)
            }
            val dpId = tx.debtPaymentId
            if (dpId != null && dpId !in debtPayments) {
                transactions[tx.id] = transactions[tx.id]!!.copy(debtPaymentId = null)
            }
            val boId = tx.billOccurrenceId
            if (boId != null && boId !in billOccurrences) {
                transactions[tx.id] = transactions[tx.id]!!.copy(billOccurrenceId = null)
            }
        }

        // 3h. Prevent one-sided transfers: every non-null transferGroupId must have both TRANSFER_OUT and TRANSFER_IN
        val transferGroups = transactions.values
            .filter { it.transferGroupId != null }
            .groupBy { it.transferGroupId!! }
        for ((groupId, groupTxns) in transferGroups) {
            val hasOut = groupTxns.any { it.type == TransactionType.TRANSFER_OUT.name }
            val hasIn = groupTxns.any { it.type == TransactionType.TRANSFER_IN.name }
            if (hasOut && hasIn) {
                val canonicalArchived = groupTxns.first { it.type == TransactionType.TRANSFER_OUT.name }.isArchived
                for (leg in groupTxns) {
                    if (leg.isArchived != canonicalArchived) {
                        transactions[leg.id] = leg.copy(isArchived = canonicalArchived)
                    }
                }
                continue
            }

            val missingTypes = buildSet {
                if (!hasOut) add(TransactionType.TRANSFER_OUT.name)
                if (!hasIn) add(TransactionType.TRANSFER_IN.name)
            }
            val candidates = allTransactions.values.filter {
                it.transferGroupId == groupId && it.id !in transactions && it.type in missingTypes
            }
            val canReviveMissingLegs = missingTypes.all { reqType ->
                candidates.any { it.type == reqType && (it.walletId in wallets || it.walletId in allWallets) }
            }
            if (canReviveMissingLegs) {
                for (revived in candidates) {
                    if (ensureWallet(revived.walletId)) {
                        val cleanCat = revived.categoryId?.takeIf { ensureCategory(it) }
                        val cleanDp = revived.debtPaymentId?.takeIf { it in debtPayments }
                        val cleanBo = revived.billOccurrenceId?.takeIf { it in billOccurrences }
                        transactions[revived.id] = revived.copy(
                            categoryId = cleanCat,
                            debtPaymentId = cleanDp,
                            billOccurrenceId = cleanBo,
                        )
                    }
                }
                val finalGroupTxns = transactions.values.filter { it.transferGroupId == groupId }
                val outLeg = finalGroupTxns.firstOrNull { it.type == TransactionType.TRANSFER_OUT.name }
                if (outLeg != null) {
                    val canonicalArchived = outLeg.isArchived
                    for (leg in finalGroupTxns) {
                        if (leg.isArchived != canonicalArchived) {
                            transactions[leg.id] = leg.copy(isArchived = canonicalArchived)
                        }
                    }
                }
            } else {
                for (orphan in groupTxns) {
                    transactions.remove(orphan.id)
                }
            }
        }

        // Re-check debt originTransactionId and routineOccurrence transactionId if any tx was dropped
        for (debt in debts.values.toList()) {
            val originId = debt.originTransactionId
            if (originId != null && originId !in transactions) {
                debts[debt.id] = debt.copy(originTransactionId = null)
            }
        }
        for (occ in routineOccurrences.values.toList()) {
            val txId = occ.transactionId
            if (txId != null && txId !in transactions) {
                routineOccurrences[occ.id] = occ.copy(transactionId = null)
            }
        }

        // 3i. Transaction labels -> surviving transactions & labels (reviving deleted labels if needed)
        for (tl in transactionLabels.values.toList()) {
            val key = tl.transactionId to tl.labelId
            if (tl.transactionId !in transactions) {
                transactionLabels.remove(key)
                continue
            }
            if (tl.labelId !in labels) {
                val revivedLabel = allLabels[tl.labelId]
                if (revivedLabel != null) {
                    val norm = revivedLabel.name.trim().lowercase(Locale.ROOT)
                    val existingByNorm = labels.values.firstOrNull {
                        it.name.trim().lowercase(Locale.ROOT) == norm
                    }
                    if (existingByNorm != null) {
                        transactionLabels.remove(key)
                        val remapped = tl.copy(labelId = existingByNorm.id)
                        transactionLabels[remapped.transactionId to remapped.labelId] = remapped
                    } else {
                        labels[revivedLabel.id] = revivedLabel
                    }
                } else {
                    transactionLabels.remove(key)
                }
            }
        }

        // Guarantee non-empty wallets and categories (required by PitakaBackupManager)
        if (wallets.isEmpty()) {
            (remote.wallets.ifEmpty { local.wallets }).forEach { wallets[it.id] = it }
        }
        if (categories.isEmpty()) {
            (remote.categories.ifEmpty { local.categories }).forEach { categories[it.id] = it }
        }

        val challenges = mergeList(
            base = base?.challenges,
            local = local.challenges,
            remote = remote.challenges,
            keyOf = { it.id },
            resolveConflict = { l, r -> if (l.updatedAtMillis >= r.updatedAtMillis) l else r },
        ).map { ch ->
            ch.copy(
                linkedSavingsWalletId = ch.linkedSavingsWalletId?.takeIf { it in wallets },
                linkedSavingsGoalId = ch.linkedSavingsGoalId?.takeIf { it in savingsGoals },
            )
        }.associateBy { it.id }

        val challengeRules = mergeList(
            base = base?.challengeRules,
            local = local.challengeRules,
            remote = remote.challengeRules,
            keyOf = { it.id },
            resolveConflict = { l, r -> if (l.updatedAtMillis >= r.updatedAtMillis) l else r },
        ).filter { it.challengeId in challenges }

        val challengeSlips = mergeList(
            base = base?.challengeSlips,
            local = local.challengeSlips,
            remote = remote.challengeSlips,
            keyOf = { it.id },
            resolveConflict = { l, r -> if (l.updatedAtMillis >= r.updatedAtMillis) l else r },
        ).filter { it.challengeId in challenges }

        return PitakaBackupData(
            wallets = wallets.values.toList(),
            categories = categories.values.toList(),
            savingsGoals = savingsGoals.values.toList(),
            savingsGoalAllocations = savingsGoalAllocations.values.toList(),
            billRules = billRules.values.toList(),
            billOccurrences = billOccurrences.values.toList(),
            people = people.values.toList(),
            debts = debts.values.toList(),
            debtPayments = debtPayments.values.toList(),
            transactions = transactions.values.toList(),
            entryTemplates = entryTemplates.values.toList(),
            categoryBudgets = categoryBudgets.values.toList(),
            routineRules = routineRules.values.toList(),
            routineOccurrences = routineOccurrences.values.toList(),
            labels = labels.values.toList(),
            transactionLabels = transactionLabels.values.toList(),
            challenges = challenges.values.toList(),
            challengeRules = challengeRules,
            challengeSlips = challengeSlips,
        )
    }

    private fun mergePreferencesThreeWay(
        base: SyncedPreferencesDto,
        local: SyncedPreferencesDto,
        remote: SyncedPreferencesDto,
        localIsNewer: Boolean,
    ): SyncedPreferencesDto {
        fun <T> pick(b: T, l: T, r: T): T = when {
            l == r -> l
            l == b -> r
            r == b -> l
            localIsNewer -> l
            else -> r
        }

        fun <T> mergeSet(b: List<T>, l: List<T>, r: List<T>): List<T> {
            val bSet = b.toSet()
            val lSet = l.toSet()
            val rSet = r.toSet()
            val addedLocal = lSet - bSet
            val addedRemote = rSet - bSet
            val removedLocal = bSet - lSet
            val removedRemote = bSet - rSet
            return ((bSet - removedLocal - removedRemote) + addedLocal + addedRemote).toList()
        }

        return SyncedPreferencesDto(
            themeMode = pick(base.themeMode, local.themeMode, remote.themeMode),
            themePalette = pick(base.themePalette, local.themePalette, remote.themePalette),
            showLoggingStreak = pick(base.showLoggingStreak, local.showLoggingStreak, remote.showLoggingStreak),
            noSpendEpochDays = mergeSet(base.noSpendEpochDays, local.noSpendEpochDays, remote.noSpendEpochDays),
            profileDisplayName = pick(base.profileDisplayName, local.profileDisplayName, remote.profileDisplayName),
            profileTagline = pick(base.profileTagline, local.profileTagline, remote.profileTagline),
            profileAvatarToneIndex = pick(base.profileAvatarToneIndex, local.profileAvatarToneIndex, remote.profileAvatarToneIndex),
            billRemindersEnabled = pick(base.billRemindersEnabled, local.billRemindersEnabled, remote.billRemindersEnabled),
            billReminderHour = pick(base.billReminderHour, local.billReminderHour, remote.billReminderHour),
            utangRemindersEnabled = pick(base.utangRemindersEnabled, local.utangRemindersEnabled, remote.utangRemindersEnabled),
            utangReminderHour = pick(base.utangReminderHour, local.utangReminderHour, remote.utangReminderHour),
            dailyNudgeEnabled = pick(base.dailyNudgeEnabled, local.dailyNudgeEnabled, remote.dailyNudgeEnabled),
            dailyNudgeHour = pick(base.dailyNudgeHour, local.dailyNudgeHour, remote.dailyNudgeHour),
            weeklyRecapEnabled = pick(base.weeklyRecapEnabled, local.weeklyRecapEnabled, remote.weeklyRecapEnabled),
            weeklyRecapHour = pick(base.weeklyRecapHour, local.weeklyRecapHour, remote.weeklyRecapHour),
            savingsRemindersEnabled = pick(base.savingsRemindersEnabled, local.savingsRemindersEnabled, remote.savingsRemindersEnabled),
            savingsReminderHour = pick(base.savingsReminderHour, local.savingsReminderHour, remote.savingsReminderHour),
            dismissedRoutineSuggestions = mergeSet(
                base.dismissedRoutineSuggestions,
                local.dismissedRoutineSuggestions,
                remote.dismissedRoutineSuggestions,
            ),
        )
    }

    private fun mergePreferencesTwoWay(
        local: SyncedPreferencesDto,
        remote: SyncedPreferencesDto,
        localIsNewer: Boolean,
    ): SyncedPreferencesDto {
        val primary = if (localIsNewer) local else remote
        val secondary = if (localIsNewer) remote else local
        return primary.copy(
            profileDisplayName = primary.profileDisplayName.ifBlank { secondary.profileDisplayName },
            profileTagline = primary.profileTagline.ifBlank { secondary.profileTagline },
            noSpendEpochDays = (local.noSpendEpochDays + remote.noSpendEpochDays).distinct().sorted(),
            dismissedRoutineSuggestions = (local.dismissedRoutineSuggestions + remote.dismissedRoutineSuggestions)
                .distinct()
                .sorted(),
        )
    }

    private fun <T, K> mergeList(
        base: List<T>?,
        local: List<T>,
        remote: List<T>,
        keyOf: (T) -> K,
        resolveConflict: (local: T, remote: T) -> T,
    ): List<T> {
        val localMap = local.associateBy(keyOf)
        val remoteMap = remote.associateBy(keyOf)
        if (base == null) {
            val allKeys = LinkedHashSet<K>().apply {
                addAll(remoteMap.keys)
                addAll(localMap.keys)
            }
            return allKeys.mapNotNull { key ->
                val l = localMap[key]
                val r = remoteMap[key]
                when {
                    l != null && r != null -> if (l == r) l else resolveConflict(l, r)
                    l != null -> l
                    else -> r
                }
            }
        }

        val baseMap = base.associateBy(keyOf)
        val allKeys = LinkedHashSet<K>().apply {
            addAll(baseMap.keys)
            addAll(remoteMap.keys)
            addAll(localMap.keys)
        }
        val result = ArrayList<T>(allKeys.size)
        for (key in allKeys) {
            val b = baseMap[key]
            val l = localMap[key]
            val r = remoteMap[key]
            val chosen: T? = when {
                b == null -> when {
                    l != null && r != null -> if (l == r) l else resolveConflict(l, r)
                    l != null -> l
                    else -> r
                }
                l == null && r == null -> null
                l == null && r != null -> if (r == b) null else r
                l != null && r == null -> if (l == b) null else l
                else -> when {
                    l == r -> l
                    l == b -> r
                    r == b -> l
                    else -> resolveConflict(l!!, r!!)
                }
            }
            if (chosen != null) {
                result.add(chosen)
            }
        }
        return result
    }

    private fun <T, K> buildPool(
        remote: List<T>,
        local: List<T>,
        base: List<T>?,
        keyOf: (T) -> K,
    ): Map<K, T> {
        val pool = HashMap<K, T>()
        base?.forEach { pool[keyOf(it)] = it }
        local.forEach { pool[keyOf(it)] = it }
        remote.forEach { pool[keyOf(it)] = it }
        return pool
    }

    private fun pickBetterRoutineOccurrence(
        a: RoutineOccurrenceBackupDto,
        b: RoutineOccurrenceBackupDto,
        preferFirstOnTie: Boolean,
    ): RoutineOccurrenceBackupDto {
        val rankA = routineStatusRank(a.status)
        val rankB = routineStatusRank(b.status)
        if (rankA != rankB) return if (rankA > rankB) a else b
        val confA = a.confirmedAtMillis ?: -1L
        val confB = b.confirmedAtMillis ?: -1L
        if (confA != confB) return if (confA > confB) a else b
        return if (preferFirstOnTie) a else b
    }

    private fun routineStatusRank(rawStatus: String): Int = when (rawStatus) {
        RoutineOccurrenceStatus.CONFIRMED.name -> 3
        RoutineOccurrenceStatus.SKIPPED.name -> 2
        RoutineOccurrenceStatus.PENDING.name -> 1
        else -> 0
    }
}
