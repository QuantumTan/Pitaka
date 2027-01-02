package com.pitaka.app.ui.challenge

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.pitaka.app.data.media.ChallengeProofStorageManager
import com.pitaka.app.data.media.ImportedChallengeProof
import com.pitaka.app.domain.calculator.ChallengeCalculator
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.ChallengeDepositStatus
import com.pitaka.app.domain.model.ChallengeJar
import com.pitaka.app.domain.model.ChallengeRule
import com.pitaka.app.domain.model.ChallengeSlip
import com.pitaka.app.domain.model.SavingsWalletBreakdown
import com.pitaka.app.domain.model.StarterPenaltyRule
import com.pitaka.app.domain.model.WalletWithBalance
import com.pitaka.app.ui.app.LocalSuppressNextAppLock
import com.pitaka.app.ui.components.PitakaChip
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaModalSheet
import com.pitaka.app.ui.components.PitakaSlidingSegmentBar
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.SecondaryButton
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val LocalChallengeDialogProperties = staticCompositionLocalOf { DialogProperties() }

/**
 * Optional test hook allowing Robolectric Compose UI tests to supply a proof photo
 * without launching Android system camera/photo picker intents.
 */
internal val LocalChallengeTestProofPicker = staticCompositionLocalOf<(suspend (Context) -> ImportedChallengeProof?)?>(
    defaultFactory = { null },
)

private val ProofDetailDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("MMM d, yyyy 'at' h:mm a", Locale.US)

private enum class LogOffenderOption { MINE, PARTNER }
private enum class DepositTimingOption { DEPOSIT_NOW, PENDING }
private enum class CreateJoinTab { CREATE, JOIN }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LogSlipSheet(
    jar: ChallengeJar,
    rules: List<ChallengeRule>,
    initialOffenderIsMine: Boolean,
    initialRuleId: String?,
    initialRuleTitle: String,
    initialAmountCentavos: Long,
    everydayWallets: List<WalletWithBalance>,
    savingsBreakdowns: List<SavingsWalletBreakdown>,
    defaultEverydayWalletId: String?,
    onDismiss: () -> Unit,
    onSave: suspend (
        ruleId: String?,
        ruleTitle: String,
        amountCentavos: Long,
        note: String,
        offenderIsMine: Boolean,
        proofFileName: String,
        proofSha256: String,
        depositNow: Boolean,
        fromWalletId: String?,
        toSavingsWalletId: String?,
        targetGoalId: String?,
        usePhysicalCashJar: Boolean,
    ) -> Result<Unit>,
) {
    val context = LocalContext.current
    val extended = PitakaThemeDefaults.colors
    val suppressNextAppLock = LocalSuppressNextAppLock.current
    val testProofPicker = LocalChallengeTestProofPicker.current
    val scope = rememberCoroutineScope()

    var offenderOption by rememberSaveable {
        mutableStateOf(if (initialOffenderIsMine) LogOffenderOption.MINE else LogOffenderOption.PARTNER)
    }
    var selectedRuleId by rememberSaveable { mutableStateOf(initialRuleId) }
    var ruleTitle by rememberSaveable { mutableStateOf(initialRuleTitle) }
    var amountText by rememberSaveable {
        mutableStateOf(formatPesoInput(initialAmountCentavos))
    }
    var noteText by rememberSaveable { mutableStateOf("") }
    var depositTiming by rememberSaveable { mutableStateOf(DepositTimingOption.DEPOSIT_NOW) }

    val canTransferWallets = everydayWallets.isNotEmpty() && savingsBreakdowns.isNotEmpty()
    var usePhysicalCashJar by rememberSaveable { mutableStateOf(!canTransferWallets) }
    var selectedFromWalletId by rememberSaveable {
        mutableStateOf(defaultEverydayWalletId ?: everydayWallets.firstOrNull()?.wallet?.id)
    }
    var selectedSavingsWalletId by rememberSaveable {
        mutableStateOf(
            jar.linkedSavingsWalletId
                ?.takeIf { id -> savingsBreakdowns.any { it.wallet.id == id } }
                ?: savingsBreakdowns.firstOrNull()?.wallet?.id,
        )
    }
    var selectedGoalId by rememberSaveable {
        mutableStateOf(
            jar.linkedSavingsGoalId?.takeIf { goalId ->
                savingsBreakdowns.firstOrNull { it.wallet.id == selectedSavingsWalletId }
                    ?.goals?.any { it.goal.id == goalId } == true
            },
        )
    }

    var proofFileName by rememberSaveable { mutableStateOf<String?>(null) }
    var proofSha256 by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }
    var isImportingPhoto by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var savedSuccessfully by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Clean up uncommitted proof photo if the sheet is dismissed without saving.
    DisposableEffect(Unit) {
        onDispose {
            if (!savedSuccessfully) {
                proofFileName?.let { file ->
                    ChallengeProofStorageManager.deleteProof(context, file)
                }
            }
            pendingCameraFilePath?.let { path ->
                runCatching { File(path).delete() }
            }
        }
    }

    fun applyImportedProof(imported: ImportedChallengeProof) {
        val old = proofFileName
        proofFileName = imported.fileName
        proofSha256 = imported.sha256Hex
        errorMessage = null
        if (old != null && old != imported.fileName) {
            scope.launch(Dispatchers.IO) {
                ChallengeProofStorageManager.deleteProof(context, old)
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isImportingPhoto = true
            val imported = withContext(Dispatchers.IO) {
                ChallengeProofStorageManager.importFromUri(context, uri)
            }
            isImportingPhoto = false
            if (imported != null) {
                applyImportedProof(imported)
            } else {
                errorMessage = "Could not process that photo. Try another image."
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success: Boolean ->
        val filePath = pendingCameraFilePath
        pendingCameraFilePath = null
        if (!success || filePath == null) {
            filePath?.let { runCatching { File(it).delete() } }
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            isImportingPhoto = true
            val captureFile = File(filePath)
            val imported = withContext(Dispatchers.IO) {
                val result = ChallengeProofStorageManager.importFromUri(
                    context = context,
                    uri = Uri.fromFile(captureFile),
                )
                runCatching { captureFile.delete() }
                result
            }
            isImportingPhoto = false
            if (imported != null) {
                applyImportedProof(imported)
            } else {
                errorMessage = "Could not process captured photo. Try again."
            }
        }
    }

    val previewBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = proofFileName) {
        value = withContext(Dispatchers.IO) {
            val file = ChallengeProofStorageManager.resolveFile(context, proofFileName) ?: return@withContext null
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
                var sample = 1
                while (maxDim / sample > 800) sample *= 2
                BitmapFactory.decodeFile(
                    file.absolutePath,
                    BitmapFactory.Options().apply { inSampleSize = sample },
                )?.asImageBitmap()
            }.getOrNull()
        }
    }

    PitakaModalSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (offenderOption == LogOffenderOption.MINE) "Log my slip" else "Call out ${jar.partnerDisplayName}",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Proof photo and note are required",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            PitakaSlidingSegmentBar(
                options = LogOffenderOption.entries,
                selectedOption = offenderOption,
                labelFor = { opt ->
                    when (opt) {
                        LogOffenderOption.MINE -> "My slip"
                        LogOffenderOption.PARTNER -> "Call out ${jar.partnerDisplayName}"
                    }
                },
                onSelect = { offenderOption = it },
            )

            if (rules.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rules.forEach { rule ->
                        PitakaChip(
                            label = "${rule.title} (${Money.formatPhp(rule.penaltyCentavos)})",
                            selected = selectedRuleId == rule.id,
                            onClick = {
                                selectedRuleId = rule.id
                                ruleTitle = rule.title
                                amountText = formatPesoInput(rule.penaltyCentavos)
                            },
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { next ->
                        if (next.length <= 10 && next.all { it.isDigit() || it == '.' }) {
                            amountText = next
                            errorMessage = null
                        }
                    },
                    label = { Text("Penalty (PHP)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.weight(0.42f),
                )
                OutlinedTextField(
                    value = ruleTitle,
                    onValueChange = { next ->
                        if (next.length <= 100) {
                            ruleTitle = next
                            if (selectedRuleId != null && rules.none { it.id == selectedRuleId && it.title == next }) {
                                selectedRuleId = null
                            }
                            errorMessage = null
                        }
                    },
                    label = { Text("Rule / reason") },
                    placeholder = { Text("e.g. Slept late") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.weight(0.58f),
                )
            }

            // Required Proof Photo
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Proof photo",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = when {
                            isImportingPhoto -> "Compressing..."
                            proofFileName != null -> "Attached"
                            else -> "Required"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            proofFileName != null -> extended.positive
                            else -> extended.negative
                        },
                    )
                }

                previewBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp,
                        contentDescription = "Selected proof photo preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp)
                            .clip(MaterialTheme.shapes.medium),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            if (testProofPicker != null) {
                                scope.launch {
                                    isImportingPhoto = true
                                    val imported = testProofPicker(context)
                                    isImportingPhoto = false
                                    if (imported != null) applyImportedProof(imported)
                                }
                            } else {
                                val target = ChallengeProofStorageManager.createCameraCaptureTarget(context)
                                if (target == null) {
                                    errorMessage = "Could not open camera on this device."
                                } else {
                                    pendingCameraFilePath = target.file.absolutePath
                                    suppressNextAppLock()
                                    runCatching { cameraLauncher.launch(target.uri) }.onFailure {
                                        pendingCameraFilePath = null
                                        runCatching { target.file.delete() }
                                        errorMessage = "Camera app unavailable. Try picking from gallery."
                                    }
                                }
                            }
                        },
                        enabled = !isImportingPhoto && !isSaving,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoCamera,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Take photo", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            if (testProofPicker != null) {
                                scope.launch {
                                    isImportingPhoto = true
                                    val imported = testProofPicker(context)
                                    isImportingPhoto = false
                                    if (imported != null) applyImportedProof(imported)
                                }
                            } else {
                                suppressNextAppLock()
                                runCatching {
                                    galleryLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                }.onFailure {
                                    errorMessage = "Photo picker unavailable on this device."
                                }
                            }
                        },
                        enabled = !isImportingPhoto && !isSaving,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Gallery", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            // Required Note
            OutlinedTextField(
                value = noteText,
                onValueChange = { next ->
                    if (next.length <= 500) {
                        noteText = next
                        errorMessage = null
                    }
                },
                label = { Text("Note / confession (required)") },
                placeholder = { Text("Explain what happened...") },
                minLines = 2,
                maxLines = 4,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            // Flexible Money Flow (only for own slips)
            if (offenderOption == LogOffenderOption.MINE) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = extended.overviewCard.footerSurface,
                    border = BorderStroke(1.dp, extended.divider),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Savings deposit",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        PitakaSlidingSegmentBar(
                            options = DepositTimingOption.entries,
                            selectedOption = depositTiming,
                            labelFor = { opt ->
                                when (opt) {
                                    DepositTimingOption.DEPOSIT_NOW -> "Deposit now"
                                    DepositTimingOption.PENDING -> "Pending deposit"
                                }
                            },
                            onSelect = { depositTiming = it },
                        )

                        if (depositTiming == DepositTimingOption.DEPOSIT_NOW) {
                            if (canTransferWallets) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Physical cash jar only (no wallet change)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Switch(
                                        checked = usePhysicalCashJar,
                                        onCheckedChange = { usePhysicalCashJar = it },
                                    )
                                }
                            } else {
                                Text(
                                    text = "No Savings wallet found. This will record as deposited in a physical cash jar.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            if (!usePhysicalCashJar && canTransferWallets) {
                                WalletTransferPickerSection(
                                    everydayWallets = everydayWallets,
                                    savingsBreakdowns = savingsBreakdowns,
                                    selectedFromWalletId = selectedFromWalletId,
                                    onSelectFromWallet = { selectedFromWalletId = it },
                                    selectedSavingsWalletId = selectedSavingsWalletId,
                                    onSelectSavingsWallet = { newId ->
                                        selectedSavingsWalletId = newId
                                        selectedGoalId = null
                                    },
                                    selectedGoalId = selectedGoalId,
                                    onSelectGoal = { selectedGoalId = it },
                                )
                            }
                        } else {
                            Text(
                                text = "Logs the penalty now without changing your wallet balances. Settle it into Alkansya later in 1 tap.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = extended.overviewCard.footerSurface,
                    border = BorderStroke(1.dp, extended.divider),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Calling out ${jar.partnerDisplayName} adds a pending penalty on their side. Your personal Pitaka wallet balances will not change.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }

            errorMessage?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            PrimaryButton(
                text = when {
                    offenderOption == LogOffenderOption.PARTNER -> "Log Call-Out"
                    depositTiming == DepositTimingOption.DEPOSIT_NOW -> "Save & Deposit to Jar"
                    else -> "Save as Pending Deposit"
                },
                isLoading = isSaving,
                enabled = !isImportingPhoto && !isSaving,
                onClick = {
                    val amountCentavos = parsePesosToCentavos(amountText)
                    if (amountCentavos == null || amountCentavos <= 0L) {
                        errorMessage = "Enter a valid penalty amount above 0."
                        return@PrimaryButton
                    }
                    if (ruleTitle.isBlank()) {
                        errorMessage = "Enter a rule or reason title."
                        return@PrimaryButton
                    }
                    val file = proofFileName
                    val sha = proofSha256
                    if (file.isNullOrBlank() || sha.isNullOrBlank()) {
                        errorMessage = "Attach a proof photo (Take photo or Gallery) before saving."
                        return@PrimaryButton
                    }
                    if (noteText.isBlank()) {
                        errorMessage = "Add a note explaining what happened."
                        return@PrimaryButton
                    }
                    scope.launch {
                        isSaving = true
                        errorMessage = null
                        val isMine = offenderOption == LogOffenderOption.MINE
                        val depositNow = isMine && depositTiming == DepositTimingOption.DEPOSIT_NOW
                        val result = onSave(
                            selectedRuleId,
                            ruleTitle.trim(),
                            amountCentavos,
                            noteText.trim(),
                            isMine,
                            file,
                            sha,
                            depositNow,
                            selectedFromWalletId,
                            selectedSavingsWalletId,
                            selectedGoalId,
                            usePhysicalCashJar || !canTransferWallets,
                        )
                        isSaving = false
                        if (result.isSuccess) {
                            savedSuccessfully = true
                            onDismiss()
                        } else {
                            errorMessage = result.exceptionOrNull()?.message ?: "Could not save slip."
                        }
                    }
                },
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettleDepositSheet(
    jar: ChallengeJar,
    slipsToSettle: List<ChallengeSlip>,
    everydayWallets: List<WalletWithBalance>,
    savingsBreakdowns: List<SavingsWalletBreakdown>,
    defaultEverydayWalletId: String?,
    onDismiss: () -> Unit,
    onConfirmSettle: suspend (
        fromWalletId: String?,
        toSavingsWalletId: String?,
        targetGoalId: String?,
        usePhysicalCashJar: Boolean,
    ) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    val totalCentavos = remember(slipsToSettle) { slipsToSettle.sumOf { it.amountCentavos } }
    val canTransferWallets = everydayWallets.isNotEmpty() && savingsBreakdowns.isNotEmpty()
    var usePhysicalCashJar by rememberSaveable { mutableStateOf(!canTransferWallets) }
    var selectedFromWalletId by rememberSaveable {
        mutableStateOf(defaultEverydayWalletId ?: everydayWallets.firstOrNull()?.wallet?.id)
    }
    var selectedSavingsWalletId by rememberSaveable {
        mutableStateOf(
            jar.linkedSavingsWalletId
                ?.takeIf { id -> savingsBreakdowns.any { it.wallet.id == id } }
                ?: savingsBreakdowns.firstOrNull()?.wallet?.id,
        )
    }
    var selectedGoalId by rememberSaveable {
        mutableStateOf(
            jar.linkedSavingsGoalId?.takeIf { goalId ->
                savingsBreakdowns.firstOrNull { it.wallet.id == selectedSavingsWalletId }
                    ?.goals?.any { it.goal.id == goalId } == true
            },
        )
    }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    PitakaModalSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Deposit to Alkansya",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Settling ${slipsToSettle.size} pending slip${if (slipsToSettle.size == 1) "" else "s"} totaling ${Money.formatPhp(totalCentavos)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (canTransferWallets) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Mark settled in physical cash jar (no wallet change)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = usePhysicalCashJar,
                        onCheckedChange = { usePhysicalCashJar = it },
                    )
                }
            }

            if (!usePhysicalCashJar && canTransferWallets) {
                WalletTransferPickerSection(
                    everydayWallets = everydayWallets,
                    savingsBreakdowns = savingsBreakdowns,
                    selectedFromWalletId = selectedFromWalletId,
                    onSelectFromWallet = { selectedFromWalletId = it },
                    selectedSavingsWalletId = selectedSavingsWalletId,
                    onSelectSavingsWallet = { newId ->
                        selectedSavingsWalletId = newId
                        selectedGoalId = null
                    },
                    selectedGoalId = selectedGoalId,
                    onSelectGoal = { selectedGoalId = it },
                )
            }

            errorMessage?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            PrimaryButton(
                text = "Deposit ${Money.formatPhp(totalCentavos)}",
                isLoading = isSaving,
                enabled = !isSaving,
                onClick = {
                    scope.launch {
                        isSaving = true
                        errorMessage = null
                        val result = onConfirmSettle(
                            selectedFromWalletId,
                            selectedSavingsWalletId,
                            selectedGoalId,
                            usePhysicalCashJar || !canTransferWallets,
                        )
                        isSaving = false
                        if (result.isSuccess) {
                            onDismiss()
                        } else {
                            errorMessage = result.exceptionOrNull()?.message ?: "Could not deposit right now."
                        }
                    }
                },
            )
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun WalletTransferPickerSection(
    everydayWallets: List<WalletWithBalance>,
    savingsBreakdowns: List<SavingsWalletBreakdown>,
    selectedFromWalletId: String?,
    onSelectFromWallet: (String) -> Unit,
    selectedSavingsWalletId: String?,
    onSelectSavingsWallet: (String) -> Unit,
    selectedGoalId: String?,
    onSelectGoal: (String?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "From wallet",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            everydayWallets.forEach { w ->
                PitakaChip(
                    label = "${w.wallet.name} (${Money.formatPhp(w.balanceCentavos)})",
                    selected = w.wallet.id == selectedFromWalletId,
                    onClick = { onSelectFromWallet(w.wallet.id) },
                )
            }
        }

        Text(
            text = "To Alkansya wallet",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            savingsBreakdowns.forEach { b ->
                PitakaChip(
                    label = b.wallet.name,
                    selected = b.wallet.id == selectedSavingsWalletId,
                    onClick = { onSelectSavingsWallet(b.wallet.id) },
                )
            }
        }

        val goals = savingsBreakdowns.firstOrNull { it.wallet.id == selectedSavingsWalletId }?.goals.orEmpty()
        if (goals.isNotEmpty()) {
            Text(
                text = "Alkansya goal (optional)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PitakaChip(
                    label = "Unallocated",
                    selected = selectedGoalId == null,
                    onClick = { onSelectGoal(null) },
                )
                goals.forEach { g ->
                    PitakaChip(
                        label = g.goal.name,
                        selected = g.goal.id == selectedGoalId,
                        onClick = { onSelectGoal(g.goal.id) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun ProofViewerDialog(
    slip: ChallengeSlip,
    jar: ChallengeJar,
    onDismiss: () -> Unit,
    onRetryDownload: () -> Unit,
    onSettleNow: () -> Unit,
    onDelete: suspend (alsoDeleteLinkedTransfer: Boolean) -> Result<Unit>,
) {
    val context = LocalContext.current
    val extended = PitakaThemeDefaults.colors
    val scope = rememberCoroutineScope()
    val dialogProps = LocalChallengeDialogProperties.current

    var showDeleteConfirm by remember { mutableStateOf(false) }
    var alsoDeleteTransfer by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }

    val fullBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = slip.proofFileName) {
        value = withContext(Dispatchers.IO) {
            val file = ChallengeProofStorageManager.resolveFile(context, slip.proofFileName) ?: return@withContext null
            runCatching {
                BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
            }.getOrNull()
        }
    }

    val isMine = slip.isMine(jar)
    val offenderName = if (isMine) jar.selfDisplayName else jar.partnerDisplayName
    val callerName = if (slip.loggedByMe(jar)) jar.selfDisplayName else jar.partnerDisplayName
    val formattedDate = remember(slip.occurredAtMillis) {
        Instant.ofEpochMilli(slip.occurredAtMillis)
            .atZone(ZoneId.systemDefault())
            .format(ProofDetailDateFormatter)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = dialogProps,
        shape = MaterialTheme.shapes.large,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(slip.ruleTitle, style = MaterialTheme.typography.titleLarge)
                Text(
                    text = if (slip.isCallOut) {
                        "$offenderName (called out by $callerName), $formattedDate"
                    } else {
                        "$offenderName, $formattedDate"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (fullBitmap != null) {
                    Image(
                        bitmap = fullBitmap!!,
                        contentDescription = "Full proof photo for ${slip.ruleTitle}",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium),
                    )
                } else {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = extended.control,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoCamera,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "Proof photo is downloading or offline.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(onClick = onRetryDownload) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Retry download")
                            }
                        }
                    }
                }

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = extended.overviewCard.footerSurface,
                    border = BorderStroke(1.dp, extended.divider),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = slip.note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = Money.formatPhp(slip.amountCentavos),
                        style = PitakaAmountStyles.section,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val deposited = slip.depositStatus == ChallengeDepositStatus.DEPOSITED
                    Text(
                        text = if (deposited) "Deposited" else "Pending deposit",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (deposited) extended.positive else extended.warning,
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.extraSmall)
                            .background(if (deposited) extended.positiveContainer else extended.warningContainer)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }

                if (showDeleteConfirm) {
                    PitakaDivider()
                    Text(
                        text = "Remove this slip from the challenge jar?",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    if (slip.linkedTransferGroupId != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = alsoDeleteTransfer,
                                onCheckedChange = { alsoDeleteTransfer = it },
                            )
                            Text(
                                text = "Also reverse the linked Alkansya wallet transfer",
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = { showDeleteConfirm = false }) {
                            Text("Cancel")
                        }
                        TextButton(
                            enabled = !isDeleting,
                            onClick = {
                                scope.launch {
                                    isDeleting = true
                                    onDelete(alsoDeleteTransfer)
                                    isDeleting = false
                                }
                            },
                        ) {
                            Text("Remove", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        },
        dismissButton = {
            if (!showDeleteConfirm) {
                TextButton(onClick = { showDeleteConfirm = true }) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (isMine && slip.depositStatus == ChallengeDepositStatus.PENDING) {
                    TextButton(onClick = onSettleNow) {
                        Text("Deposit now")
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Close")
                }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CreateOrJoinChallengeSheet(
    startOnJoinTab: Boolean,
    defaultSelfName: String,
    isSignedIn: Boolean,
    savingsBreakdowns: List<SavingsWalletBreakdown>,
    onOpenAuth: () -> Unit,
    onDismiss: () -> Unit,
    onCreate: suspend (
        title: String,
        purposeNote: String,
        targetCentavos: Long?,
        selfDisplayName: String,
        partnerDisplayName: String,
        linkedSavingsWalletId: String?,
        linkedSavingsGoalId: String?,
        starterRules: List<StarterPenaltyRule>,
        shareOnline: Boolean,
    ) -> Result<String>,
    onJoin: suspend (rawCode: String, displayName: String) -> Result<String>,
) {
    val scope = rememberCoroutineScope()
    var activeTab by rememberSaveable {
        mutableStateOf(if (startOnJoinTab) CreateJoinTab.JOIN else CreateJoinTab.CREATE)
    }

    var title by rememberSaveable { mutableStateOf("Bad-for-Good Jar") }
    var purpose by rememberSaveable { mutableStateOf("") }
    var targetText by rememberSaveable { mutableStateOf("") }
    var selfName by rememberSaveable { mutableStateOf(defaultSelfName.ifBlank { "You" }) }
    var partnerName by rememberSaveable { mutableStateOf("") }
    var selectedWalletId by rememberSaveable { mutableStateOf(savingsBreakdowns.firstOrNull()?.wallet?.id) }
    var selectedGoalId by rememberSaveable { mutableStateOf<String?>(null) }
    var shareOnline by rememberSaveable { mutableStateOf(isSignedIn) }

    var inviteCodeText by rememberSaveable { mutableStateOf("") }
    var isBusy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    PitakaModalSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Challenge Jar",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            PitakaSlidingSegmentBar(
                options = CreateJoinTab.entries,
                selectedOption = activeTab,
                labelFor = { tab ->
                    when (tab) {
                        CreateJoinTab.CREATE -> "Create jar"
                        CreateJoinTab.JOIN -> "Join with code"
                    }
                },
                onSelect = {
                    activeTab = it
                    errorMessage = null
                },
            )

            if (activeTab == CreateJoinTab.CREATE) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 100) title = it; errorMessage = null },
                    label = { Text("Challenge name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = purpose,
                    onValueChange = { if (it.length <= 240) purpose = it },
                    label = { Text("Saving for good (optional)") },
                    placeholder = { Text("e.g. Animal shelter donation or coffee fund") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = selfName,
                        onValueChange = { if (it.length <= 80) selfName = it },
                        label = { Text("Your name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = partnerName,
                        onValueChange = { if (it.length <= 80) partnerName = it },
                        label = { Text("Best friend") },
                        placeholder = { Text("Friend's name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { next ->
                        if (next.length <= 10 && next.all { it.isDigit() || it == '.' }) {
                            targetText = next
                        }
                    },
                    label = { Text("Goal target in PHP (optional)") },
                    placeholder = { Text("e.g. 1000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )

                if (savingsBreakdowns.isNotEmpty()) {
                    Text(
                        text = "Linked Alkansya wallet",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        savingsBreakdowns.forEach { b ->
                            PitakaChip(
                                label = b.wallet.name,
                                selected = b.wallet.id == selectedWalletId,
                                onClick = {
                                    selectedWalletId = b.wallet.id
                                    selectedGoalId = null
                                },
                            )
                        }
                    }
                    val goals = savingsBreakdowns.firstOrNull { it.wallet.id == selectedWalletId }?.goals.orEmpty()
                    if (goals.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PitakaChip(
                                label = "No specific goal",
                                selected = selectedGoalId == null,
                                onClick = { selectedGoalId = null },
                            )
                            goals.forEach { g ->
                                PitakaChip(
                                    label = g.goal.name,
                                    selected = g.goal.id == selectedGoalId,
                                    onClick = { selectedGoalId = g.goal.id },
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Generate live invite code",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (isSignedIn) {
                                "Syncs with your best friend across two phones (offline-first)."
                            } else {
                                "You can start offline now and sign in anytime to share."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = shareOnline && isSignedIn,
                        enabled = isSignedIn,
                        onCheckedChange = { shareOnline = it },
                    )
                }

                errorMessage?.let { err ->
                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                PrimaryButton(
                    text = "Create Challenge Jar",
                    isLoading = isBusy,
                    enabled = !isBusy,
                    onClick = {
                        if (title.isBlank()) {
                            errorMessage = "Enter a challenge name."
                            return@PrimaryButton
                        }
                        val targetCentavos = if (targetText.isBlank()) null else parsePesosToCentavos(targetText)
                        if (targetText.isNotBlank() && (targetCentavos == null || targetCentavos <= 0L)) {
                            errorMessage = "Enter a valid target amount above 0."
                            return@PrimaryButton
                        }
                        scope.launch {
                            isBusy = true
                            errorMessage = null
                            val result = onCreate(
                                title.trim(),
                                purpose.trim(),
                                targetCentavos,
                                selfName.trim().ifBlank { "You" },
                                partnerName.trim().ifBlank { "Best Friend" },
                                selectedWalletId,
                                selectedGoalId,
                                ChallengeCalculator.DEFAULT_STARTER_RULES,
                                shareOnline && isSignedIn,
                            )
                            isBusy = false
                            if (result.isSuccess) {
                                onDismiss()
                            } else {
                                errorMessage = result.exceptionOrNull()?.message ?: "Could not create challenge."
                            }
                        }
                    },
                )
            } else {
                if (!isSignedIn) {
                    Text(
                        text = "Sign in to your Pitaka account first so we can sync this shared challenge jar between you and your best friend.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    PrimaryButton(
                        text = "Sign in to Join",
                        onClick = onOpenAuth,
                    )
                } else {
                    OutlinedTextField(
                        value = inviteCodeText,
                        onValueChange = { next ->
                            if (next.length <= 10) {
                                inviteCodeText = next.uppercase(Locale.US)
                                errorMessage = null
                            }
                        },
                        label = { Text("6-character invite code") },
                        placeholder = { Text("e.g. A7K2P9") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Next,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = selfName,
                        onValueChange = { if (it.length <= 80) selfName = it },
                        label = { Text("Your display name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    errorMessage?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    PrimaryButton(
                        text = "Join Challenge Jar",
                        isLoading = isBusy,
                        enabled = !isBusy,
                        onClick = {
                            if (!ChallengeCalculator.isValidInviteCode(inviteCodeText)) {
                                errorMessage = "Enter a valid 6-character invite code."
                                return@PrimaryButton
                            }
                            scope.launch {
                                isBusy = true
                                errorMessage = null
                                val result = onJoin(inviteCodeText, selfName.trim().ifBlank { "You" })
                                isBusy = false
                                if (result.isSuccess) {
                                    onDismiss()
                                } else {
                                    errorMessage = result.exceptionOrNull()?.message ?: "Could not join challenge."
                                }
                            }
                        },
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ManageRulesSheet(
    rules: List<ChallengeRule>,
    onDismiss: () -> Unit,
    onSaveRule: suspend (ruleId: String?, title: String, penaltyCentavos: Long) -> Result<Unit>,
    onDeleteRule: suspend (ruleId: String) -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    var editingRuleId by rememberSaveable { mutableStateOf<String?>(null) }
    var ruleTitle by rememberSaveable { mutableStateOf("") }
    var penaltyText by rememberSaveable { mutableStateOf("50") }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    PitakaModalSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Penalty rulebook",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = ruleTitle,
                    onValueChange = { if (it.length <= 80) ruleTitle = it; errorMessage = null },
                    label = { Text(if (editingRuleId == null) "New rule" else "Edit rule") },
                    placeholder = { Text("e.g. Cursed") },
                    singleLine = true,
                    modifier = Modifier.weight(0.62f),
                )
                OutlinedTextField(
                    value = penaltyText,
                    onValueChange = { next ->
                        if (next.length <= 8 && next.all { it.isDigit() || it == '.' }) {
                            penaltyText = next
                            errorMessage = null
                        }
                    },
                    label = { Text("PHP") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(0.38f),
                )
            }

            errorMessage?.let { err ->
                Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (editingRuleId != null) {
                    SecondaryButton(
                        text = "Cancel edit",
                        onClick = {
                            editingRuleId = null
                            ruleTitle = ""
                            penaltyText = "50"
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                PrimaryButton(
                    text = if (editingRuleId == null) "Add Rule" else "Update Rule",
                    isLoading = isSaving,
                    enabled = !isSaving,
                    onClick = {
                        val centavos = parsePesosToCentavos(penaltyText)
                        if (ruleTitle.isBlank()) {
                            errorMessage = "Enter a rule name."
                            return@PrimaryButton
                        }
                        if (centavos == null || centavos <= 0L) {
                            errorMessage = "Enter a penalty above 0."
                            return@PrimaryButton
                        }
                        scope.launch {
                            isSaving = true
                            val result = onSaveRule(editingRuleId, ruleTitle.trim(), centavos)
                            isSaving = false
                            if (result.isSuccess) {
                                editingRuleId = null
                                ruleTitle = ""
                                penaltyText = "50"
                            } else {
                                errorMessage = result.exceptionOrNull()?.message ?: "Could not save rule."
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            if (rules.isNotEmpty()) {
                PitakaDivider()
                rules.forEach { rule ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(rule.title, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = Money.formatPhp(rule.penaltyCentavos),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        TextButton(
                            onClick = {
                                editingRuleId = rule.id
                                ruleTitle = rule.title
                                penaltyText = formatPesoInput(rule.penaltyCentavos)
                            },
                        ) {
                            Text("Edit")
                        }
                        IconButton(
                            onClick = {
                                scope.launch { onDeleteRule(rule.id) }
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete ${rule.title}",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChallengeSettingsSheet(
    jar: ChallengeJar,
    isSignedIn: Boolean,
    savingsBreakdowns: List<SavingsWalletBreakdown>,
    onDismiss: () -> Unit,
    onSave: suspend (
        title: String,
        purposeNote: String,
        targetCentavos: Long?,
        selfDisplayName: String,
        partnerDisplayName: String,
        linkedSavingsWalletId: String?,
        linkedSavingsGoalId: String?,
    ) -> Result<Unit>,
    onEnableSharing: suspend () -> Result<String>,
    onCopyCode: (String) -> Unit,
    onOpenAuth: () -> Unit,
    onCreateAnother: () -> Unit,
    onJoinAnother: () -> Unit,
    onArchive: suspend () -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    var title by rememberSaveable(jar.id) { mutableStateOf(jar.title) }
    var purpose by rememberSaveable(jar.id) { mutableStateOf(jar.purposeNote) }
    var targetText by rememberSaveable(jar.id) {
        mutableStateOf(jar.targetCentavos?.let { formatPesoInput(it) }.orEmpty())
    }
    var selfName by rememberSaveable(jar.id) { mutableStateOf(jar.selfDisplayName) }
    var partnerName by rememberSaveable(jar.id) { mutableStateOf(jar.partnerDisplayName) }
    var selectedWalletId by rememberSaveable(jar.id) { mutableStateOf(jar.linkedSavingsWalletId) }
    var selectedGoalId by rememberSaveable(jar.id) { mutableStateOf(jar.linkedSavingsGoalId) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    PitakaModalSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Challenge settings", style = MaterialTheme.typography.titleLarge)

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 100) title = it; errorMessage = null },
                label = { Text("Challenge name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = purpose,
                onValueChange = { if (it.length <= 240) purpose = it },
                label = { Text("Saving for good") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = selfName,
                    onValueChange = { if (it.length <= 80) selfName = it },
                    label = { Text("Your name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = partnerName,
                    onValueChange = { if (it.length <= 80) partnerName = it },
                    label = { Text("Best friend") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            OutlinedTextField(
                value = targetText,
                onValueChange = { next ->
                    if (next.length <= 10 && next.all { it.isDigit() || it == '.' }) {
                        targetText = next
                    }
                },
                label = { Text("Goal target in PHP (optional)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )

            if (savingsBreakdowns.isNotEmpty()) {
                Text(
                    text = "Linked Alkansya wallet",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    savingsBreakdowns.forEach { b ->
                        PitakaChip(
                            label = b.wallet.name,
                            selected = b.wallet.id == selectedWalletId,
                            onClick = {
                                selectedWalletId = b.wallet.id
                                selectedGoalId = null
                            },
                        )
                    }
                }
            }

            errorMessage?.let { err ->
                Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            PrimaryButton(
                text = "Save changes",
                isLoading = isSaving,
                enabled = !isSaving,
                onClick = {
                    val targetCentavos = if (targetText.isBlank()) null else parsePesosToCentavos(targetText)
                    if (title.isBlank()) {
                        errorMessage = "Challenge name is required."
                        return@PrimaryButton
                    }
                    if (targetText.isNotBlank() && (targetCentavos == null || targetCentavos <= 0L)) {
                        errorMessage = "Enter a valid target above 0."
                        return@PrimaryButton
                    }
                    scope.launch {
                        isSaving = true
                        val result = onSave(
                            title.trim(),
                            purpose.trim(),
                            targetCentavos,
                            selfName.trim().ifBlank { "You" },
                            partnerName.trim().ifBlank { "Best Friend" },
                            selectedWalletId,
                            selectedGoalId,
                        )
                        isSaving = false
                        if (result.isSuccess) onDismiss()
                        else errorMessage = result.exceptionOrNull()?.message ?: "Could not save changes."
                    }
                },
            )

            PitakaDivider()

            val code = jar.inviteCode
            if (jar.isShared && !code.isNullOrBlank()) {
                SecondaryButton(
                    text = "Share invite code ($code)",
                    onClick = { onCopyCode(code) },
                )
            } else {
                SecondaryButton(
                    text = if (isSignedIn) "Share jar with best friend" else "Sign in to share jar",
                    onClick = {
                        if (!isSignedIn) {
                            onOpenAuth()
                        } else {
                            scope.launch {
                                onEnableSharing().onSuccess { generated ->
                                    onCopyCode(generated)
                                }.onFailure { err ->
                                    errorMessage = err.message ?: "Could not share jar."
                                }
                            }
                        }
                    },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(
                    onClick = onCreateAnother,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("New jar")
                }
                TextButton(
                    onClick = onJoinAnother,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Join another")
                }
            }

            TextButton(
                onClick = {
                    scope.launch {
                        val res = onArchive()
                        if (res.isSuccess) onDismiss()
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Archive this challenge jar", color = MaterialTheme.colorScheme.error)
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

private fun parsePesosToCentavos(raw: String): Long? {
    val cleaned = raw.trim()
    if (cleaned.isEmpty()) return null
    val value = cleaned.toBigDecimalOrNull() ?: return null
    if (value <= java.math.BigDecimal.ZERO) return null
    return runCatching {
        value.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).longValueExact()
    }.getOrNull()
}

private fun formatPesoInput(centavos: Long): String {
    return if (centavos % 100L == 0L) {
        (centavos / 100L).toString()
    } else {
        String.format(Locale.US, "%.2f", centavos / 100.0)
    }
}
