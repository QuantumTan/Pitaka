package com.pitaka.app.ui.quickadd

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pitaka.app.data.media.ReceiptStorageManager
import com.pitaka.app.data.repository.DebtRepository
import com.pitaka.app.data.repository.LabelRepository
import com.pitaka.app.data.repository.SettingsRepository
import com.pitaka.app.data.repository.TemplateRepository
import com.pitaka.app.data.repository.TransactionRepository
import com.pitaka.app.data.repository.WalletRepository
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.BudgetOverview
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.usecase.ObserveBudgetOverviewUseCase
import com.pitaka.app.domain.usecase.UndoAction
import com.pitaka.app.ui.app.PrintedReceiptSlip
import com.pitaka.app.ui.app.UiFeedbackBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class QuickAddViewModel(
    private val walletRepository: WalletRepository,
    private val transactionRepository: TransactionRepository,
    private val settingsRepository: SettingsRepository,
    private val feedbackBus: UiFeedbackBus,
    private val templateRepository: TemplateRepository? = null,
    observeBudgetOverview: ObserveBudgetOverviewUseCase? = null,
    private val debtRepository: DebtRepository? = null,
    private val labelRepository: LabelRepository? = null,
) : ViewModel() {

    private val currentMonth = MutableStateFlow(YearMonth.now())
    private val templatesFlow = templateRepository?.observeAllTemplates() ?: flowOf(emptyList())
    private val budgetsFlow = if (observeBudgetOverview != null) {
        currentMonth.flatMapLatest { month -> observeBudgetOverview(month) }
    } else {
        flowOf(BudgetOverview())
    }
    private var pendingReceiptFileName: String? = null

    fun refreshMonth(month: YearMonth = YearMonth.now()) {
        if (currentMonth.value != month) {
            currentMonth.value = month
        }
    }

    fun setPendingReceiptFileName(fileName: String?) {
        pendingReceiptFileName = fileName
    }

    fun discardPendingReceipt(context: Context) {
        val fileToDelete = pendingReceiptFileName ?: return
        pendingReceiptFileName = null
        val appContext = context.applicationContext
        viewModelScope.launch(Dispatchers.IO) {
            ReceiptStorageManager.deleteReceipt(appContext, fileToDelete)
        }
    }

    val uiState: StateFlow<QuickAddUiState> = combine(
        combine(
            walletRepository.observeWalletBalances(),
            settingsRepository.lastUsedWalletId,
            walletRepository.observeCategories(CategoryDirection.EXPENSE),
            walletRepository.observeCategories(CategoryDirection.INCOME),
        ) { wallets, lastWalletId, expCats, incCats ->
            QuickAddCore(wallets, lastWalletId, expCats.filterNot { it.isSystem }, incCats)
        },
        templatesFlow,
        budgetsFlow,
    ) { core, templates, budgetOverview ->
        QuickAddUiState(
            wallets = core.wallets,
            lastUsedWalletId = core.lastWalletId,
            expenseCategories = core.expCats,
            incomeCategories = core.incCats,
            expenseTemplates = templates.filter { it.direction == CategoryDirection.EXPENSE },
            incomeTemplates = templates.filter { it.direction == CategoryDirection.INCOME },
            budgetsByCategoryId = budgetOverview.budgetedCategories.associateBy { it.category.id },
        )
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = QuickAddUiState(),
        )

    suspend fun saveTemplate(
        title: String,
        direction: CategoryDirection,
        amountCentavos: Long,
        walletId: String?,
        categoryId: String,
        note: String,
    ): Result<Unit> = runCatching {
        val repo = templateRepository ?: error("Templates unavailable")
        repo.saveTemplate(
            title = title,
            direction = direction,
            amountCentavos = amountCentavos,
            walletId = walletId,
            categoryId = categoryId,
            note = note,
        )
        feedbackBus.emit("Saved template \"$title\"")
    }

    suspend fun deleteTemplate(templateId: String): Result<Unit> = runCatching {
        templateRepository?.deleteTemplate(templateId)
        feedbackBus.emit("Template removed")
    }

    suspend fun markTemplateUsed(templateId: String) {
        runCatching { templateRepository?.recordTemplateUsed(templateId) }
    }

    suspend fun createCategory(
        name: String,
        direction: CategoryDirection,
        iconKey: String,
    ): Result<String> = runCatching {
        val id = walletRepository.createCategory(name = name, direction = direction, iconKey = iconKey)
        feedbackBus.emit("Added category ${name.trim()}")
        id
    }

    suspend fun saveExpenseWithKkbSplit(
        walletId: String,
        categoryId: String,
        amountCentavos: Long,
        note: String,
        occurredAtMillis: Long,
        splitPersonName: String,
        splitShareCentavos: Long,
        splitNote: String = "",
    ): Result<Unit> = runCatching {
        val cleanPerson = splitPersonName.trim()
        require(cleanPerson.isNotEmpty()) { "Enter who owes you for the KKB split" }
        require(splitShareCentavos in 1L..amountCentavos) { "Split share must be within the total expense" }
        val (cleanNote, tagNames) = extractHashtags(note)
        val state = uiState.value
        val catName = state.expenseCategories.firstOrNull { it.id == categoryId }?.name ?: "Expense"
        val walletName = state.wallets.firstOrNull { it.wallet.id == walletId }?.wallet?.name ?: "Wallet"
        val cleanSplitNote = splitNote.trim()
        val debtNote = when {
            cleanSplitNote.isNotEmpty() -> cleanSplitNote
            cleanNote.isNotBlank() -> "KKB: ${cleanNote.trim()}"
            else -> "KKB: $catName"
        }
        val receipt = pendingReceiptFileName
        val (txId, debtId) = transactionRepository.recordExpenseWithKkbSplit(
            walletId = walletId,
            categoryId = categoryId,
            amountCentavos = amountCentavos,
            note = cleanNote,
            occurredAtMillis = occurredAtMillis,
            splitPersonName = cleanPerson,
            splitShareCentavos = splitShareCentavos,
            debtNote = debtNote,
            receiptFileName = receipt,
        )
        attachTagsIfPresent(txId, tagNames)
        pendingReceiptFileName = null
        settingsRepository.setLastUsedWalletId(walletId)

        feedbackBus.emit(
            message = "Saved ${Money.formatPhp(amountCentavos)} + KKB utang for $cleanPerson",
            undoAction = UndoAction.DeleteKkbExpense(transactionId = txId, debtId = debtId),
            receiptSlip = PrintedReceiptSlip(
                id = System.nanoTime(),
                title = "$catName (KKB)",
                subtitle = "$walletName, $cleanPerson owes ${Money.formatPhp(splitShareCentavos)}",
                amountText = Money.formatPhp(-amountCentavos),
                isPositive = false,
            ),
        )
    }

    suspend fun saveExpense(
        walletId: String,
        categoryId: String,
        amountCentavos: Long,
        note: String,
        occurredAtMillis: Long,
    ): Result<Unit> = runCatching {
        val (cleanNote, tagNames) = extractHashtags(note)
        val receipt = pendingReceiptFileName
        val id = transactionRepository.recordExpense(
            walletId = walletId,
            categoryId = categoryId,
            amountCentavos = amountCentavos,
            note = cleanNote,
            occurredAtMillis = occurredAtMillis,
            receiptFileName = receipt,
        )
        attachTagsIfPresent(id, tagNames)
        pendingReceiptFileName = null
        settingsRepository.setLastUsedWalletId(walletId)
        val state = uiState.value
        val catName = state.expenseCategories.firstOrNull { it.id == categoryId }?.name ?: "Expense"
        val walletName = state.wallets.firstOrNull { it.wallet.id == walletId }?.wallet?.name ?: "Wallet"
        val formatted = Money.formatPhp(-amountCentavos)
        feedbackBus.emit(
            message = "Saved expense ${Money.formatPhp(amountCentavos)}",
            undoAction = UndoAction.DeleteTransaction(id),
            receiptSlip = PrintedReceiptSlip(
                id = System.nanoTime(),
                title = catName,
                subtitle = if (cleanNote.isNotBlank()) "$walletName, ${cleanNote.trim()}" else walletName,
                amountText = formatted,
                isPositive = false,
            ),
        )
    }

    suspend fun saveIncome(
        walletId: String,
        categoryId: String,
        amountCentavos: Long,
        note: String,
        occurredAtMillis: Long,
    ): Result<Unit> = runCatching {
        val (cleanNote, tagNames) = extractHashtags(note)
        val receipt = pendingReceiptFileName
        val id = transactionRepository.recordIncome(
            walletId = walletId,
            categoryId = categoryId,
            amountCentavos = amountCentavos,
            note = cleanNote,
            occurredAtMillis = occurredAtMillis,
            receiptFileName = receipt,
        )
        attachTagsIfPresent(id, tagNames)
        pendingReceiptFileName = null
        settingsRepository.setLastUsedWalletId(walletId)
        val state = uiState.value
        val catName = state.incomeCategories.firstOrNull { it.id == categoryId }?.name ?: "Income"
        val walletName = state.wallets.firstOrNull { it.wallet.id == walletId }?.wallet?.name ?: "Wallet"
        val formatted = Money.formatPhp(amountCentavos, showSign = true)
        feedbackBus.emit(
            message = "Saved income ${Money.formatPhp(amountCentavos)}",
            undoAction = UndoAction.DeleteTransaction(id),
            receiptSlip = PrintedReceiptSlip(
                id = System.nanoTime(),
                title = catName,
                subtitle = if (cleanNote.isNotBlank()) "$walletName, ${cleanNote.trim()}" else walletName,
                amountText = formatted,
                isPositive = true,
            ),
        )
    }

    private suspend fun attachTagsIfPresent(transactionId: String, tagNames: List<String>) {
        val repo = labelRepository ?: return
        if (tagNames.isEmpty()) return
        val labelIds = repo.resolveOrCreateLabelIds(tagNames)
        if (labelIds.isNotEmpty()) {
            repo.setLabelsForTransaction(transactionId, labelIds)
        }
    }

    private fun extractHashtags(rawNote: String): Pair<String, List<String>> {
        if (!rawNote.contains('#')) return rawNote to emptyList()
        val tokens = rawNote.trim().split(Regex("\\s+"))
        val kept = mutableListOf<String>()
        val tags = mutableListOf<String>()
        for (token in tokens) {
            if (token.startsWith("#") && token.length > 1) {
                val cleaned = LabelRepository.normalizeLabelName(token)
                if (cleaned.isNotEmpty()) {
                    tags.add(cleaned)
                    continue
                }
            }
            kept.add(token)
        }
        return kept.joinToString(" ") to tags
    }

    suspend fun saveTransfer(
        fromWalletId: String,
        toWalletId: String,
        amountCentavos: Long,
        feeCentavos: Long,
        note: String,
        occurredAtMillis: Long,
    ): Result<Unit> = runCatching {
        val groupId = transactionRepository.recordTransfer(
            fromWalletId = fromWalletId,
            toWalletId = toWalletId,
            amountCentavos = amountCentavos,
            feeCentavos = feeCentavos,
            note = note,
            occurredAtMillis = occurredAtMillis,
        )
        val feeSuffix = if (feeCentavos > 0L) " (+${Money.formatPhp(feeCentavos)} fee)" else ""
        val state = uiState.value
        val fromName = state.wallets.firstOrNull { it.wallet.id == fromWalletId }?.wallet?.name ?: "From"
        val toName = state.wallets.firstOrNull { it.wallet.id == toWalletId }?.wallet?.name ?: "To"
        feedbackBus.emit(
            message = "Transferred ${Money.formatPhp(amountCentavos)}$feeSuffix",
            undoAction = UndoAction.DeleteTransferGroup(groupId),
            receiptSlip = PrintedReceiptSlip(
                id = System.nanoTime(),
                title = "Transfer",
                subtitle = "$fromName to $toName$feeSuffix",
                amountText = Money.formatPhp(amountCentavos),
                isPositive = false,
            ),
        )
    }
}

private data class QuickAddCore(
    val wallets: List<com.pitaka.app.domain.model.WalletWithBalance>,
    val lastWalletId: String?,
    val expCats: List<com.pitaka.app.domain.model.Category>,
    val incCats: List<com.pitaka.app.domain.model.Category>,
)
