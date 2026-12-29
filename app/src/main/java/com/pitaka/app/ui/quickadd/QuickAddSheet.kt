package com.pitaka.app.ui.quickadd

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Dialpad
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import com.pitaka.app.data.media.ReceiptStorageManager
import com.pitaka.app.domain.calculator.AmountExpressionEvaluator
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.calculator.OfflineEntryParser
import com.pitaka.app.domain.model.Category
import com.pitaka.app.domain.model.CategoryBudgetProgress
import com.pitaka.app.domain.model.CategoryDirection
import com.pitaka.app.domain.model.EntryTemplate
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.app.LocalSuppressNextAppLock
import com.pitaka.app.ui.components.CATEGORY_ICON_OPTIONS
import com.pitaka.app.ui.components.EmptyState
import com.pitaka.app.ui.components.PitakaChip
import com.pitaka.app.ui.components.PitakaDatePickerDialog
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaModalSheet
import com.pitaka.app.ui.components.PitakaMotion
import com.pitaka.app.ui.components.PitakaSlidingSegmentBar
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.RollingPesoText
import com.pitaka.app.ui.components.ScreenPadding
import com.pitaka.app.ui.components.ToneIcon
import com.pitaka.app.ui.components.categoryVectorFor
import com.pitaka.app.ui.components.dateToOccurredAtMillis
import com.pitaka.app.ui.components.formatTransactionDateChipLabel
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.components.tactilePress
import com.pitaka.app.ui.components.walletKindIcon
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.roundToInt

private val QuickAddDenominations = listOf(
    50 to "+₱50",
    100 to "+₱100",
    200 to "+₱200",
    500 to "+₱500",
    1000 to "+₱1k",
)
private val TransferAmountPresets = listOf("500" to "₱500", "1000" to "₱1,000")
private val TransferFeePresets = listOf("" to "₱0", "15" to "₱15", "25" to "₱25")
private const val MAX_KEYPAD_EXPRESSION_LENGTH = 18

enum class QuickAddMode(val label: String) {
    EXPENSE("Expense"),
    INCOME("Income"),
    TRANSFER("Transfer"),
}

internal enum class KkbSplitMode(val label: String, val divisor: Int?) {
    HALF("Half (50%)", 2),
    TWO_THIRDS("2/3 share", 3),
    THREE_FOURTHS("3/4 share", 4),
    MANUAL("Manual amount", null),
}

internal sealed interface KkbSplitResolution {
    data class Valid(val shareCentavos: Long) : KkbSplitResolution
    data object PendingTotal : KkbSplitResolution
    data class Invalid(val message: String) : KkbSplitResolution
}

internal fun resolveKkbSplitShare(
    totalCentavos: Long,
    mode: KkbSplitMode,
    manualAmountInput: String,
): KkbSplitResolution {
    val divisor = mode.divisor
    if (divisor != null) {
        if (totalCentavos <= 0L) return KkbSplitResolution.PendingTotal
        val rawShare = if (totalCentavos <= Long.MAX_VALUE / (divisor - 1)) {
            (totalCentavos * (divisor - 1)) / divisor
        } else {
            totalCentavos - (totalCentavos / divisor)
        }
        return KkbSplitResolution.Valid(rawShare.coerceIn(1L, totalCentavos))
    }

    val trimmed = manualAmountInput.trim()
    if (trimmed.isEmpty()) {
        return KkbSplitResolution.Invalid("Enter how much they owe.")
    }
    val parsed = Money.parsePesosToCentavos(trimmed)
    if (parsed == null || parsed <= 0L) {
        return KkbSplitResolution.Invalid("Enter a split amount greater than ₱0.00.")
    }
    if (totalCentavos > 0L && parsed > totalCentavos) {
        return KkbSplitResolution.Invalid("Can't exceed total (${Money.formatPhp(totalCentavos)}).")
    }
    return KkbSplitResolution.Valid(parsed)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddSheet(
    initialMode: QuickAddMode,
    wallets: List<WalletWithBalance>,
    defaultWalletId: String?,
    expenseCategories: List<Category>,
    incomeCategories: List<Category>,
    expenseTemplates: List<EntryTemplate> = emptyList(),
    incomeTemplates: List<EntryTemplate> = emptyList(),
    budgetsByCategoryId: Map<String, CategoryBudgetProgress> = emptyMap(),
    onDismiss: () -> Unit,
    onSaveExpense: suspend (walletId: String, categoryId: String, amountCentavos: Long, note: String, occurredAtMillis: Long) -> Result<Unit>,
    onSaveExpenseWithKkbSplit: (suspend (walletId: String, categoryId: String, amountCentavos: Long, note: String, occurredAtMillis: Long, splitPersonName: String, splitShareCentavos: Long, splitNote: String) -> Result<Unit>)? = null,
    onSaveIncome: suspend (walletId: String, categoryId: String, amountCentavos: Long, note: String, occurredAtMillis: Long) -> Result<Unit>,
    onSaveTransfer: suspend (fromWalletId: String, toWalletId: String, amountCentavos: Long, feeCentavos: Long, note: String, occurredAtMillis: Long) -> Result<Unit>,
    onCreateCategory: (suspend (name: String, direction: CategoryDirection, iconKey: String) -> Result<String>)? = null,
    onSaveTemplate: suspend (title: String, direction: CategoryDirection, amountCentavos: Long, walletId: String?, categoryId: String, note: String) -> Result<Unit> = { _, _, _, _, _, _ -> Result.success(Unit) },
    onDeleteTemplate: suspend (templateId: String) -> Result<Unit> = { Result.success(Unit) },
    onTemplateUsed: suspend (templateId: String) -> Unit = {},
    onPendingReceiptChanged: (String?) -> Unit = {},
    onDraftChanged: (Boolean) -> Unit = {},
    todayEpochDay: Long = LocalDate.now().toEpochDay(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotionEnabled()
    var mode by rememberSaveable { mutableStateOf(initialMode) }
    var hasDraft by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var activePendingReceipt by rememberSaveable { mutableStateOf<String?>(null) }
    var showDiscardConfirm by rememberSaveable { mutableStateOf(false) }
    var pendingModeSwitch by rememberSaveable { mutableStateOf<QuickAddMode?>(null) }

    val handlePendingReceiptChanged: (String?) -> Unit = { fileName ->
        activePendingReceipt = fileName
        onPendingReceiptChanged(fileName)
    }

    LaunchedEffect(hasDraft) {
        onDraftChanged(hasDraft)
    }

    val handleDismissRequest: () -> Unit = {
        if (!isSaving) {
            if (hasDraft) {
                pendingModeSwitch = null
                showDiscardConfirm = true
            } else {
                onDismiss()
            }
        }
    }

    val currentIsSaving by rememberUpdatedState(isSaving)
    val currentHasDraft by rememberUpdatedState(hasDraft)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { target ->
            if (target == SheetValue.Hidden) {
                when {
                    currentIsSaving -> false
                    currentHasDraft -> {
                        pendingModeSwitch = null
                        showDiscardConfirm = true
                        false
                    }
                    else -> true
                }
            } else {
                true
            }
        },
    )

    PitakaModalSheet(
        onDismissRequest = handleDismissRequest,
        dismissOnBackPress = !isSaving,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PitakaSlidingSegmentBar(
                options = QuickAddMode.entries,
                selectedOption = mode,
                labelFor = { it.label },
                onSelect = { targetMode ->
                    if (!isSaving && targetMode != mode) {
                        if (hasDraft) {
                            pendingModeSwitch = targetMode
                            showDiscardConfirm = true
                        } else {
                            mode = targetMode
                        }
                    }
                },
                reducedMotion = reducedMotion,
            )

            AnimatedContent(
                targetState = mode,
                transitionSpec = {
                    if (reducedMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        val forward = targetState.ordinal >= initialState.ordinal
                        val enter = slideInHorizontally(
                            animationSpec = tween(200, easing = PitakaMotion.EaseOutExpo),
                            initialOffsetX = { full -> if (forward) (full * 0.08f).roundToInt() else -(full * 0.08f).roundToInt() },
                        ) + fadeIn(tween(150))
                        val exit = slideOutHorizontally(
                            animationSpec = tween(140, easing = PitakaMotion.EaseOutExpo),
                            targetOffsetX = { full -> if (forward) -(full * 0.06f).roundToInt() else (full * 0.06f).roundToInt() },
                        ) + fadeOut(tween(110))
                        enter togetherWith exit
                    }
                },
                label = "quickAddModeBody",
            ) { currentMode ->
                when (currentMode) {
                    QuickAddMode.EXPENSE -> FastEntryForm(
                        isExpense = true,
                        wallets = wallets,
                        defaultWalletId = defaultWalletId,
                        categories = expenseCategories,
                        templates = expenseTemplates,
                        budgetsByCategoryId = budgetsByCategoryId,
                        onDismiss = onDismiss,
                        onSave = onSaveExpense,
                        onSaveWithKkbSplit = onSaveExpenseWithKkbSplit,
                        onCreateCategory = onCreateCategory?.let { create ->
                            { name, iconKey -> create(name, CategoryDirection.EXPENSE, iconKey) }
                        },
                        onSaveTemplate = { title, amount, walletId, catId, note ->
                            onSaveTemplate(title, CategoryDirection.EXPENSE, amount, walletId, catId, note)
                        },
                        onDeleteTemplate = onDeleteTemplate,
                        onTemplateUsed = onTemplateUsed,
                        onPendingReceiptChanged = handlePendingReceiptChanged,
                        onDraftChanged = { hasDraft = it },
                        onSavingChanged = { isSaving = it },
                        todayEpochDay = todayEpochDay,
                    )

                    QuickAddMode.INCOME -> FastEntryForm(
                        isExpense = false,
                        wallets = wallets,
                        defaultWalletId = defaultWalletId,
                        categories = incomeCategories,
                        templates = incomeTemplates,
                        onDismiss = onDismiss,
                        onSave = onSaveIncome,
                        onCreateCategory = onCreateCategory?.let { create ->
                            { name, iconKey -> create(name, CategoryDirection.INCOME, iconKey) }
                        },
                        onSaveTemplate = { title, amount, walletId, catId, note ->
                            onSaveTemplate(title, CategoryDirection.INCOME, amount, walletId, catId, note)
                        },
                        onDeleteTemplate = onDeleteTemplate,
                        onTemplateUsed = onTemplateUsed,
                        onPendingReceiptChanged = handlePendingReceiptChanged,
                        onDraftChanged = { hasDraft = it },
                        onSavingChanged = { isSaving = it },
                        todayEpochDay = todayEpochDay,
                    )

                    QuickAddMode.TRANSFER -> TransferEntryForm(
                        wallets = wallets,
                        defaultFromWalletId = defaultWalletId,
                        onDismiss = onDismiss,
                        onSaveTransfer = onSaveTransfer,
                        onDraftChanged = { hasDraft = it },
                        onSavingChanged = { isSaving = it },
                        todayEpochDay = todayEpochDay,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (showDiscardConfirm) {
        val targetMode = pendingModeSwitch
        AlertDialog(
            onDismissRequest = {
                showDiscardConfirm = false
                pendingModeSwitch = null
            },
            shape = MaterialTheme.shapes.large,
            title = {
                Text(
                    text = if (targetMode != null) "Switch to ${targetMode.label}?" else "Discard entry?",
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Text(
                    text = if (targetMode != null) {
                        "Your unsaved details in ${mode.label} will be cleared."
                    } else {
                        "You have unsaved details in Quick Add."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDiscardConfirm = false
                        pendingModeSwitch = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Keep editing")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardConfirm = false
                        if (targetMode != null) {
                            val fileToDelete = activePendingReceipt
                            activePendingReceipt = null
                            onPendingReceiptChanged(null)
                            if (fileToDelete != null) {
                                val appContext = context.applicationContext
                                scope.launch(Dispatchers.IO) {
                                    ReceiptStorageManager.deleteReceipt(appContext, fileToDelete)
                                }
                            }
                            mode = targetMode
                            pendingModeSwitch = null
                            hasDraft = false
                        } else {
                            activePendingReceipt = null
                            onDismiss()
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text(
                        text = if (targetMode != null) "Switch" else "Discard",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun FastEntryForm(
    isExpense: Boolean,
    wallets: List<WalletWithBalance>,
    defaultWalletId: String?,
    categories: List<Category>,
    templates: List<EntryTemplate> = emptyList(),
    budgetsByCategoryId: Map<String, CategoryBudgetProgress> = emptyMap(),
    onDismiss: () -> Unit,
    onSave: suspend (walletId: String, categoryId: String, amountCentavos: Long, note: String, occurredAtMillis: Long) -> Result<Unit>,
    onSaveWithKkbSplit: (suspend (walletId: String, categoryId: String, amountCentavos: Long, note: String, occurredAtMillis: Long, splitPersonName: String, splitShareCentavos: Long, splitNote: String) -> Result<Unit>)? = null,
    onCreateCategory: (suspend (name: String, iconKey: String) -> Result<String>)? = null,
    onSaveTemplate: suspend (title: String, amountCentavos: Long, walletId: String?, categoryId: String, note: String) -> Result<Unit> = { _, _, _, _, _ -> Result.success(Unit) },
    onDeleteTemplate: suspend (templateId: String) -> Result<Unit> = { Result.success(Unit) },
    onTemplateUsed: suspend (templateId: String) -> Unit = {},
    onPendingReceiptChanged: (String?) -> Unit = {},
    onDraftChanged: (Boolean) -> Unit = {},
    onSavingChanged: (Boolean) -> Unit = {},
    todayEpochDay: Long = LocalDate.now().toEpochDay(),
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val suppressNextAppLock = LocalSuppressNextAppLock.current
    val scope = rememberCoroutineScope()
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()
    val haptics = LocalHapticFeedback.current

    val today = remember(todayEpochDay) { LocalDate.ofEpochDay(todayEpochDay) }
    var previousTodayEpochDay by rememberSaveable(isExpense) { mutableStateOf(todayEpochDay) }
    var expression by rememberSaveable(isExpense) { mutableStateOf("") }
    var selectedWalletId by rememberSaveable(isExpense) { mutableStateOf(defaultWalletId) }
    var selectedCategoryId by rememberSaveable(isExpense) { mutableStateOf<String?>(null) }
    var selectedEpochDay by rememberSaveable(isExpense) { mutableStateOf(todayEpochDay) }
    LaunchedEffect(todayEpochDay) {
        if (todayEpochDay != previousTodayEpochDay) {
            if (selectedEpochDay == previousTodayEpochDay) {
                selectedEpochDay = todayEpochDay
            }
            previousTodayEpochDay = todayEpochDay
        }
    }
    var showDatePickerRow by rememberSaveable(isExpense) { mutableStateOf(false) }
    var showDateDialog by rememberSaveable(isExpense) { mutableStateOf(false) }
    var showWalletPicker by rememberSaveable(isExpense) { mutableStateOf(false) }
    var showNoteField by rememberSaveable(isExpense) { mutableStateOf(false) }
    var useTextLogging by rememberSaveable(isExpense) { mutableStateOf(false) }
    var textLogInput by rememberSaveable(isExpense) { mutableStateOf("") }
    var note by rememberSaveable(isExpense) { mutableStateOf("") }
    var receiptFileName by rememberSaveable(isExpense) { mutableStateOf<String?>(null) }
    var showReceiptOptionsDialog by rememberSaveable(isExpense) { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    LaunchedEffect(isSaving) {
        onSavingChanged(isSaving)
    }
    DisposableEffect(Unit) {
        onDispose { onSavingChanged(false) }
    }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val imported = withContext(Dispatchers.IO) {
                    ReceiptStorageManager.importFromUri(context, uri)
                }
                if (imported != null) {
                    val previous = receiptFileName
                    receiptFileName = imported
                    onPendingReceiptChanged(imported)
                    if (previous != null && previous != imported) {
                        withContext(Dispatchers.IO) {
                            ReceiptStorageManager.deleteReceipt(context, previous)
                        }
                    }
                } else {
                    errorMessage = "Could not import receipt photo."
                }
            }
        }
    }
    var activeTemplateId by rememberSaveable(isExpense) { mutableStateOf<String?>(null) }
    var showSaveTemplateDialog by rememberSaveable(isExpense) { mutableStateOf(false) }
    var templateTitleInput by rememberSaveable(isExpense) { mutableStateOf("") }
    var isSavingTemplate by remember { mutableStateOf(false) }
    var saveTemplateError by remember { mutableStateOf<String?>(null) }
    var showManageTemplatesDialog by rememberSaveable(isExpense) { mutableStateOf(false) }
    var pendingDeleteTemplateId by rememberSaveable(isExpense) { mutableStateOf<String?>(null) }
    var isDeletingTemplate by remember { mutableStateOf(false) }
    var manageTemplatesError by remember { mutableStateOf<String?>(null) }
    var showCreateCategoryDialog by rememberSaveable(isExpense) { mutableStateOf(false) }
    var newCategoryName by rememberSaveable(isExpense) { mutableStateOf("") }
    var newCategoryIconKey by rememberSaveable(isExpense) { mutableStateOf(CATEGORY_ICON_OPTIONS.first().key) }
    var newCategoryError by remember { mutableStateOf<String?>(null) }
    var isCreatingCategory by remember { mutableStateOf(false) }
    var showKkbSplit by rememberSaveable(isExpense) { mutableStateOf(false) }
    var kkbPersonName by rememberSaveable(isExpense) { mutableStateOf("") }
    var kkbSplitMode by rememberSaveable(isExpense) { mutableStateOf(KkbSplitMode.HALF) }
    var kkbManualAmountInput by rememberSaveable(isExpense) { mutableStateOf("") }
    var kkbManualAmountError by remember { mutableStateOf<String?>(null) }
    var kkbNote by rememberSaveable(isExpense) { mutableStateOf("") }
    val selectedDate = LocalDate.ofEpochDay(selectedEpochDay)

    LaunchedEffect(wallets, defaultWalletId) {
        if (selectedWalletId == null || wallets.none { it.wallet.id == selectedWalletId }) {
            selectedWalletId = defaultWalletId ?: wallets.firstOrNull()?.wallet?.id
        }
    }
    LaunchedEffect(categories) {
        if (selectedCategoryId != null && categories.none { it.id == selectedCategoryId }) {
            selectedCategoryId = null
        }
    }

    val formHasDraft = expression.isNotEmpty() ||
        note.isNotBlank() ||
        textLogInput.isNotBlank() ||
        kkbPersonName.isNotBlank() ||
        (showKkbSplit && kkbSplitMode == KkbSplitMode.MANUAL && kkbManualAmountInput.isNotBlank()) ||
        (showKkbSplit && kkbNote.isNotBlank()) ||
        receiptFileName != null
    LaunchedEffect(formHasDraft) {
        onDraftChanged(formHasDraft)
    }
    LaunchedEffect(receiptFileName) {
        onPendingReceiptChanged(receiptFileName)
    }

    val evaluatedCentavos = remember(expression) { AmountExpressionEvaluator.evaluateCentavos(expression) }
    val parsedTextEntry = remember(useTextLogging, textLogInput, wallets, categories, selectedWalletId, today, isExpense) {
        if (!useTextLogging) {
            null
        } else {
            OfflineEntryParser.parse(
                input = textLogInput,
                wallets = wallets,
                expenseCategories = if (isExpense) categories else emptyList(),
                incomeCategories = if (!isExpense) categories else emptyList(),
                defaultDirection = if (isExpense) CategoryDirection.EXPENSE else CategoryDirection.INCOME,
                defaultWalletId = selectedWalletId,
                today = today,
            )
        }
    }
    val selectedWallet = wallets.firstOrNull { it.wallet.id == selectedWalletId }
    val hasOperator = !useTextLogging && (expression.contains('+') || expression.contains('-'))
    val stageAmountText = if (useTextLogging) {
        parsedTextEntry?.amountCentavos?.let { Money.formatPhp(it) } ?: "₱0"
    } else if (expression.isEmpty()) {
        "₱0"
    } else {
        "₱$expression"
    }
    val stageHasAmount = if (useTextLogging) {
        parsedTextEntry?.amountCentavos != null
    } else {
        expression.isNotEmpty()
    }

    fun appendKey(key: String) {
        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        errorMessage = null
        kkbManualAmountError = null
        expression = applyKeypadInput(expression, key)
    }

    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val fontScale = LocalDensity.current.fontScale
    val canSavePreset = (if (useTextLogging) parsedTextEntry?.amountCentavos else evaluatedCentavos)
        .let { it != null && it > 0L } &&
        (if (useTextLogging) (parsedTextEntry?.categoryId ?: selectedCategoryId) else selectedCategoryId) != null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = if (extended.isDark) MaterialTheme.colorScheme.background else extended.control,
            border = BorderStroke(
                width = 1.dp,
                color = if (!isExpense && stageHasAmount) {
                    extended.positive.copy(alpha = 0.4f)
                } else {
                    extended.divider
                },
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        RollingPesoText(
                            text = stageAmountText,
                            style = PitakaAmountStyles.keypadDisplay,
                            color = when {
                                !stageHasAmount -> MaterialTheme.colorScheme.onSurfaceVariant
                                !isExpense -> extended.positive
                                else -> MaterialTheme.colorScheme.onSurface
                            },
                            reducedMotion = reducedMotion,
                            digitDurationMs = 110,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (hasOperator && evaluatedCentavos != null) {
                            Text(
                                text = "= ${Money.formatPhp(evaluatedCentavos)}",
                                style = PitakaAmountStyles.row,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                    }
                    PitakaChip(
                        label = if (useTextLogging) "Keypad" else "Type",
                        selected = useTextLogging,
                        leadingIcon = if (useTextLogging) Icons.Outlined.Dialpad else Icons.Outlined.Keyboard,
                        onClick = {
                            useTextLogging = !useTextLogging
                            kkbManualAmountError = null
                            errorMessage = null
                        },
                        reducedMotion = reducedMotion,
                    )
                }

                PitakaDivider()

                val walletFooterContent: @Composable (Modifier) -> Unit = { cellModifier ->
                    val walletExpandedRotation by animateFloatAsState(
                        targetValue = if (showWalletPicker) 180f else 0f,
                        animationSpec = if (reducedMotion) snap() else tween(160),
                        label = "walletPickerChevron",
                    )
                    Row(
                        modifier = cellModifier
                            .heightIn(min = 48.dp)
                            .clickable(
                                role = Role.Button,
                                onClickLabel = "Choose wallet",
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showWalletPicker = !showWalletPicker
                                if (showWalletPicker) showDatePickerRow = false
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (selectedWallet != null) {
                            ToneIcon(
                                icon = walletKindIcon(selectedWallet.wallet.kind),
                                tone = extended.walletTone(selectedWallet.wallet.kind),
                                size = 28.dp,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp),
                        ) {
                            Text(
                                text = selectedWallet?.wallet?.name ?: "Wallet",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (showWalletPicker) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (selectedWallet != null) {
                                Text(
                                    text = Money.formatPhp(selectedWallet.balanceCentavos),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = if (showWalletPicker) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer { rotationZ = walletExpandedRotation },
                        )
                    }
                }

                val dateFooterContent: @Composable (Modifier) -> Unit = { cellModifier ->
                    val dateHighlighted = showDatePickerRow || selectedDate != today
                    Row(
                        modifier = cellModifier
                            .heightIn(min = 48.dp)
                            .clickable(
                                role = Role.Button,
                                onClickLabel = "Choose date",
                            ) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showDatePickerRow = !showDatePickerRow
                                if (showDatePickerRow) showWalletPicker = false
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarToday,
                            contentDescription = null,
                            tint = if (dateHighlighted) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = formatTransactionDateChipLabel(selectedDate, today),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (dateHighlighted) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (largeFont) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        walletFooterContent(Modifier.fillMaxWidth())
                        PitakaDivider()
                        dateFooterContent(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        walletFooterContent(Modifier.weight(1f))
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .padding(vertical = 8.dp)
                                .background(extended.divider),
                        )
                        dateFooterContent(Modifier)
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showDatePickerRow,
            enter = if (reducedMotion) EnterTransition.None else expandVertically(tween(160)) + fadeIn(tween(120)),
            exit = if (reducedMotion) ExitTransition.None else shrinkVertically(tween(120)) + fadeOut(tween(90)),
        ) {
            val isCustomPastDate = selectedDate != today && selectedDate != today.minusDays(1)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PitakaChip(
                    label = "Today",
                    selected = selectedDate == today,
                    onClick = {
                        selectedEpochDay = today.toEpochDay()
                        showDatePickerRow = false
                    },
                    reducedMotion = reducedMotion,
                )
                PitakaChip(
                    label = "Yesterday",
                    selected = selectedDate == today.minusDays(1),
                    onClick = {
                        selectedEpochDay = today.minusDays(1).toEpochDay()
                        showDatePickerRow = false
                    },
                    reducedMotion = reducedMotion,
                )
                PitakaChip(
                    label = if (isCustomPastDate) formatTransactionDateChipLabel(selectedDate, today) else "Pick date",
                    selected = isCustomPastDate,
                    leadingIcon = Icons.Outlined.CalendarToday,
                    onClick = { showDateDialog = true },
                    reducedMotion = reducedMotion,
                )
            }
        }

        AnimatedVisibility(
            visible = showWalletPicker,
            enter = if (reducedMotion) EnterTransition.None else expandVertically(tween(160)) + fadeIn(tween(120)),
            exit = if (reducedMotion) ExitTransition.None else shrinkVertically(tween(120)) + fadeOut(tween(90)),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                wallets.forEach { item ->
                    PitakaChip(
                        label = "${item.wallet.name} (${Money.formatPhp(item.balanceCentavos)})",
                        selected = item.wallet.id == selectedWalletId,
                        leadingIcon = walletKindIcon(item.wallet.kind),
                        onClick = {
                            selectedWalletId = item.wallet.id
                            showWalletPicker = false
                            errorMessage = null
                        },
                        reducedMotion = reducedMotion,
                    )
                }
            }
        }

        val showKkbTool = isExpense && onSaveWithKkbSplit != null
        val toolItems: List<@Composable (Modifier) -> Unit> = buildList {
            add { m ->
                QuickAddToolButton(
                    label = "Note",
                    icon = if (note.isNotBlank()) Icons.Rounded.Check else Icons.Outlined.EditNote,
                    active = showNoteField || note.isNotBlank(),
                    stateLabel = if (note.isNotBlank()) "Added" else null,
                    reducedMotion = reducedMotion,
                    onClick = { showNoteField = !showNoteField },
                    modifier = m,
                )
            }
            add { m ->
                QuickAddToolButton(
                    label = "Receipt",
                    icon = if (receiptFileName != null) Icons.Rounded.Check else Icons.Outlined.PhotoCamera,
                    active = receiptFileName != null,
                    stateLabel = if (receiptFileName != null) "Attached" else null,
                    reducedMotion = reducedMotion,
                    onClick = {
                        if (receiptFileName != null) {
                            showReceiptOptionsDialog = true
                        } else {
                            suppressNextAppLock()
                            runCatching {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            }
                        }
                    },
                    modifier = m,
                )
            }
            if (showKkbTool) {
                add { m ->
                    QuickAddToolButton(
                        label = "Split",
                        spokenLabel = "Split (KKB)",
                        icon = if (showKkbSplit) Icons.Rounded.Check else Icons.Rounded.Handshake,
                        active = showKkbSplit,
                        stateLabel = if (showKkbSplit) "On" else null,
                        reducedMotion = reducedMotion,
                        onClick = {
                            showKkbSplit = !showKkbSplit
                            kkbManualAmountError = null
                            errorMessage = null
                        },
                        modifier = m,
                    )
                }
            }
            add { m ->
                QuickAddToolButton(
                    label = "Preset",
                    spokenLabel = "Save preset",
                    icon = Icons.Outlined.BookmarkBorder,
                    active = false,
                    enabled = canSavePreset,
                    reducedMotion = reducedMotion,
                    onClick = {
                        val effectiveCat = if (useTextLogging) {
                            parsedTextEntry?.categoryId ?: selectedCategoryId
                        } else {
                            selectedCategoryId
                        }
                        val catName = categories.firstOrNull { it.id == effectiveCat }?.name.orEmpty()
                        templateTitleInput = note.trim().ifBlank { catName }
                        saveTemplateError = null
                        showSaveTemplateDialog = true
                    },
                    modifier = m,
                )
            }
        }
        if (largeFont) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                toolItems.chunked(2).forEach { rowTools ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        rowTools.forEach { renderTool ->
                            renderTool(Modifier.weight(1f))
                        }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                toolItems.forEach { renderTool ->
                    renderTool(Modifier.weight(1f))
                }
            }
        }

        if (templates.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                templates.take(8).forEach { template ->
                    val isApplied = activeTemplateId == template.id
                    PitakaChip(
                        label = "${template.title} ${formatCompactTemplateAmount(template.amountCentavos)}",
                        selected = isApplied,
                        leadingIcon = if (isApplied) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            useTextLogging = false
                            textLogInput = ""
                            expression = formatCentavosForKeypad(template.amountCentavos)
                            selectedCategoryId = template.categoryId
                            if (template.walletId != null && wallets.any { it.wallet.id == template.walletId }) {
                                selectedWalletId = template.walletId
                            }
                            note = template.note
                            activeTemplateId = template.id
                            kkbManualAmountError = null
                            errorMessage = null
                        },
                        reducedMotion = reducedMotion,
                    )
                }
                PitakaChip(
                    label = "Manage",
                    selected = false,
                    onClick = {
                        manageTemplatesError = null
                        showManageTemplatesDialog = true
                    },
                    reducedMotion = reducedMotion,
                )
            }
        }

        AnimatedVisibility(
            visible = showNoteField,
            enter = if (reducedMotion) EnterTransition.None else expandVertically(tween(160)) + fadeIn(tween(120)),
            exit = if (reducedMotion) ExitTransition.None else shrinkVertically(tween(120)) + fadeOut(tween(90)),
        ) {
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Note (optional)") },
                singleLine = true,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        AnimatedVisibility(
            visible = isExpense && showKkbSplit && onSaveWithKkbSplit != null,
            enter = if (reducedMotion) EnterTransition.None else expandVertically(tween(180)) + fadeIn(tween(130)),
            exit = if (reducedMotion) ExitTransition.None else shrinkVertically(tween(130)) + fadeOut(tween(100)),
        ) {
            val totalNow = if (useTextLogging) {
                parsedTextEntry?.amountCentavos ?: 0L
            } else {
                evaluatedCentavos ?: 0L
            }
            val kkbResolution = resolveKkbSplitShare(
                totalCentavos = totalNow,
                mode = kkbSplitMode,
                manualAmountInput = kkbManualAmountInput,
            )
            val liveManualError = if (kkbSplitMode == KkbSplitMode.MANUAL) {
                val trimmed = kkbManualAmountInput.trim()
                if (trimmed.isEmpty() || trimmed == ".") {
                    null
                } else {
                    val parsed = Money.parsePesosToCentavos(trimmed)
                    when {
                        parsed == null -> "Enter a valid amount."
                        totalNow > 0L && parsed > totalNow -> "Can't exceed total (${Money.formatPhp(totalNow)})."
                        else -> null
                    }
                }
            } else {
                null
            }
            val displayedManualError = kkbManualAmountError ?: liveManualError
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = extended.fill,
                border = BorderStroke(1.dp, extended.divider),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "KKB split to Utang",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    OutlinedTextField(
                        value = kkbPersonName,
                        onValueChange = {
                            kkbPersonName = it
                            errorMessage = null
                        },
                        label = { Text("Who owes you?") },
                        placeholder = { Text("e.g. Marco, Barkada") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Next,
                        ),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        KkbSplitMode.entries.forEach { splitMode ->
                            PitakaChip(
                                label = splitMode.label,
                                selected = kkbSplitMode == splitMode,
                                onClick = {
                                    kkbSplitMode = splitMode
                                    kkbManualAmountError = null
                                    errorMessage = null
                                },
                                reducedMotion = reducedMotion,
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = kkbSplitMode == KkbSplitMode.MANUAL,
                        enter = if (reducedMotion) EnterTransition.None else expandVertically(tween(160)) + fadeIn(tween(120)),
                        exit = if (reducedMotion) ExitTransition.None else shrinkVertically(tween(120)) + fadeOut(tween(90)),
                    ) {
                        OutlinedTextField(
                            value = kkbManualAmountInput,
                            onValueChange = {
                                kkbManualAmountInput = it
                                kkbManualAmountError = null
                                errorMessage = null
                            },
                            label = { Text("Amount they owe") },
                            placeholder = { Text("0.00") },
                            prefix = { Text("₱ ") },
                            isError = displayedManualError != null,
                            supportingText = when {
                                displayedManualError != null -> {
                                    {
                                        Text(
                                            text = displayedManualError,
                                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                        )
                                    }
                                }
                                totalNow > 0L -> {
                                    { Text("Up to ${Money.formatPhp(totalNow)}") }
                                }
                                else -> null
                            },
                            singleLine = true,
                            shape = MaterialTheme.shapes.small,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Next,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OutlinedTextField(
                        value = kkbNote,
                        onValueChange = {
                            kkbNote = it
                            errorMessage = null
                        },
                        label = { Text("Utang note (optional)") },
                        placeholder = { Text("e.g. Samgyup, grab share") },
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (kkbResolution is KkbSplitResolution.Valid) {
                        val share = kkbResolution.shareCentavos
                        val yourShare = (totalNow - share).takeIf { totalNow > 0L && it > 0L }
                        val summaryText = if (yourShare != null) {
                            "Logs ${Money.formatPhp(share)} as Owed to me in Utang (your share: ${Money.formatPhp(yourShare)})"
                        } else {
                            "Logs ${Money.formatPhp(share)} as Owed to me in Utang"
                        }
                        Text(
                            text = summaryText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            categories.forEach { category ->
                key(category.id) {
                    val isSelected = category.id == selectedCategoryId
                    val tone = if (isExpense) {
                        extended.categoryToneFor(category.name)
                    } else {
                        extended.categoryTone(2)
                    }
                    val budget = if (isExpense) budgetsByCategoryId[category.id] else null
                    val categoryInteraction = remember { MutableInteractionSource() }
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else extended.fill,
                        border = BorderStroke(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else extended.divider,
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .tactilePress(
                                interactionSource = categoryInteraction,
                                pressedScale = 0.96f,
                                reducedMotion = reducedMotion,
                            )
                            .clip(MaterialTheme.shapes.medium)
                            .selectable(
                                selected = isSelected,
                                role = Role.RadioButton,
                                interactionSource = categoryInteraction,
                                indication = ripple(color = MaterialTheme.colorScheme.primary),
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    selectedCategoryId = category.id
                                    errorMessage = null
                                },
                            ),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ToneIcon(
                                icon = categoryVectorFor(category.iconKey, category.name),
                                tone = tone,
                                size = 30.dp,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = category.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (budget != null) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.semantics(mergeDescendants = true) {
                                            contentDescription = "Spent ${Money.formatPhp(budget.spentCentavos)} of ${Money.formatPhp(budget.limitCentavos)} budget" +
                                                if (budget.isOverPlan) ", over budget" else ""
                                        },
                                    ) {
                                        Text(
                                            text = "${formatCompactTemplateAmount(budget.spentCentavos)}/${formatCompactTemplateAmount(budget.limitCentavos)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (budget.isOverPlan) {
                                                extended.warning
                                            } else if (isSelected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            maxLines = 1,
                                        )
                                        if (budget.isOverPlan) {
                                            Text(
                                                text = "Over",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = extended.negative,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (onCreateCategory != null) {
                PitakaChip(
                    label = "New",
                    selected = false,
                    leadingIcon = Icons.Rounded.Add,
                    onClick = {
                        newCategoryName = ""
                        newCategoryError = null
                        newCategoryIconKey = if (isExpense) CATEGORY_ICON_OPTIONS.first().key else "salary"
                        showCreateCategoryDialog = true
                    },
                    reducedMotion = reducedMotion,
                )
            }
        }

        if (errorMessage != null) {
            Text(
                text = errorMessage!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        if (useTextLogging && parsedTextEntry != null) {
            val parsed = parsedTextEntry
            val effectiveDate = if (parsed.date != today) parsed.date else selectedDate
            val effectiveNote = buildString {
                val base = parsed.note.ifBlank { note }
                append(base)
                if (parsed.labelNames.isNotEmpty()) {
                    if (isNotEmpty()) append(' ')
                    append(parsed.labelNames.joinToString(" ") { "#$it" })
                }
            }
            val effectiveWalletId = parsed.walletId ?: selectedWalletId
            val effectiveCategoryId = parsed.categoryId ?: selectedCategoryId
            val parsedWalletName = wallets.firstOrNull { it.wallet.id == effectiveWalletId }?.wallet?.name ?: "Wallet"
            val parsedCatName = categories.firstOrNull { it.id == effectiveCategoryId }?.name

            fun submitTextLog() {
                val centavos = parsed.amountCentavos
                val walletId = effectiveWalletId
                val categoryId = effectiveCategoryId
                if (centavos == null || centavos <= 0L) {
                    errorMessage = "Include an amount, e.g. \"kape 120 gcash\"."
                    return
                }
                if (walletId == null) {
                    errorMessage = "Select a wallet first."
                    return
                }
                if (categoryId == null) {
                    errorMessage = "Pick a category above to save."
                    return
                }
                val useKkb = isExpense && showKkbSplit && onSaveWithKkbSplit != null
                if (useKkb && kkbPersonName.isBlank()) {
                    errorMessage = "Enter who owes you for the KKB split."
                    return
                }
                val kkbShareCentavos = if (useKkb) {
                    when (val resolved = resolveKkbSplitShare(centavos, kkbSplitMode, kkbManualAmountInput)) {
                        is KkbSplitResolution.Valid -> resolved.shareCentavos
                        is KkbSplitResolution.Invalid -> {
                            kkbManualAmountError = resolved.message
                            return
                        }
                        KkbSplitResolution.PendingTotal -> return
                    }
                } else {
                    null
                }
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                val occurredAt = dateToOccurredAtMillis(
                    date = effectiveDate,
                    today = today,
                )
                isSaving = true
                scope.launch {
                    val result = if (useKkb && kkbShareCentavos != null) {
                        onSaveWithKkbSplit!!.invoke(
                            walletId,
                            categoryId,
                            centavos,
                            effectiveNote,
                            occurredAt,
                            kkbPersonName.trim(),
                            kkbShareCentavos,
                            kkbNote.trim(),
                        )
                    } else {
                        onSave(walletId, categoryId, centavos, effectiveNote, occurredAt)
                    }
                    result
                        .onSuccess { onDismiss() }
                        .onFailure { err ->
                            errorMessage = err.message ?: "Could not save entry."
                            isSaving = false
                        }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = textLogInput,
                    onValueChange = {
                        textLogInput = it
                        kkbManualAmountError = null
                        errorMessage = null
                    },
                    label = { Text("Quick type (offline)") },
                    placeholder = { Text(if (isExpense) "kape 120 gcash" else "sweldo 15000 bpi") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (textLogInput.isNotBlank()) {
                    val previewSummary = buildList {
                        parsed.amountCentavos?.let { add(Money.formatPhp(it)) }
                        parsedCatName?.let { add(it) }
                        add(parsedWalletName)
                        parsed.labelNames.forEach { add("#$it") }
                        add(formatTransactionDateChipLabel(effectiveDate, today))
                        if (effectiveNote.isNotBlank()) add("\"$effectiveNote\"")
                    }.joinToString(", ")
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = extended.resiboPaper,
                        border = BorderStroke(1.dp, extended.resiboBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_add_text_preview")
                            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                    ) {
                        Text(
                            text = previewSummary,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (parsed.amountCentavos != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        )
                    }
                }
                PrimaryButton(
                    text = if (isExpense) "Log expense" else "Log income",
                    isLoading = isSaving,
                    onClick = ::submitTextLog,
                )
            }
        } else {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = if (extended.isDark) MaterialTheme.colorScheme.background else extended.control,
            border = BorderStroke(1.dp, extended.divider),
            modifier = Modifier.fillMaxWidth(),
        ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val renderDenominationKey: @Composable (Int, String, Modifier) -> Unit = { pesos, label, keyModifier ->
                val billInteraction = remember { MutableInteractionSource() }
                Surface(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        errorMessage = null
                        kkbManualAmountError = null
                        val currentCentavos = AmountExpressionEvaluator.evaluateCentavos(expression) ?: 0L
                        val updated = currentCentavos + pesos * 100L
                        expression = formatCentavosForKeypad(updated)
                    },
                    interactionSource = billInteraction,
                    shape = MaterialTheme.shapes.small,
                    color = if (extended.isDark) extended.fill else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extended.divider),
                    modifier = keyModifier
                        .heightIn(min = 38.dp)
                        .tactilePress(
                            interactionSource = billInteraction,
                            pressedScale = 0.94f,
                            reducedMotion = reducedMotion,
                        ),
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (largeFont) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    QuickAddDenominations.forEach { (pesos, label) ->
                        renderDenominationKey(pesos, label, Modifier)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    QuickAddDenominations.forEach { (pesos, label) ->
                        renderDenominationKey(pesos, label, Modifier.weight(1f))
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                KeypadButton("1", Modifier.weight(1f).fillMaxHeight()) { appendKey("1") }
                KeypadButton("2", Modifier.weight(1f).fillMaxHeight()) { appendKey("2") }
                KeypadButton("3", Modifier.weight(1f).fillMaxHeight()) { appendKey("3") }
                val backspaceInteraction = remember { MutableInteractionSource() }
                val backspaceShape = MaterialTheme.shapes.small
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .heightIn(min = 48.dp)
                        .tactilePress(
                            interactionSource = backspaceInteraction,
                            pressedScale = 0.92f,
                            reducedMotion = reducedMotion,
                        )
                        .clip(backspaceShape)
                        .combinedClickable(
                            interactionSource = backspaceInteraction,
                            indication = ripple(color = MaterialTheme.colorScheme.onPrimaryContainer),
                            role = Role.Button,
                            onClickLabel = "Delete last digit",
                            onLongClickLabel = "Clear amount",
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                errorMessage = null
                                kkbManualAmountError = null
                                if (expression.isNotEmpty()) expression = expression.dropLast(1)
                            },
                            onLongClick = {
                                if (expression.isNotEmpty()) {
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    errorMessage = null
                                    kkbManualAmountError = null
                                    expression = ""
                                }
                            },
                        )
                        .semantics {
                            contentDescription = "Backspace"
                            customActions = listOf(
                                CustomAccessibilityAction("Clear amount") {
                                    if (expression.isNotEmpty()) {
                                        expression = ""
                                        errorMessage = null
                                        kkbManualAmountError = null
                                    }
                                    true
                                },
                            )
                        },
                    shape = backspaceShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Backspace,
                            contentDescription = null,
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                KeypadButton("4", Modifier.weight(1f).fillMaxHeight()) { appendKey("4") }
                KeypadButton("5", Modifier.weight(1f).fillMaxHeight()) { appendKey("5") }
                KeypadButton("6", Modifier.weight(1f).fillMaxHeight()) { appendKey("6") }
                KeypadButton("+", Modifier.weight(1f).fillMaxHeight(), isOperator = true, spokenLabel = "Plus") { appendKey("+") }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                KeypadButton("7", Modifier.weight(1f).fillMaxHeight()) { appendKey("7") }
                KeypadButton("8", Modifier.weight(1f).fillMaxHeight()) { appendKey("8") }
                KeypadButton("9", Modifier.weight(1f).fillMaxHeight()) { appendKey("9") }
                KeypadButton("-", Modifier.weight(1f).fillMaxHeight(), isOperator = true, spokenLabel = "Minus") { appendKey("-") }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                KeypadButton(".", Modifier.weight(1f).fillMaxHeight(), spokenLabel = "Decimal point") { appendKey(".") }
                KeypadButton("0", Modifier.weight(1f).fillMaxHeight()) { appendKey("0") }
                KeypadButton("00", Modifier.weight(1f).fillMaxHeight(), spokenLabel = "Double zero") { appendKey("00") }
                val saveBgColor by animateColorAsState(
                    targetValue = if (isExpense) MaterialTheme.colorScheme.primary else extended.positive,
                    animationSpec = if (reducedMotion) snap() else tween(200),
                    label = "quickAddSaveColor",
                )
                val saveFgColor by animateColorAsState(
                    targetValue = if (isExpense) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onTertiary,
                    animationSpec = if (reducedMotion) snap() else tween(200),
                    label = "quickAddSaveFgColor",
                )
                val saveInteraction = remember { MutableInteractionSource() }
                val useCompactSaveIcon = fontScale >= 1.4f
                Button(
                    interactionSource = saveInteraction,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = saveBgColor,
                        contentColor = saveFgColor,
                    ),
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                    onClick = {
                        if (isSaving) return@Button
                        val centavos = evaluatedCentavos
                        val walletId = selectedWalletId
                        val categoryId = selectedCategoryId
                        if (centavos == null || centavos <= 0L) {
                            errorMessage = "Enter an amount greater than ₱0.00."
                            return@Button
                        }
                        if (walletId == null) {
                            errorMessage = "Select a wallet first."
                            return@Button
                        }
                        if (categoryId == null) {
                            errorMessage = "Pick a category to save."
                            return@Button
                        }
                        val useKkb = isExpense && showKkbSplit && onSaveWithKkbSplit != null
                        if (useKkb && kkbPersonName.isBlank()) {
                            errorMessage = "Enter who owes you for the KKB split."
                            return@Button
                        }
                        val kkbShareCentavos = if (useKkb) {
                            when (val resolved = resolveKkbSplitShare(centavos, kkbSplitMode, kkbManualAmountInput)) {
                                is KkbSplitResolution.Valid -> resolved.shareCentavos
                                is KkbSplitResolution.Invalid -> {
                                    kkbManualAmountError = resolved.message
                                    return@Button
                                }
                                KkbSplitResolution.PendingTotal -> return@Button
                            }
                        } else {
                            null
                        }
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        val occurredAt = dateToOccurredAtMillis(
                            date = selectedDate,
                            today = today,
                        )
                        isSaving = true
                        val usedTemplateId = activeTemplateId
                        scope.launch {
                            val result = if (useKkb && kkbShareCentavos != null) {
                                onSaveWithKkbSplit!!.invoke(
                                    walletId,
                                    categoryId,
                                    centavos,
                                    note,
                                    occurredAt,
                                    kkbPersonName.trim(),
                                    kkbShareCentavos,
                                    kkbNote.trim(),
                                )
                            } else {
                                onSave(walletId, categoryId, centavos, note, occurredAt)
                            }
                            result
                                .onSuccess {
                                    if (usedTemplateId != null) {
                                        onTemplateUsed(usedTemplateId)
                                    }
                                    onDismiss()
                                }
                                .onFailure { err ->
                                    errorMessage = err.message ?: "Could not save entry."
                                    isSaving = false
                                }
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .heightIn(min = 48.dp)
                        .tactilePress(saveInteraction, pressedScale = 0.94f, reducedMotion = reducedMotion || isSaving)
                        .semantics {
                            if (isSaving) {
                                disabled()
                                contentDescription = "Saving"
                                stateDescription = "Saving"
                                liveRegion = LiveRegionMode.Polite
                            } else if (useCompactSaveIcon) {
                                contentDescription = "Save"
                            }
                        },
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = LocalContentColor.current,
                        )
                    } else if (useCompactSaveIcon) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                    } else {
                        Text(
                            text = "Save",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        }
        }
    }

    if (showReceiptOptionsDialog && receiptFileName != null) {
        val currentFile = receiptFileName
        val previewBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = currentFile) {
            value = withContext(Dispatchers.IO) {
                val file = ReceiptStorageManager.resolveFile(context, currentFile) ?: return@withContext null
                runCatching {
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.absolutePath, bounds)
                    val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
                    var sample = 1
                    while (maxDim / sample > 1200) {
                        sample *= 2
                    }
                    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                    BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
                }.getOrNull()
            }
        }
        AlertDialog(
            onDismissRequest = { showReceiptOptionsDialog = false },
            shape = MaterialTheme.shapes.large,
            title = { Text("Attached receipt", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    previewBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp,
                            contentDescription = "Attached receipt photo preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(MaterialTheme.shapes.medium),
                        )
                    } ?: Text(
                        text = "Receipt photo is attached to this entry.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(
                        onClick = {
                            showReceiptOptionsDialog = false
                            suppressNextAppLock()
                            runCatching {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text("Replace photo")
                    }
                    TextButton(
                        onClick = {
                            showReceiptOptionsDialog = false
                            receiptFileName = null
                            onPendingReceiptChanged(null)
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    ReceiptStorageManager.deleteReceipt(context, currentFile)
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Text("Remove receipt", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showReceiptOptionsDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Close")
                }
            },
        )
    }

    if (showDateDialog) {
        val initialMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        PitakaDatePickerDialog(
            initialSelectedMillis = initialMillis,
            maxEpochDay = today.toEpochDay(),
            onConfirmDate = { picked ->
                selectedEpochDay = picked.toEpochDay()
                showDateDialog = false
                showDatePickerRow = false
            },
            onDismiss = { showDateDialog = false },
        )
    }

    if (showSaveTemplateDialog) {
        val amountCentavos = (if (useTextLogging) parsedTextEntry?.amountCentavos else evaluatedCentavos) ?: 0L
        val categoryId = if (useTextLogging) parsedTextEntry?.categoryId ?: selectedCategoryId else selectedCategoryId
        val walletId = if (useTextLogging) parsedTextEntry?.walletId ?: selectedWalletId else selectedWalletId
        AlertDialog(
            onDismissRequest = {
                if (!isSavingTemplate) {
                    showSaveTemplateDialog = false
                    saveTemplateError = null
                }
            },
            shape = MaterialTheme.shapes.large,
            title = { Text("Save preset", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Fill this entry in one tap next time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = templateTitleInput,
                        onValueChange = {
                            templateTitleInput = it
                            saveTemplateError = null
                        },
                        label = { Text("Preset name") },
                        placeholder = { Text("e.g. Kape, Pamasahe") },
                        isError = saveTemplateError != null,
                        supportingText = saveTemplateError?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isSavingTemplate,
                    onClick = {
                        showSaveTemplateDialog = false
                        saveTemplateError = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isSavingTemplate && templateTitleInput.isNotBlank() && amountCentavos > 0L && categoryId != null,
                    onClick = {
                        if (isSavingTemplate) return@TextButton
                        val title = templateTitleInput.trim()
                        val catId = categoryId ?: return@TextButton
                        isSavingTemplate = true
                        saveTemplateError = null
                        scope.launch {
                            try {
                                onSaveTemplate(title, amountCentavos, walletId, catId, note)
                                    .onSuccess {
                                        showSaveTemplateDialog = false
                                        saveTemplateError = null
                                    }
                                    .onFailure { err ->
                                        saveTemplateError = err.message ?: "Could not save preset."
                                    }
                            } finally {
                                isSavingTemplate = false
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Save")
                }
            },
        )
    }

    if (showManageTemplatesDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!isDeletingTemplate) {
                    showManageTemplatesDialog = false
                    manageTemplatesError = null
                }
            },
            shape = MaterialTheme.shapes.large,
            title = { Text("Saved presets", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    manageTemplatesError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                    }
                    templates.forEach { tpl ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tpl.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = Money.formatPhp(tpl.amountCentavos),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(
                                enabled = !isDeletingTemplate,
                                onClick = {
                                    if (isDeletingTemplate) return@TextButton
                                    manageTemplatesError = null
                                    pendingDeleteTemplateId = tpl.id
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Remove", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isDeletingTemplate,
                    onClick = {
                        showManageTemplatesDialog = false
                        manageTemplatesError = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Done")
                }
            },
        )
    }

    val pendingDeleteTemplate = pendingDeleteTemplateId?.let { id ->
        templates.firstOrNull { it.id == id }
    }
    if (pendingDeleteTemplate != null) {
        AlertDialog(
            onDismissRequest = { if (!isDeletingTemplate) pendingDeleteTemplateId = null },
            shape = MaterialTheme.shapes.large,
            title = { Text("Remove preset?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    text = "\"${pendingDeleteTemplate.title}\" will be removed from your saved presets.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            dismissButton = {
                TextButton(
                    enabled = !isDeletingTemplate,
                    onClick = { pendingDeleteTemplateId = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isDeletingTemplate,
                    onClick = {
                        if (isDeletingTemplate) return@TextButton
                        val targetId = pendingDeleteTemplate.id
                        isDeletingTemplate = true
                        manageTemplatesError = null
                        scope.launch {
                            try {
                                onDeleteTemplate(targetId)
                                    .onSuccess {
                                        pendingDeleteTemplateId = null
                                        if (activeTemplateId == targetId) activeTemplateId = null
                                        if (templates.size <= 1) showManageTemplatesDialog = false
                                    }
                                    .onFailure { err ->
                                        pendingDeleteTemplateId = null
                                        manageTemplatesError = err.message ?: "Could not remove preset."
                                    }
                            } finally {
                                isDeletingTemplate = false
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }

    if (showCreateCategoryDialog && onCreateCategory != null) {
        AlertDialog(
            onDismissRequest = { if (!isCreatingCategory) showCreateCategoryDialog = false },
            shape = MaterialTheme.shapes.large,
            title = { Text(if (isExpense) "New expense category" else "New income category", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = newCategoryName,
                        onValueChange = {
                            newCategoryName = it
                            newCategoryError = null
                        },
                        label = { Text("Category name") },
                        placeholder = { Text(if (isExpense) "e.g. Pets, Gym, Laundry" else "e.g. Sideline, Dividend") },
                        isError = newCategoryError != null,
                        supportingText = newCategoryError?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val orderedIcons = remember(isExpense) {
                            if (isExpense) {
                                CATEGORY_ICON_OPTIONS
                            } else {
                                val incomeKeys = setOf("salary", "allowance", "gift", "save")
                                CATEGORY_ICON_OPTIONS.sortedBy { if (it.key in incomeKeys) 0 else 1 }
                            }
                        }
                        orderedIcons.forEach { opt ->
                            PitakaChip(
                                label = opt.label,
                                selected = newCategoryIconKey == opt.key,
                                leadingIcon = opt.icon,
                                onClick = { newCategoryIconKey = opt.key },
                                reducedMotion = reducedMotion,
                            )
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(
                    enabled = !isCreatingCategory,
                    onClick = { showCreateCategoryDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isCreatingCategory,
                    onClick = {
                        if (isCreatingCategory) return@TextButton
                        val cleaned = newCategoryName.trim()
                        if (cleaned.isEmpty()) {
                            newCategoryError = "Enter a category name."
                            return@TextButton
                        }
                        isCreatingCategory = true
                        scope.launch {
                            try {
                                onCreateCategory(cleaned, newCategoryIconKey)
                                    .onSuccess { createdId ->
                                        selectedCategoryId = createdId
                                        showCreateCategoryDialog = false
                                    }
                                    .onFailure { err ->
                                        newCategoryError = err.message ?: "Could not create category."
                                    }
                            } finally {
                                isCreatingCategory = false
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Create")
                }
            },
        )
    }
}

private fun formatCentavosForKeypad(centavos: Long): String {
    val pesos = centavos / 100L
    val rem = centavos % 100L
    return if (rem == 0L) pesos.toString() else "$pesos.${rem.toString().padStart(2, '0')}"
}

private fun formatCompactTemplateAmount(centavos: Long): String {
    val pesos = centavos / 100L
    val rem = centavos % 100L
    return if (rem == 0L) "₱$pesos" else Money.formatPhp(centavos)
}

@Composable
private fun QuickAddToolButton(
    label: String,
    icon: ImageVector,
    active: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    spokenLabel: String? = null,
    stateLabel: String? = null,
) {
    val extended = PitakaThemeDefaults.colors
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val containerColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
        active -> MaterialTheme.colorScheme.primaryContainer
        else -> extended.control
    }
    val contentColor = when {
        !enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        active -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    val borderColor = when {
        !enabled -> extended.divider.copy(alpha = 0.5f)
        active -> MaterialTheme.colorScheme.primary
        else -> extended.divider
    }

    Surface(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        enabled = enabled,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.small,
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .heightIn(min = 48.dp)
            .tactilePress(
                interactionSource = interactionSource,
                pressedScale = 0.95f,
                reducedMotion = reducedMotion || !enabled,
            )
            .semantics(mergeDescendants = true) {
                if (spokenLabel != null) contentDescription = spokenLabel
                if (stateLabel != null) stateDescription = stateLabel
            },
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (spokenLabel != null) Modifier.clearAndSetSemantics {} else Modifier,
            )
        }
    }
}

@Composable
private fun KeypadButton(
    label: String,
    modifier: Modifier = Modifier,
    isOperator: Boolean = false,
    spokenLabel: String? = null,
    onClick: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()
    val interactionSource = remember { MutableInteractionSource() }
    val containerColor = if (isOperator) {
        MaterialTheme.colorScheme.primaryContainer
    } else if (extended.isDark) {
        extended.control
    } else {
        MaterialTheme.colorScheme.surface
    }
    val contentColor = if (isOperator) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    val borderColor = if (isOperator) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else extended.divider

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier
            .heightIn(min = 48.dp)
            .tactilePress(
                interactionSource = interactionSource,
                pressedScale = 0.92f,
                reducedMotion = reducedMotion,
            )
            .then(
                if (spokenLabel != null) {
                    Modifier.semantics { contentDescription = spokenLabel }
                } else {
                    Modifier
                },
            ),
        shape = MaterialTheme.shapes.small,
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(vertical = 8.dp),
        ) {
            Text(
                text = label,
                style = PitakaAmountStyles.keypadKey,
                color = contentColor,
                maxLines = 1,
                modifier = if (spokenLabel != null) Modifier.clearAndSetSemantics {} else Modifier,
            )
        }
    }
}

@Composable
internal fun TransferEntryForm(
    wallets: List<WalletWithBalance>,
    defaultFromWalletId: String?,
    onDismiss: () -> Unit,
    onSaveTransfer: suspend (fromWalletId: String, toWalletId: String, amountCentavos: Long, feeCentavos: Long, note: String, occurredAtMillis: Long) -> Result<Unit>,
    onDraftChanged: (Boolean) -> Unit = {},
    onSavingChanged: (Boolean) -> Unit = {},
    todayEpochDay: Long = LocalDate.now().toEpochDay(),
) {
    if (wallets.size < 2) {
        LaunchedEffect(Unit) {
            onDraftChanged(false)
            onSavingChanged(false)
        }
        EmptyState(
            title = "Add another wallet to transfer",
            body = "You need at least two active wallets to move money between accounts. Add another wallet from Wallets first.",
            icon = Icons.Rounded.SwapVert,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
        )
        return
    }

    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()
    val haptics = LocalHapticFeedback.current
    val today = remember(todayEpochDay) { LocalDate.ofEpochDay(todayEpochDay) }
    var previousTodayEpochDay by rememberSaveable { mutableStateOf(todayEpochDay) }

    var fromWalletId by rememberSaveable { mutableStateOf(defaultFromWalletId ?: wallets.firstOrNull()?.wallet?.id) }
    var toWalletId by rememberSaveable {
        mutableStateOf(wallets.firstOrNull { it.wallet.id != fromWalletId }?.wallet?.id)
    }
    var amountInput by rememberSaveable { mutableStateOf("") }
    var feeInput by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var selectedEpochDay by rememberSaveable { mutableStateOf(todayEpochDay) }
    LaunchedEffect(todayEpochDay) {
        if (todayEpochDay != previousTodayEpochDay) {
            if (selectedEpochDay == previousTodayEpochDay) {
                selectedEpochDay = todayEpochDay
            }
            previousTodayEpochDay = todayEpochDay
        }
    }
    var showDateDialog by rememberSaveable { mutableStateOf(false) }
    var amountError by remember { mutableStateOf<String?>(null) }
    var feeError by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var showInsufficientWarning by rememberSaveable { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    LaunchedEffect(isSaving) {
        onSavingChanged(isSaving)
    }
    DisposableEffect(Unit) {
        onDispose { onSavingChanged(false) }
    }
    val selectedDate = LocalDate.ofEpochDay(selectedEpochDay)

    LaunchedEffect(wallets, defaultFromWalletId) {
        if (fromWalletId == null || wallets.none { it.wallet.id == fromWalletId }) {
            fromWalletId = defaultFromWalletId ?: wallets.firstOrNull()?.wallet?.id
        }
        if (toWalletId == null || toWalletId == fromWalletId || wallets.none { it.wallet.id == toWalletId }) {
            toWalletId = wallets.firstOrNull { it.wallet.id != fromWalletId }?.wallet?.id
        }
    }

    val fromWallet = wallets.firstOrNull { it.wallet.id == fromWalletId }
    val toWallet = wallets.firstOrNull { it.wallet.id == toWalletId }
    val targetWallets = remember(wallets, fromWalletId) {
        wallets.filter { it.wallet.id != fromWalletId }
    }
    val transferHasDraft = amountInput.isNotBlank() ||
        (feeInput.isNotBlank() && feeInput.trim() != "0") ||
        note.isNotBlank()
    LaunchedEffect(transferHasDraft) {
        onDraftChanged(transferHasDraft)
    }
    val parsedAmount = remember(amountInput) { Money.parsePesosToCentavos(amountInput) }
    val parsedFee = remember(feeInput) {
        if (feeInput.trim().isEmpty()) 0L else Money.parsePesosToCentavos(feeInput)
    }

    fun clearErrors() {
        amountError = null
        feeError = null
        errorMessage = null
        showInsufficientWarning = false
    }

    fun submit(ignoreLowBalanceWarning: Boolean) {
        val fromId = fromWalletId
        val toId = toWalletId
        if (fromId == null || toId == null) {
            errorMessage = "Choose both sending and receiving wallets."
            return
        }
        if (fromId == toId) {
            errorMessage = "Sending and receiving wallets must be different."
            return
        }
        val amount = parsedAmount
        if (amount == null || amount <= 0L) {
            amountError = "Enter a transfer amount greater than ₱0.00."
            return
        }
        val fee = parsedFee
        if (fee == null || fee < 0L) {
            feeError = "Enter a valid non-negative transfer fee."
            return
        }
        val totalOut = amount + fee
        if (!ignoreLowBalanceWarning && fromWallet != null && totalOut > fromWallet.balanceCentavos) {
            showInsufficientWarning = true
            return
        }

        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        isSaving = true
        val occurredAt = dateToOccurredAtMillis(
            date = selectedDate,
            today = today,
        )
        scope.launch {
            onSaveTransfer(fromId, toId, amount, fee, note, occurredAt)
                .onSuccess { onDismiss() }
                .onFailure { err ->
                    errorMessage = err.message ?: "Could not save transfer."
                    showInsufficientWarning = false
                    isSaving = false
                }
        }
    }

    var swapTurns by remember { mutableFloatStateOf(0f) }
    val animatedSwapDeg by animateFloatAsState(
        targetValue = swapTurns * 180f,
        animationSpec = if (reducedMotion) snap() else PitakaMotion.TactileSpring,
        label = "transferSwapRotation",
    )

    val transferAmountNow = parsedAmount?.takeIf { it > 0L }
    val transferFeeNow = (parsedFee ?: 0L).coerceAtLeast(0L)
    val totalOutNow = if (transferAmountNow != null) transferAmountNow + transferFeeNow else null
    val largeFont = LocalDensity.current.fontScale >= 1.35f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = extended.fill,
                border = BorderStroke(1.dp, extended.divider),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (largeFont) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (fromWallet != null) {
                                    ToneIcon(
                                        icon = walletKindIcon(fromWallet.wallet.kind),
                                        tone = extended.walletTone(fromWallet.wallet.kind),
                                        size = 32.dp,
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = "From wallet",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.semantics { heading() },
                                    )
                                    Text(
                                        text = fromWallet?.wallet?.name ?: "Choose wallet",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (fromWallet != null) {
                                Text(
                                    text = Money.formatPhp(fromWallet.balanceCentavos),
                                    style = PitakaAmountStyles.row,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (totalOutNow != null) {
                                    val postFrom = fromWallet.balanceCentavos - totalOutNow
                                    Text(
                                        text = "After ${Money.formatPhp(postFrom)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (postFrom < 0L) extended.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                if (fromWallet != null) {
                                    ToneIcon(
                                        icon = walletKindIcon(fromWallet.wallet.kind),
                                        tone = extended.walletTone(fromWallet.wallet.kind),
                                        size = 32.dp,
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = "From wallet",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.semantics { heading() },
                                    )
                                    Text(
                                        text = fromWallet?.wallet?.name ?: "Choose wallet",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (fromWallet != null) {
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(1.dp),
                                ) {
                                    Text(
                                        text = Money.formatPhp(fromWallet.balanceCentavos),
                                        style = PitakaAmountStyles.row,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (totalOutNow != null) {
                                        val postFrom = fromWallet.balanceCentavos - totalOutNow
                                        Text(
                                            text = "After ${Money.formatPhp(postFrom)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (postFrom < 0L) extended.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .testTag("transfer_from_wallets"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        wallets.forEach { item ->
                            PitakaChip(
                                label = "${item.wallet.name} (${Money.formatPhp(item.balanceCentavos)})",
                                selected = item.wallet.id == fromWalletId,
                                leadingIcon = walletKindIcon(item.wallet.kind),
                                onClick = {
                                    fromWalletId = item.wallet.id
                                    if (toWalletId == item.wallet.id) {
                                        toWalletId = wallets.firstOrNull { it.wallet.id != item.wallet.id }?.wallet?.id
                                    }
                                    clearErrors()
                                },
                                reducedMotion = reducedMotion,
                            )
                        }
                    }
                }
            }

            if (wallets.size >= 2) {
                val swapInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    PitakaDivider(modifier = Modifier.fillMaxWidth())
                    Surface(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val oldFrom = fromWalletId
                            fromWalletId = toWalletId
                            toWalletId = oldFrom
                            swapTurns += 1f
                            clearErrors()
                        },
                        interactionSource = swapInteraction,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .size(48.dp)
                            .tactilePress(
                                interactionSource = swapInteraction,
                                pressedScale = 0.92f,
                                reducedMotion = reducedMotion,
                            )
                            .semantics {
                                contentDescription = "Swap wallets"
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.SwapVert,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier
                                    .size(20.dp)
                                    .graphicsLayer { rotationZ = animatedSwapDeg },
                            )
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(10.dp))
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = extended.fill,
                border = BorderStroke(1.dp, extended.divider),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (largeFont) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (toWallet != null) {
                                    ToneIcon(
                                        icon = walletKindIcon(toWallet.wallet.kind),
                                        tone = extended.walletTone(toWallet.wallet.kind),
                                        size = 32.dp,
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = "To wallet",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.semantics { heading() },
                                    )
                                    Text(
                                        text = toWallet?.wallet?.name ?: "Choose destination",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (toWallet != null) {
                                Text(
                                    text = Money.formatPhp(toWallet.balanceCentavos),
                                    style = PitakaAmountStyles.row,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (transferAmountNow != null) {
                                    val postTo = toWallet.balanceCentavos + transferAmountNow
                                    Text(
                                        text = "After ${Money.formatPhp(postTo)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = extended.positive,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                if (toWallet != null) {
                                    ToneIcon(
                                        icon = walletKindIcon(toWallet.wallet.kind),
                                        tone = extended.walletTone(toWallet.wallet.kind),
                                        size = 32.dp,
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = "To wallet",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.semantics { heading() },
                                    )
                                    Text(
                                        text = toWallet?.wallet?.name ?: "Choose destination",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (toWallet != null) {
                                Column(
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(1.dp),
                                ) {
                                    Text(
                                        text = Money.formatPhp(toWallet.balanceCentavos),
                                        style = PitakaAmountStyles.row,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (transferAmountNow != null) {
                                        val postTo = toWallet.balanceCentavos + transferAmountNow
                                        Text(
                                            text = "After ${Money.formatPhp(postTo)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = extended.positive,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .testTag("transfer_to_wallets"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        targetWallets.forEach { item ->
                            PitakaChip(
                                label = item.wallet.name,
                                selected = item.wallet.id == toWalletId,
                                leadingIcon = walletKindIcon(item.wallet.kind),
                                onClick = {
                                    toWalletId = item.wallet.id
                                    clearErrors()
                                },
                                reducedMotion = reducedMotion,
                            )
                        }
                    }
                }
            }
        }

        OutlinedTextField(
            value = amountInput,
            onValueChange = {
                amountInput = it
                clearErrors()
            },
            label = { Text("Transfer amount") },
            prefix = { Text("₱ ") },
            isError = amountError != null,
            supportingText = amountError?.let { err -> { Text(err) } },
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Next,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TransferAmountPresets.forEach { (raw, lbl) ->
                PitakaChip(
                    label = lbl,
                    selected = amountInput.trim() == raw,
                    onClick = {
                        amountInput = raw
                        clearErrors()
                    },
                    reducedMotion = reducedMotion,
                )
            }
            if (fromWallet != null && fromWallet.balanceCentavos > 0L) {
                val safeFee = (parsedFee ?: 0L).coerceAtLeast(0L)
                val maxTransferable = (fromWallet.balanceCentavos - safeFee).coerceAtLeast(0L)
                if (maxTransferable > 0L) {
                    val allStr = formatCentavosForKeypad(maxTransferable)
                    PitakaChip(
                        label = "All (${Money.formatPhp(maxTransferable)})",
                        selected = amountInput.trim() == allStr,
                        onClick = {
                            amountInput = allStr
                            clearErrors()
                        },
                        reducedMotion = reducedMotion,
                    )
                }
            }
        }

        OutlinedTextField(
            value = feeInput,
            onValueChange = {
                feeInput = it
                clearErrors()
            },
            label = { Text("Fee (optional)") },
            placeholder = { Text("0") },
            prefix = { Text("₱ ") },
            isError = feeError != null,
            supportingText = feeError?.let { err -> { Text(err) } },
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Next,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TransferFeePresets.forEach { (value, label) ->
                val isSelected = if (value.isEmpty()) {
                    feeInput.trim().isEmpty() || feeInput.trim() == "0"
                } else {
                    feeInput.trim() == value
                }
                PitakaChip(
                    label = label,
                    selected = isSelected,
                    onClick = {
                        feeInput = value
                        clearErrors()
                    },
                    reducedMotion = reducedMotion,
                )
            }
        }

        Text(
            text = "Date",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() },
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val isCustomPastDate = selectedDate != today && selectedDate != today.minusDays(1)
            PitakaChip(
                label = "Today",
                selected = selectedDate == today,
                onClick = { selectedEpochDay = today.toEpochDay() },
                reducedMotion = reducedMotion,
            )
            PitakaChip(
                label = "Yesterday",
                selected = selectedDate == today.minusDays(1),
                onClick = { selectedEpochDay = today.minusDays(1).toEpochDay() },
                reducedMotion = reducedMotion,
            )
            PitakaChip(
                label = if (isCustomPastDate) formatTransactionDateChipLabel(selectedDate, today) else "Pick date",
                selected = isCustomPastDate,
                leadingIcon = Icons.Outlined.CalendarToday,
                onClick = { showDateDialog = true },
                reducedMotion = reducedMotion,
            )
        }

        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Note (optional)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
        )

        if (showInsufficientWarning && fromWallet != null && parsedAmount != null && parsedFee != null) {
            val totalOut = parsedAmount + parsedFee
            val shortfall = totalOut - fromWallet.balanceCentavos
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .background(extended.warningContainer)
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Low balance",
                    style = MaterialTheme.typography.titleSmall,
                    color = extended.warning,
                )
                Text(
                    text = "Total (${Money.formatPhp(totalOut)}) is ${Money.formatPhp(shortfall)} more than ${fromWallet.wallet.name}'s current balance (${Money.formatPhp(fromWallet.balanceCentavos)}).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                PrimaryButton(
                    text = "Save anyway",
                    isLoading = isSaving,
                    onClick = { submit(ignoreLowBalanceWarning = true) },
                )
                TextButton(
                    onClick = { showInsufficientWarning = false },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text(
                        text = "Edit amount",
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        if (errorMessage != null) {
            Text(
                text = errorMessage!!,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }

        if (!showInsufficientWarning) {
            PrimaryButton(
                text = "Save transfer",
                isLoading = isSaving,
                onClick = { submit(ignoreLowBalanceWarning = false) },
            )
        }
    }

    if (showDateDialog) {
        val initialMillis = selectedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        PitakaDatePickerDialog(
            initialSelectedMillis = initialMillis,
            maxEpochDay = today.toEpochDay(),
            onConfirmDate = { picked ->
                selectedEpochDay = picked.toEpochDay()
                showDateDialog = false
            },
            onDismiss = { showDateDialog = false },
        )
    }
}

private fun applyKeypadInput(current: String, key: String): String {
    if (key == "+" || key == "-") {
        if (current.isEmpty()) return current
        return if (current.endsWith('+') || current.endsWith('-')) {
            current.dropLast(1) + key
        } else if (current.length < MAX_KEYPAD_EXPRESSION_LENGTH) {
            current + key
        } else {
            current
        }
    }
    if (current.length >= MAX_KEYPAD_EXPRESSION_LENGTH) return current
    val currentSegment = current.substringAfterLast('+').substringAfterLast('-')
    if (key == ".") {
        if (currentSegment.contains('.')) return current
        return if (currentSegment.isEmpty()) "${current}0." else "$current."
    }
    if (currentSegment.contains('.')) {
        val decimals = currentSegment.substringAfter('.')
        val allowed = (2 - decimals.length).coerceAtLeast(0)
        if (allowed == 0) return current
        return (current + key.take(allowed)).take(MAX_KEYPAD_EXPRESSION_LENGTH)
    }
    if (currentSegment.isEmpty() && key == "00") {
        return "${current}0"
    }
    if (currentSegment == "0") {
        return if (key == "0" || key == "00") {
            current
        } else {
            current.dropLast(1) + key
        }
    }
    val remaining = (MAX_KEYPAD_EXPRESSION_LENGTH - current.length).coerceAtLeast(0)
    return current + key.take(remaining)
}
