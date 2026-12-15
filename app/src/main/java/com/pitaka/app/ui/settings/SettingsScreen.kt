package com.pitaka.app.ui.settings

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pitaka.app.domain.model.ThemeMode
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaListRow
import com.pitaka.app.ui.components.PitakaSlidingSegmentBar
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.ScreenPadding
import com.pitaka.app.ui.components.ScreenTitle
import com.pitaka.app.ui.components.SectionHeader
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    appLockEnabled: Boolean,
    canUseAppLock: Boolean,
    hideInRecents: Boolean,
    lastBackupMillis: Long?,
    onBack: () -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleAppLock: (Boolean) -> Unit,
    onToggleHideInRecents: (Boolean) -> Unit,
    onBuildBackupJson: suspend () -> Result<String>,
    onRestoreBackupJson: suspend (String) -> Result<Unit>,
    onBuildCsvExport: suspend () -> Result<String>,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()
    val systemInsets = WindowInsets.systemBars.asPaddingValues()

    var statusError by remember { mutableStateOf<String?>(null) }
    var lockError by remember { mutableStateOf<String?>(null) }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }
    var isBusy by remember { mutableStateOf(false) }

    val saveJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            statusError = null
            val jsonResult = onBuildBackupJson()
            if (jsonResult.isFailure) {
                statusError = jsonResult.exceptionOrNull()?.message ?: "Backup failed"
            } else {
                val writeResult = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(jsonResult.getOrThrow().toByteArray(Charsets.UTF_8))
                        } ?: error("Could not open file for writing")
                    }
                }
                if (writeResult.isSuccess) {
                    onNotify("JSON backup saved")
                } else {
                    statusError = writeResult.exceptionOrNull()?.message ?: "Could not save file"
                }
            }
            isBusy = false
        }
    }

    val openJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            statusError = null
            val readResult = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                        it.readText()
                    } ?: error("Could not read selected file")
                }
            }
            isBusy = false
            if (readResult.isSuccess) {
                pendingRestoreJson = readResult.getOrThrow()
            } else {
                statusError = readResult.exceptionOrNull()?.message ?: "Could not read file"
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isBusy = true
            statusError = null
            val csvResult = onBuildCsvExport()
            if (csvResult.isFailure) {
                statusError = csvResult.exceptionOrNull()?.message ?: "CSV export failed"
            } else {
                val writeResult = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(csvResult.getOrThrow().toByteArray(Charsets.UTF_8))
                        } ?: error("Could not open file for writing")
                    }
                }
                if (writeResult.isSuccess) {
                    onNotify("CSV exported")
                } else {
                    statusError = writeResult.exceptionOrNull()?.message ?: "Could not write CSV"
                }
            }
            isBusy = false
        }
    }

    val switchColors = SwitchDefaults.colors(
        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
        uncheckedTrackColor = extended.control,
        uncheckedBorderColor = MaterialTheme.colorScheme.outline,
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            top = systemInsets.calculateTopPadding() + 8.dp,
            bottom = systemInsets.calculateBottomPadding() + 32.dp,
            start = ScreenPadding,
            end = ScreenPadding,
        ),
    ) {
        item(key = "settings_title", contentType = "header") {
            ScreenTitle(
                title = "Settings",
                onBack = onBack,
            )
        }

        item(key = "appearance_section", contentType = "appearance") {
            Spacer(modifier = Modifier.height(12.dp))
            SectionHeader(title = "Appearance")
            Spacer(modifier = Modifier.height(4.dp))
            PitakaSlidingSegmentBar(
                options = listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK),
                selectedOption = themeMode,
                labelFor = { mode ->
                    when (mode) {
                        ThemeMode.SYSTEM -> "System"
                        ThemeMode.LIGHT -> "Light"
                        ThemeMode.DARK -> "Dark"
                    }
                },
                onSelect = onSelectThemeMode,
                reducedMotion = reducedMotion,
            )
        }

        item(key = "privacy_section", contentType = "privacy") {
            Spacer(modifier = Modifier.height(20.dp))
            SectionHeader(title = "Privacy & lock")

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .toggleable(
                        value = appLockEnabled,
                        role = Role.Switch,
                        onValueChange = { enable ->
                            if (enable && !canUseAppLock) {
                                lockError = "Set a phone PIN or fingerprint first"
                            } else {
                                lockError = null
                                onToggleAppLock(enable)
                            }
                        },
                    )
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Biometric / PIN lock",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Require unlock when opening Pitaka",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = appLockEnabled,
                    onCheckedChange = null,
                    colors = switchColors,
                )
            }

            lockError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }

            PitakaDivider()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .toggleable(
                        value = hideInRecents,
                        role = Role.Switch,
                        onValueChange = onToggleHideInRecents,
                    )
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Hide in Recents",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Mask balances in app switcher",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = hideInRecents,
                    onCheckedChange = null,
                    colors = switchColors,
                )
            }
        }

        item(key = "backup_section", contentType = "backup") {
            Spacer(modifier = Modifier.height(20.dp))
            SectionHeader(title = "Backup & export")

            val lastBackupLabel = lastBackupMillis?.let {
                val date = Instant.ofEpochMilli(it)
                    .atZone(ZoneId.systemDefault())
                    .format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US))
                "Last backup: $date"
            } ?: "Not backed up yet"

            Text(
                text = lastBackupLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 12.dp),
            )

            PrimaryButton(
                text = "Save JSON backup",
                enabled = !isBusy,
                onClick = {
                    val today = LocalDate.now().toString()
                    saveJsonLauncher.launch("pitaka-backup-$today.json")
                },
            )

            Spacer(modifier = Modifier.height(8.dp))

            PitakaListRow(
                title = "Restore JSON",
                enabled = !isBusy,
                onClick = { openJsonLauncher.launch(arrayOf("application/json", "*/*")) },
            )
            PitakaDivider()
            PitakaListRow(
                title = "Export CSV",
                enabled = !isBusy,
                onClick = {
                    val today = LocalDate.now().toString()
                    exportCsvLauncher.launch("pitaka-transactions-$today.csv")
                },
            )

            statusError?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }

        item(key = "storage_footer", contentType = "footer") {
            Spacer(modifier = Modifier.height(16.dp))
            PitakaDivider()
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Saved on device · pitaka.db (v1)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    pendingRestoreJson?.let { rawJson ->
        AlertDialog(
            onDismissRequest = { if (!isBusy) pendingRestoreJson = null },
            title = { Text("Restore backup?", style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "Replaces current data on this phone with the backup file.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            dismissButton = {
                TextButton(
                    enabled = !isBusy,
                    onClick = { pendingRestoreJson = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Cancel")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isBusy,
                    onClick = {
                        scope.launch {
                            isBusy = true
                            val res = onRestoreBackupJson(rawJson)
                            isBusy = false
                            pendingRestoreJson = null
                            if (res.isSuccess) {
                                statusError = null
                                onNotify("Backup restored")
                            } else {
                                statusError = res.exceptionOrNull()?.message ?: "Restore failed"
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Restore", color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
}
