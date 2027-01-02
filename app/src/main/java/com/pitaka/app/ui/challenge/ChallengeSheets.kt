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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.pitaka.app.data.media.ChallengeProofStorageManager
import com.pitaka.app.data.media.ImportedChallengeProof
import com.pitaka.app.data.sync.ChallengeSyncStateSummary
import com.pitaka.app.data.sync.ChallengeSyncStatus
import com.pitaka.app.domain.calculator.ChallengeCalculator
import com.pitaka.app.domain.calculator.Money
import com.pitaka.app.domain.model.ChallengeDepositStatus
import com.pitaka.app.domain.model.ChallengeDetail
import com.pitaka.app.domain.model.ChallengeFilter
import com.pitaka.app.domain.model.ChallengeJar
import com.pitaka.app.domain.model.ChallengeRule
import com.pitaka.app.domain.model.ChallengeSlip
import com.pitaka.app.domain.model.ChallengeSyncState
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
import com.pitaka.app.ui.components.clearFocusOnDone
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
    initialAmountCentavos: Long?,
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
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    val suppressNextAppLock = LocalSuppressNextAppLock.current
    val testProofPicker = LocalChallengeTestProofPicker.current
    val scope = rememberCoroutineScope()

    var offenderOption by rememberSaveable {
        mutableStateOf(if (initialOffenderIsMine) LogOffenderOption.MINE else LogOffenderOption.PARTNER)
    }
    var selectedRuleId by rememberSaveable { mutableStateOf(initialRuleId) }
    var ruleTitle by rememberSaveable { mutableStateOf(initialRuleTitle) }
    var amountText by rememberSaveable {
        mutableStateOf(initialAmountCentavos?.let { formatPesoInput(it) }.orEmpty())
    }
    var noteText by rememberSaveable { mutableStateOf("") }
    var depositTiming by rememberSaveable { mutableStateOf(DepositTimingOption.DEPOSIT_NOW) }

    val canTransferWallets = everydayWallets.isNotEmpty() && savingsBreakdowns.isNotEmpty()
    var hasUserToggledCashJar by rememberSaveable { mutableStateOf(false) }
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

    LaunchedEffect(canTransferWallets) {
        if (!hasUserToggledCashJar) {
            usePhysicalCashJar = !canTransferWallets
        }
    }

    LaunchedEffect(everydayWallets, savingsBreakdowns) {
        if (selectedFromWalletId == null || everydayWallets.none { it.wallet.id == selectedFromWalletId }) {
            selectedFromWalletId = defaultEverydayWalletId ?: everydayWallets.firstOrNull()?.wallet?.id
        }
        if (selectedSavingsWalletId == null || savingsBreakdowns.none { it.wallet.id == selectedSavingsWalletId }) {
            selectedSavingsWalletId = jar.linkedSavingsWalletId
                ?.takeIf { id -> savingsBreakdowns.any { it.wallet.id == id } }
                ?: savingsBreakdowns.firstOrNull()?.wallet?.id
        }
        val activeGoals = savingsBreakdowns.firstOrNull { it.wallet.id == selectedSavingsWalletId }?.goals.orEmpty()
        if (selectedGoalId != null && activeGoals.none { it.goal.id == selectedGoalId }) {
            selectedGoalId = jar.linkedSavingsGoalId?.takeIf { gid -> activeGoals.any { it.goal.id == gid } }
        }
    }

    var proofFileName by rememberSaveable { mutableStateOf<String?>(null) }
    var proofSha256 by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingCameraFilePath by rememberSaveable { mutableStateOf<String?>(null) }
    var isImportingPhoto by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var savedSuccessfully by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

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
                val result = ChallengeProofStorageManager.importFromFile(
                    context = context,
                    file = captureFile,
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

            val partnerShortName = remember(jar.partnerDisplayName) {
                challengeShortFirstName(jar.partnerDisplayName)
            }
            PitakaSlidingSegmentBar(
                options = LogOffenderOption.entries,
                selectedOption = offenderOption,
                labelFor = { opt ->
                    when (opt) {
                        LogOffenderOption.MINE -> "My slip"
                        LogOffenderOption.PARTNER -> "Call out $partnerShortName"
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
                                errorMessage = null
                            },
                        )
                    }
                }
            }

            val amountField: @Composable (Modifier) -> Unit = { fieldModifier ->
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { next ->
                        if (next.length <= 10 && next.all { it.isDigit() || it == '.' }) {
                            amountText = next
                            errorMessage = null
                        }
                    },
                    label = { Text("Amount (₱)") },
                    placeholder = { Text("0") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = fieldModifier,
                )
            }
            val reasonField: @Composable (Modifier) -> Unit = { fieldModifier ->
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
                    label = { Text("Reason / rule") },
                    placeholder = { Text("What happened?") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = fieldModifier,
                )
            }

            if (largeFont) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    amountField(Modifier.fillMaxWidth())
                    reasonField(Modifier.fillMaxWidth())
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    amountField(Modifier.weight(0.42f))
                    reasonField(Modifier.weight(0.58f))
                }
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
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Image(
                            bitmap = bmp,
                            contentDescription = "Selected proof photo preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(152.dp)
                                .clip(MaterialTheme.shapes.medium),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(
                                onClick = {
                                    val old = proofFileName
                                    proofFileName = null
                                    proofSha256 = null
                                    if (old != null) {
                                        scope.launch(Dispatchers.IO) {
                                            ChallengeProofStorageManager.deleteProof(context, old)
                                        }
                                    }
                                },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Remove photo", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                val takePhotoBtn: @Composable (Modifier) -> Unit = { btnModifier ->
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
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = btnModifier.heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoCamera,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (proofFileName == null) "Take photo" else "Retake",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                val galleryBtn: @Composable (Modifier) -> Unit = { btnModifier ->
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
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = btnModifier.heightIn(min = 48.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (proofFileName == null) "Gallery" else "Replace",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (largeFont) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        takePhotoBtn(Modifier.fillMaxWidth())
                        galleryBtn(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        takePhotoBtn(Modifier.weight(1f))
                        galleryBtn(Modifier.weight(1f))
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
                keyboardActions = clearFocusOnDone(),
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
                                        onCheckedChange = {
                                            hasUserToggledCashJar = true
                                            usePhysicalCashJar = it
                                        },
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
            Spacer(modifier = Modifier.height(10.dp))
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
    var hasUserToggledCashJar by rememberSaveable { mutableStateOf(false) }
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
    LaunchedEffect(canTransferWallets) {
        if (!hasUserToggledCashJar) {
            usePhysicalCashJar = !canTransferWallets
        }
    }
    LaunchedEffect(everydayWallets, savingsBreakdowns) {
        if (selectedFromWalletId == null || everydayWallets.none { it.wallet.id == selectedFromWalletId }) {
            selectedFromWalletId = defaultEverydayWalletId ?: everydayWallets.firstOrNull()?.wallet?.id
        }
        if (selectedSavingsWalletId == null || savingsBreakdowns.none { it.wallet.id == selectedSavingsWalletId }) {
            selectedSavingsWalletId = jar.linkedSavingsWalletId
                ?.takeIf { id -> savingsBreakdowns.any { it.wallet.id == id } }
                ?: savingsBreakdowns.firstOrNull()?.wallet?.id
        }
        val activeGoals = savingsBreakdowns.firstOrNull { it.wallet.id == selectedSavingsWalletId }?.goals.orEmpty()
        if (selectedGoalId != null && activeGoals.none { it.goal.id == selectedGoalId }) {
            selectedGoalId = jar.linkedSavingsGoalId?.takeIf { gid -> activeGoals.any { it.goal.id == gid } }
        }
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
                        onCheckedChange = {
                            hasUserToggledCashJar = true
                            usePhysicalCashJar = it
                        },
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
            Spacer(modifier = Modifier.height(10.dp))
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
internal fun InviteCodeDialog(
    challengeTitle: String,
    inviteCode: String,
    hasJoinedPartner: Boolean,
    isPublished: Boolean,
    syncStatus: ChallengeSyncStatus,
    onDismiss: () -> Unit,
    onCopyCode: (String) -> Unit,
    onShareCode: (String) -> Unit,
    onRetrySync: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val dialogProps = LocalChallengeDialogProperties.current
    val spacedCode = remember(inviteCode) { inviteCode.toCharArray().joinToString(" ") }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = dialogProps,
        shape = MaterialTheme.shapes.large,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Invite your best friend", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "Have them open Challenge Jar > Join with code and enter:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = spacedCode,
                        style = PitakaAmountStyles.hero.copy(fontSize = 28.sp, letterSpacing = 2.sp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp, horizontal = 12.dp),
                    )
                }

                when {
                    syncStatus.state == ChallengeSyncStateSummary.SYNCING -> {
                        Text(
                            text = "Publishing code to Pitaka cloud...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    syncStatus.state == ChallengeSyncStateSummary.ERROR ||
                        syncStatus.state == ChallengeSyncStateSummary.OFFLINE ||
                        !isPublished -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = syncStatus.lastErrorMessage
                                    ?: "Code is saved on this phone and waiting to publish to Pitaka cloud. Tap Retry upload.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center,
                            )
                            TextButton(onClick = onRetrySync) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Retry upload")
                            }
                        }
                    }
                    else -> {
                        Text(
                            text = if (hasJoinedPartner) {
                                "Your best friend has already joined \"$challengeTitle\"."
                            } else {
                                "Live in Pitaka cloud. Your best friend can join right now."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.positive,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { onCopyCode(inviteCode) },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy")
                    }
                    FilledTonalButton(
                        onClick = { onShareCode(inviteCode) },
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        },
    )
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
                                text = "Proof photo is downloading or unavailable.",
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
    val extended = PitakaThemeDefaults.colors
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    var activeTab by rememberSaveable {
        mutableStateOf(if (startOnJoinTab) CreateJoinTab.JOIN else CreateJoinTab.CREATE)
    }

    // Zero hardcoded challenge defaults: user defines their own name, friend, goal, and rules
    var title by rememberSaveable { mutableStateOf("") }
    var purpose by rememberSaveable { mutableStateOf("") }
    var targetText by rememberSaveable { mutableStateOf("") }
    var selfName by rememberSaveable { mutableStateOf(defaultSelfName.trim()) }
    var partnerName by rememberSaveable { mutableStateOf("") }
    var selectedWalletId by rememberSaveable { mutableStateOf(savingsBreakdowns.firstOrNull()?.wallet?.id) }
    var selectedGoalId by rememberSaveable { mutableStateOf<String?>(null) }
    var shareOnline by rememberSaveable { mutableStateOf(isSignedIn) }

    // User-created rules list inside the Create flow (starts empty!)
    val draftRules = remember { mutableStateListOf<StarterPenaltyRule>() }
    var draftRuleTitle by rememberSaveable { mutableStateOf("") }
    var draftRuleAmount by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(isSignedIn) {
        if (isSignedIn) {
            shareOnline = true
        }
    }
    LaunchedEffect(savingsBreakdowns) {
        if (selectedWalletId == null && savingsBreakdowns.isNotEmpty()) {
            selectedWalletId = savingsBreakdowns.first().wallet.id
        }
    }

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
                    placeholder = { Text("e.g. Bad-for-Good Jar") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = purpose,
                    onValueChange = { if (it.length <= 240) purpose = it },
                    label = { Text("Saving for good (optional)") },
                    placeholder = { Text("What will you do with the savings?") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                val selfNameField: @Composable (Modifier) -> Unit = { fieldModifier ->
                    OutlinedTextField(
                        value = selfName,
                        onValueChange = { if (it.length <= 80) selfName = it; errorMessage = null },
                        label = { Text("Your name") },
                        placeholder = { Text("Your name") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Next,
                        ),
                        modifier = fieldModifier,
                    )
                }
                val partnerNameField: @Composable (Modifier) -> Unit = { fieldModifier ->
                    OutlinedTextField(
                        value = partnerName,
                        onValueChange = { if (it.length <= 80) partnerName = it; errorMessage = null },
                        label = { Text("Best friend") },
                        placeholder = { Text("Friend's name") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Next,
                        ),
                        modifier = fieldModifier,
                    )
                }
                if (largeFont) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        selfNameField(Modifier.fillMaxWidth())
                        partnerNameField(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        selfNameField(Modifier.weight(1f))
                        partnerNameField(Modifier.weight(1f))
                    }
                }
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { next ->
                        if (next.length <= 10 && next.all { it.isDigit() || it == '.' }) {
                            targetText = next
                            errorMessage = null
                        }
                    },
                    label = { Text("Goal target in PHP (optional)") },
                    placeholder = { Text("e.g. 1000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                // User-built Penalty Rules section (empty by default!)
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
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Penalty rules (optional)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Add your own habits & peso fines now, or add them anytime later.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        val draftRuleTitleField: @Composable (Modifier) -> Unit = { fieldModifier ->
                            OutlinedTextField(
                                value = draftRuleTitle,
                                onValueChange = { if (it.length <= 80) draftRuleTitle = it },
                                label = { Text("Rule") },
                                placeholder = { Text("e.g. Late sleep") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences,
                                    imeAction = ImeAction.Next,
                                ),
                                modifier = fieldModifier,
                            )
                        }
                        val draftRuleAmountField: @Composable (Modifier) -> Unit = { fieldModifier ->
                            OutlinedTextField(
                                value = draftRuleAmount,
                                onValueChange = { next ->
                                    if (next.length <= 8 && next.all { it.isDigit() || it == '.' }) {
                                        draftRuleAmount = next
                                    }
                                },
                                label = { Text("Amount (₱)") },
                                placeholder = { Text("0") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,
                                    imeAction = ImeAction.Done,
                                ),
                                keyboardActions = clearFocusOnDone(),
                                modifier = fieldModifier,
                            )
                        }
                        if (largeFont) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                draftRuleTitleField(Modifier.fillMaxWidth())
                                draftRuleAmountField(Modifier.fillMaxWidth())
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                draftRuleTitleField(Modifier.weight(0.56f))
                                draftRuleAmountField(Modifier.weight(0.44f))
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                val centavos = parsePesosToCentavos(draftRuleAmount)
                                if (draftRuleTitle.isBlank() || centavos == null || centavos <= 0L) {
                                    errorMessage = "Enter both a rule name and a peso fine above 0 to add a rule."
                                    return@OutlinedButton
                                }
                                draftRules.add(StarterPenaltyRule(draftRuleTitle.trim(), centavos))
                                draftRuleTitle = ""
                                draftRuleAmount = ""
                                errorMessage = null
                            },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add rule to jar")
                        }
                        if (draftRules.isNotEmpty()) {
                            PitakaDivider()
                            draftRules.forEachIndexed { idx, rule ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${rule.title} · ${Money.formatPhp(rule.penaltyCentavos)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = { draftRules.removeAt(idx) },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Remove ${rule.title}",
                                            tint = MaterialTheme.colorScheme.error,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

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

                // Live Invite Code section (clearly interactive whether signed in or signed out)
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = extended.overviewCard.footerSurface,
                    border = BorderStroke(1.dp, extended.divider),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (isSignedIn) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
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
                                    text = "Lets your best friend join and sync slips live (still works offline).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Switch(
                                checked = shareOnline,
                                onCheckedChange = { shareOnline = it },
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Want a live invite code for two phones?",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Sign in to your Pitaka account to generate a 6-character code, or create a private jar on this phone and share it later.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FilledTonalButton(
                                onClick = onOpenAuth,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text("Sign in to Pitaka")
                            }
                        }
                    }
                }

                errorMessage?.let { err ->
                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                PrimaryButton(
                    text = if (isSignedIn && shareOnline) "Create & Generate Code" else "Create Challenge Jar",
                    isLoading = isBusy,
                    enabled = !isBusy,
                    onClick = {
                        if (title.isBlank()) {
                            errorMessage = "Enter a challenge name."
                            return@PrimaryButton
                        }
                        if (selfName.isBlank()) {
                            errorMessage = "Enter your name."
                            return@PrimaryButton
                        }
                        if (partnerName.isBlank()) {
                            errorMessage = "Enter your best friend's name."
                            return@PrimaryButton
                        }
                        val targetCentavos = if (targetText.isBlank()) null else parsePesosToCentavos(targetText)
                        if (targetText.isNotBlank() && (targetCentavos == null || targetCentavos <= 0L)) {
                            errorMessage = "Enter a valid target amount above 0."
                            return@PrimaryButton
                        }
                        // If user typed a rule in the draft box without clicking Add, include it automatically
                        val finalRules = draftRules.toMutableList()
                        if (draftRuleTitle.isNotBlank() && draftRuleAmount.isNotBlank()) {
                            val pendingCentavos = parsePesosToCentavos(draftRuleAmount)
                            if (pendingCentavos != null && pendingCentavos > 0L) {
                                finalRules.add(StarterPenaltyRule(draftRuleTitle.trim(), pendingCentavos))
                            }
                        }
                        scope.launch {
                            isBusy = true
                            errorMessage = null
                            val result = onCreate(
                                title.trim(),
                                purpose.trim(),
                                targetCentavos,
                                selfName.trim(),
                                partnerName.trim(),
                                selectedWalletId,
                                selectedGoalId,
                                finalRules,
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
                        text = "Sign in to your Pitaka account first so you can join your best friend's shared challenge jar.",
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
                        placeholder = { Text("Enter 6-character code") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Next,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = selfName,
                        onValueChange = { if (it.length <= 80) selfName = it; errorMessage = null },
                        label = { Text("Your display name") },
                        placeholder = { Text("Your name") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = clearFocusOnDone(),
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
                            if (selfName.isBlank()) {
                                errorMessage = "Enter your display name."
                                return@PrimaryButton
                            }
                            scope.launch {
                                isBusy = true
                                errorMessage = null
                                val result = onJoin(inviteCodeText, selfName.trim())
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
            Spacer(modifier = Modifier.height(10.dp))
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
    val largeFont = LocalDensity.current.fontScale >= 1.35f
    var editingRuleId by rememberSaveable { mutableStateOf<String?>(null) }
    var ruleTitle by rememberSaveable { mutableStateOf("") }
    var penaltyText by rememberSaveable { mutableStateOf("") }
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

            val ruleTitleField: @Composable (Modifier) -> Unit = { fieldModifier ->
                OutlinedTextField(
                    value = ruleTitle,
                    onValueChange = { if (it.length <= 80) ruleTitle = it; errorMessage = null },
                    label = { Text(if (editingRuleId == null) "Rule name" else "Edit rule") },
                    placeholder = { Text("What counts as a slip?") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next,
                    ),
                    modifier = fieldModifier,
                )
            }
            val rulePenaltyField: @Composable (Modifier) -> Unit = { fieldModifier ->
                OutlinedTextField(
                    value = penaltyText,
                    onValueChange = { next ->
                        if (next.length <= 8 && next.all { it.isDigit() || it == '.' }) {
                            penaltyText = next
                            errorMessage = null
                        }
                    },
                    label = { Text("Amount (₱)") },
                    placeholder = { Text("0") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = clearFocusOnDone(),
                    modifier = fieldModifier,
                )
            }
            if (largeFont) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ruleTitleField(Modifier.fillMaxWidth())
                    rulePenaltyField(Modifier.fillMaxWidth())
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ruleTitleField(Modifier.weight(0.60f))
                    rulePenaltyField(Modifier.weight(0.40f))
                }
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
                            penaltyText = ""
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
                                penaltyText = ""
                            } else {
                                errorMessage = result.exceptionOrNull()?.message ?: "Could not save rule."
                            }
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            if (rules.isEmpty()) {
                Text(
                    text = "No penalty rules yet. Add your own habits and peso fines above for 1-tap logging.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            } else {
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
                            modifier = Modifier.heightIn(min = 48.dp),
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
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChallengeMembersSheet(
    detail: ChallengeDetail,
    isSignedIn: Boolean,
    isEnablingShare: Boolean,
    syncStatus: ChallengeSyncStatus,
    onDismiss: () -> Unit,
    onFilterByMember: (ChallengeFilter) -> Unit,
    onOpenInviteCode: () -> Unit,
    onCopyInviteCode: (String) -> Unit,
    onShareInviteCode: (String) -> Unit,
    onGenerateInviteCode: () -> Unit,
    onSyncNow: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val jar = detail.jar
    val summary = detail.summary
    val largeFont = LocalDensity.current.fontScale >= 1.35f

    val myCallOutsLogged = remember(detail.slips, jar.localUserIsCreator) {
        detail.slips.count { !it.isDeleted && it.isCallOut && it.loggedByMe(jar) }
    }
    val partnerCallOutsLogged = remember(detail.slips, jar.localUserIsCreator) {
        detail.slips.count { !it.isDeleted && it.isCallOut && !it.loggedByMe(jar) }
    }
    val createdDateText = remember(jar.createdAtMillis) {
        Instant.ofEpochMilli(jar.createdAtMillis)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US))
    }

    val headerSubtitle = when {
        jar.isShared && jar.hasJoinedPartner -> "2 of 2 members joined and syncing live"
        jar.isShared -> "1 of 2 joined. Waiting for ${jar.partnerDisplayName} to join with the invite code."
        else -> "Private jar on this phone. Generate an invite code so ${jar.partnerDisplayName} can join."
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
                    text = "Challenge members",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = headerSubtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Member Roster Card (You + Best Friend)
            Surface(
                shape = MaterialTheme.shapes.large,
                color = extended.fill,
                border = BorderStroke(1.dp, extended.divider),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    MemberRosterRow(
                        displayName = jar.selfDisplayName,
                        isLocalUser = true,
                        roleLabel = if (jar.localUserIsCreator) "Jar creator" else "Invited friend",
                        statusLabel = "Joined",
                        statusToneColor = extended.positive,
                        statusContainerColor = extended.positiveContainer,
                        statusIcon = Icons.Rounded.CheckCircle,
                        depositedCentavos = summary.myDepositedCentavos,
                        pendingCentavos = summary.myPendingCentavos,
                        slipCount = summary.mySlipCount,
                        callOutsLogged = myCallOutsLogged,
                        avatarToneIndex = 0,
                        largeFont = largeFont,
                        onClick = { onFilterByMember(ChallengeFilter.MINE) },
                    )
                    PitakaDivider(startIndent = 68.dp)
                    val (partnerStatus, partnerTone, partnerContainer, partnerIcon) = when {
                        jar.hasJoinedPartner -> Quadruple(
                            "Joined",
                            extended.positive,
                            extended.positiveContainer,
                            Icons.Rounded.CheckCircle,
                        )
                        jar.isShared -> Quadruple(
                            "Invite pending",
                            extended.warning,
                            extended.warningContainer,
                            Icons.Rounded.HourglassEmpty,
                        )
                        else -> Quadruple(
                            "Local only",
                            MaterialTheme.colorScheme.onSurfaceVariant,
                            extended.control,
                            Icons.Rounded.Lock,
                        )
                    }
                    MemberRosterRow(
                        displayName = jar.partnerDisplayName,
                        isLocalUser = false,
                        roleLabel = if (jar.localUserIsCreator) "Invited friend" else "Jar creator",
                        statusLabel = partnerStatus,
                        statusToneColor = partnerTone,
                        statusContainerColor = partnerContainer,
                        statusIcon = partnerIcon,
                        depositedCentavos = summary.partnerDepositedCentavos,
                        pendingCentavos = summary.partnerPendingCentavos,
                        slipCount = summary.partnerSlipCount,
                        callOutsLogged = partnerCallOutsLogged,
                        avatarToneIndex = 3,
                        largeFont = largeFont,
                        onClick = { onFilterByMember(ChallengeFilter.PARTNER) },
                    )
                }
            }

            Text(
                text = "Started $createdDateText. Tap either member above to filter their slips.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Invite & Sync Control Card
            val inviteCode = jar.inviteCode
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
                    if (jar.isShared && !inviteCode.isNullOrBlank()) {
                        val spaced = remember(inviteCode) { inviteCode.toCharArray().joinToString(" ") }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Invite code",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = spaced,
                                    style = PitakaAmountStyles.section,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            val syncBadgeText = when {
                                syncStatus.state == ChallengeSyncStateSummary.SYNCING -> "Syncing..."
                                syncStatus.state == ChallengeSyncStateSummary.ERROR -> "Sync error"
                                jar.syncState != ChallengeSyncState.SYNCED -> "Not uploaded"
                                jar.hasJoinedPartner -> "Live synced"
                                else -> "Ready to join"
                            }
                            Text(
                                text = syncBadgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (syncStatus.state == ChallengeSyncStateSummary.ERROR) {
                                    extended.negative
                                } else {
                                    extended.positive
                                },
                            )
                        }

                        if (!jar.hasJoinedPartner) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { onCopyInviteCode(inviteCode) },
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copy", maxLines = 1)
                                }
                                FilledTonalButton(
                                    onClick = { onShareInviteCode(inviteCode) },
                                    shape = MaterialTheme.shapes.small,
                                    colors = ButtonDefaults.filledTonalButtonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Share invite", maxLines = 1)
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = onOpenInviteCode,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("View code", maxLines = 1)
                                }
                                FilledTonalButton(
                                    onClick = onSyncNow,
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Sync now", maxLines = 1)
                                }
                            }
                        }
                    } else {
                        Text(
                            text = "Invite ${jar.partnerDisplayName} to join live",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Generate a 6-character code so both phones see slips and proof photos automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        PrimaryButton(
                            text = when {
                                isEnablingShare -> "Generating invite code..."
                                isSignedIn -> "Generate live invite code"
                                else -> "Sign in to invite friend"
                            },
                            isLoading = isEnablingShare,
                            enabled = !isEnablingShare,
                            onClick = onGenerateInviteCode,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun MemberRosterRow(
    displayName: String,
    isLocalUser: Boolean,
    roleLabel: String,
    statusLabel: String,
    statusToneColor: androidx.compose.ui.graphics.Color,
    statusContainerColor: androidx.compose.ui.graphics.Color,
    statusIcon: androidx.compose.ui.graphics.vector.ImageVector,
    depositedCentavos: Long,
    pendingCentavos: Long,
    slipCount: Int,
    callOutsLogged: Int,
    avatarToneIndex: Int,
    largeFont: Boolean,
    onClick: () -> Unit,
) {
    val extended = PitakaThemeDefaults.colors
    val tone = extended.categoryTone(avatarToneIndex)
    val initials = remember(displayName) { challengeInitials(displayName) }
    val slipLabel = if (slipCount == 1) "1 slip" else "$slipCount slips"
    val pendingSuffix = if (pendingCentavos > 0L) ", ${Money.formatPhp(pendingCentavos)} pending" else ""
    val callOutSuffix = if (callOutsLogged > 0) ", $callOutsLogged called out" else ""

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                role = Role.Button,
                onClickLabel = "Filter slips for $displayName",
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(tone.container),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initials,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = tone.content,
                maxLines = 1,
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            if (largeFont) {
                Text(
                    text = if (isLocalUser) "$displayName (You)" else displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                MemberStatusPill(
                    label = statusLabel,
                    icon = statusIcon,
                    contentColor = statusToneColor,
                    containerColor = statusContainerColor,
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isLocalUser) "$displayName (You)" else displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    MemberStatusPill(
                        label = statusLabel,
                        icon = statusIcon,
                        contentColor = statusToneColor,
                        containerColor = statusContainerColor,
                    )
                }
            }
            Text(
                text = "$roleLabel, $slipLabel$callOutSuffix",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${Money.formatPhp(depositedCentavos)} deposited$pendingSuffix",
                style = MaterialTheme.typography.labelMedium,
                color = if (depositedCentavos > 0L) extended.positive else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun MemberStatusPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentColor: androidx.compose.ui.graphics.Color,
    containerColor: androidx.compose.ui.graphics.Color,
) {
    Row(
        modifier = Modifier
            .clip(MaterialTheme.shapes.extraSmall)
            .background(containerColor)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(12.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
        )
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
    onOpenMembers: () -> Unit = {},
    onOpenInviteDialog: () -> Unit,
    onOpenAuth: () -> Unit,
    onCreateAnother: () -> Unit,
    onJoinAnother: () -> Unit,
    onArchive: suspend () -> Result<Unit>,
) {
    val scope = rememberCoroutineScope()
    val largeFont = LocalDensity.current.fontScale >= 1.35f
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
    var isSharing by remember { mutableStateOf(false) }
    var confirmArchive by remember { mutableStateOf(false) }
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
            val settingsSelfField: @Composable (Modifier) -> Unit = { fieldModifier ->
                OutlinedTextField(
                    value = selfName,
                    onValueChange = { if (it.length <= 80) selfName = it; errorMessage = null },
                    label = { Text("Your name") },
                    singleLine = true,
                    modifier = fieldModifier,
                )
            }
            val settingsPartnerField: @Composable (Modifier) -> Unit = { fieldModifier ->
                OutlinedTextField(
                    value = partnerName,
                    onValueChange = { if (it.length <= 80) partnerName = it; errorMessage = null },
                    label = { Text("Best friend") },
                    singleLine = true,
                    modifier = fieldModifier,
                )
            }
            if (largeFont) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    settingsSelfField(Modifier.fillMaxWidth())
                    settingsPartnerField(Modifier.fillMaxWidth())
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    settingsSelfField(Modifier.weight(1f))
                    settingsPartnerField(Modifier.weight(1f))
                }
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
                val goals = savingsBreakdowns.firstOrNull { it.wallet.id == selectedWalletId }?.goals.orEmpty()
                if (goals.isNotEmpty()) {
                    Text(
                        text = "Linked Alkansya goal (optional)",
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
                    if (selfName.isBlank() || partnerName.isBlank()) {
                        errorMessage = "Enter both your name and your best friend's name."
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
                            selfName.trim(),
                            partnerName.trim(),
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

            SecondaryButton(
                text = if (jar.hasJoinedPartner) {
                    "View members (2 of 2 joined)"
                } else if (jar.isShared) {
                    "View members (1 of 2 joined)"
                } else {
                    "View members"
                },
                onClick = onOpenMembers,
            )

            val code = jar.inviteCode
            if (jar.isShared && !code.isNullOrBlank()) {
                SecondaryButton(
                    text = "View invite code ($code)",
                    onClick = onOpenInviteDialog,
                )
            } else {
                SecondaryButton(
                    text = when {
                        isSharing -> "Generating invite code..."
                        isSignedIn -> "Generate live invite code"
                        else -> "Sign in to generate invite code"
                    },
                    enabled = !isSharing,
                    onClick = {
                        if (!isSignedIn) {
                            onOpenAuth()
                        } else {
                            scope.launch {
                                isSharing = true
                                val res = onEnableSharing()
                                isSharing = false
                                res.onFailure { err ->
                                    errorMessage = err.message ?: "Could not generate invite code."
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
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Text("New jar")
                }
                TextButton(
                    onClick = onJoinAnother,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                ) {
                    Text("Join another")
                }
            }

            if (!confirmArchive) {
                TextButton(
                    onClick = { confirmArchive = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text("Archive this challenge jar", color = MaterialTheme.colorScheme.error)
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SecondaryButton(
                        text = "Keep jar",
                        onClick = { confirmArchive = false },
                        modifier = Modifier.weight(1f),
                    )
                    FilledTonalButton(
                        onClick = {
                            scope.launch {
                                val res = onArchive()
                                if (res.isSuccess) onDismiss()
                            }
                        },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 52.dp),
                    ) {
                        Text("Archive")
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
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
