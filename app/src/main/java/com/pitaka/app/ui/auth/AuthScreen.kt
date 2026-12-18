package com.pitaka.app.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pitaka.app.domain.model.AuthMode
import com.pitaka.app.ui.components.AdaptiveMaxContentWidth
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaLogoMark
import com.pitaka.app.ui.components.PitakaModalSheet
import com.pitaka.app.ui.components.PitakaSlidingSegmentBar
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.ScreenPadding
import com.pitaka.app.ui.components.ScreenTitle
import com.pitaka.app.ui.components.SecondaryButton
import com.pitaka.app.ui.components.passbookSpineCraft
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.theme.PitakaThemeDefaults

@Composable
fun AuthScreen(
    viewModel: AuthViewModel,
    showContinueOffline: Boolean,
    onBack: () -> Unit,
    onAuthSuccess: () -> Unit,
    onContinueOffline: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AuthScreen(
        state = state,
        showContinueOffline = showContinueOffline,
        onBack = onBack,
        onSelectMode = viewModel::selectMode,
        onDisplayNameChanged = viewModel::onDisplayNameChanged,
        onEmailChanged = viewModel::onEmailChanged,
        onPasswordChanged = viewModel::onPasswordChanged,
        onConfirmPasswordChanged = viewModel::onConfirmPasswordChanged,
        onSubmit = { viewModel.submit(onAuthenticated = onAuthSuccess) },
        onSendPasswordReset = viewModel::sendPasswordReset,
        onContinueOffline = onContinueOffline,
        modifier = modifier,
    )
}

@Composable
fun AuthScreen(
    state: AuthUiState,
    showContinueOffline: Boolean,
    onBack: () -> Unit,
    onSelectMode: (AuthMode) -> Unit,
    onDisplayNameChanged: (String) -> Unit,
    onEmailChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onConfirmPasswordChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    onSendPasswordReset: (email: String, onResult: (Result<Unit>) -> Unit) -> Unit,
    onContinueOffline: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val reducedMotion = rememberReducedMotionEnabled()
    val focusManager = LocalFocusManager.current
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var confirmPasswordVisible by rememberSaveable { mutableStateOf(false) }
    var showResetDialog by rememberSaveable { mutableStateOf(false) }

    val isSignUp = state.mode == AuthMode.SIGN_UP
    val screenTitle = if (showContinueOffline) "Account" else if (isSignUp) "Create account" else "Sign in"
    val headingText = if (isSignUp) "Create your Pitaka account" else "Welcome back"
    val subtitleText = if (showContinueOffline) {
        "Optional. Sign in with email or continue offline with your local ledger."
    } else {
        "Connect an email account. Your wallets and entries stay saved on this phone."
    }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = AdaptiveMaxContentWidth),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                ScreenTitle(
                    title = screenTitle,
                    onBack = onBack,
                )

                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = extended.fill,
                    border = BorderStroke(1.dp, extended.divider),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .passbookSpineCraft(
                                stitchColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                            )
                            .padding(start = 26.dp, end = 20.dp, top = 22.dp, bottom = 22.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            PitakaLogoMark(
                                size = 48.dp,
                                contentDescription = null,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = headingText,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.semantics { heading() },
                                )
                                Text(
                                    text = subtitleText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        PitakaSlidingSegmentBar(
                            options = AuthMode.entries,
                            selectedOption = state.mode,
                            labelFor = { mode ->
                                when (mode) {
                                    AuthMode.SIGN_IN -> "Sign in"
                                    AuthMode.SIGN_UP -> "Sign up"
                                }
                            },
                            onSelect = onSelectMode,
                            reducedMotion = reducedMotion,
                        )

                        if (!state.isAuthAvailable) {
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = extended.warningContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_unavailable_banner"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = null,
                                        tint = extended.warning,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = "Email sign-in is not configured in this build. You can still use Pitaka offline.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = extended.warning,
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = isSignUp,
                            enter = if (reducedMotion) EnterTransition.None else fadeIn(tween(140)) + expandVertically(),
                            exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(110)) + shrinkVertically(),
                        ) {
                            OutlinedTextField(
                                value = state.displayName,
                                onValueChange = onDisplayNameChanged,
                                label = { Text("Name (optional)") },
                                singleLine = true,
                                enabled = !state.isSubmitting,
                                shape = MaterialTheme.shapes.small,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Next,
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { focusManager.moveFocus(FocusDirection.Down) },
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_name_field"),
                            )
                        }

                        OutlinedTextField(
                            value = state.email,
                            onValueChange = onEmailChanged,
                            label = { Text("Email") },
                            singleLine = true,
                            enabled = !state.isSubmitting,
                            isError = state.emailError != null,
                            supportingText = state.emailError?.let { error ->
                                { Text(text = error) }
                            },
                            shape = MaterialTheme.shapes.small,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Email,
                                imeAction = ImeAction.Next,
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Down) },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_email_field"),
                        )

                        OutlinedTextField(
                            value = state.password,
                            onValueChange = onPasswordChanged,
                            label = { Text("Password") },
                            singleLine = true,
                            enabled = !state.isSubmitting,
                            isError = state.passwordError != null,
                            supportingText = state.passwordError?.let { error ->
                                { Text(text = error) }
                            } ?: if (isSignUp) {
                                { Text("At least 6 characters") }
                            } else {
                                null
                            },
                            visualTransformation = if (passwordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { passwordVisible = !passwordVisible },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        imageVector = if (passwordVisible) {
                                            Icons.Outlined.VisibilityOff
                                        } else {
                                            Icons.Outlined.Visibility
                                        },
                                        contentDescription = if (passwordVisible) {
                                            "Hide password"
                                        } else {
                                            "Show password"
                                        },
                                    )
                                }
                            },
                            shape = MaterialTheme.shapes.small,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                imeAction = if (isSignUp) ImeAction.Next else ImeAction.Done,
                            ),
                            keyboardActions = KeyboardActions(
                                onNext = { focusManager.moveFocus(FocusDirection.Down) },
                                onDone = {
                                    focusManager.clearFocus()
                                    if (!isSignUp) onSubmit()
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_password_field"),
                        )

                        AnimatedVisibility(
                            visible = isSignUp,
                            enter = if (reducedMotion) EnterTransition.None else fadeIn(tween(140)) + expandVertically(),
                            exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(110)) + shrinkVertically(),
                        ) {
                            OutlinedTextField(
                                value = state.confirmPassword,
                                onValueChange = onConfirmPasswordChanged,
                                label = { Text("Confirm password") },
                                singleLine = true,
                                enabled = !state.isSubmitting,
                                isError = state.confirmPasswordError != null,
                                supportingText = state.confirmPasswordError?.let { error ->
                                    { Text(text = error) }
                                },
                                visualTransformation = if (confirmPasswordVisible) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { confirmPasswordVisible = !confirmPasswordVisible },
                                        modifier = Modifier.size(48.dp),
                                    ) {
                                        Icon(
                                            imageVector = if (confirmPasswordVisible) {
                                                Icons.Outlined.VisibilityOff
                                            } else {
                                                Icons.Outlined.Visibility
                                            },
                                            contentDescription = if (confirmPasswordVisible) {
                                                "Hide confirm password"
                                            } else {
                                                "Show confirm password"
                                            },
                                        )
                                    }
                                },
                                shape = MaterialTheme.shapes.small,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done,
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        focusManager.clearFocus()
                                        onSubmit()
                                    },
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("auth_confirm_password_field"),
                            )
                        }

                        if (!isSignUp) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.CenterEnd,
                            ) {
                                TextButton(
                                    enabled = !state.isSubmitting && !state.isSendingReset,
                                    onClick = { showResetDialog = true },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("auth_forgot_password"),
                                ) {
                                    Text("Forgot password?")
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = state.resetNotice != null,
                            enter = if (reducedMotion) EnterTransition.None else fadeIn(tween(150)) + expandVertically(),
                            exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(120)) + shrinkVertically(),
                        ) {
                            state.resetNotice?.let { notice ->
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = extended.positiveContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .semantics { liveRegion = LiveRegionMode.Polite },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.CheckCircle,
                                            contentDescription = null,
                                            tint = extended.positive,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = notice,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = extended.positive,
                                        )
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = state.formError != null,
                            enter = if (reducedMotion) EnterTransition.None else fadeIn(tween(150)) + expandVertically(),
                            exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(120)) + shrinkVertically(),
                        ) {
                            state.formError?.let { message ->
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auth_error_banner")
                                        .semantics { liveRegion = LiveRegionMode.Assertive },
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .semantics(mergeDescendants = true) {}
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ErrorOutline,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                        )
                                    }
                                }
                            }
                        }

                        PrimaryButton(
                            text = if (isSignUp) "Create account" else "Sign in to Pitaka",
                            onClick = {
                                focusManager.clearFocus()
                                onSubmit()
                            },
                            enabled = !state.isSubmitting,
                            isLoading = state.isSubmitting,
                            modifier = Modifier.testTag("auth_submit_button"),
                        )
                    }
                }

                if (showContinueOffline) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        PitakaDivider(modifier = Modifier.weight(1f))
                        Text(
                            text = "or",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        PitakaDivider(modifier = Modifier.weight(1f))
                    }

                    SecondaryButton(
                        text = "Continue without an account",
                        onClick = onContinueOffline,
                        enabled = !state.isSubmitting,
                        modifier = Modifier.testTag("auth_continue_offline"),
                    )

                    Text(
                        text = "Your ledger works offline on this phone. You can sign in anytime in Profile.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showResetDialog) {
        PasswordResetSheet(
            initialEmail = state.email,
            isSending = state.isSendingReset,
            onDismiss = { showResetDialog = false },
            onSend = { emailToReset, onDialogError ->
                onSendPasswordReset(emailToReset) { result ->
                    result.onSuccess {
                        showResetDialog = false
                    }.onFailure { err ->
                        onDialogError(err.message ?: "Could not send reset email.")
                    }
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PasswordResetSheet(
    initialEmail: String,
    isSending: Boolean,
    onDismiss: () -> Unit,
    onSend: (email: String, onError: (String) -> Unit) -> Unit,
) {
    val focusManager = LocalFocusManager.current
    var resetEmail by rememberSaveable(initialEmail) { mutableStateOf(initialEmail) }
    var dialogError by remember { mutableStateOf<String?>(null) }

    PitakaModalSheet(
        onDismissRequest = { if (!isSending) onDismiss() },
        dismissOnBackPress = !isSending,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenPadding)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Reset password",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = "Enter your email address and we will send a password reset link.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = resetEmail,
                onValueChange = {
                    resetEmail = it
                    dialogError = null
                },
                label = { Text("Email") },
                singleLine = true,
                enabled = !isSending,
                isError = dialogError != null,
                supportingText = dialogError?.let { err -> { Text(err) } },
                shape = MaterialTheme.shapes.small,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = { focusManager.clearFocus() },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("reset_email_field"),
            )
            PrimaryButton(
                text = "Send link",
                onClick = {
                    focusManager.clearFocus()
                    onSend(resetEmail) { err ->
                        dialogError = err
                    }
                },
                enabled = !isSending,
                isLoading = isSending,
            )
            SecondaryButton(
                text = "Cancel",
                onClick = onDismiss,
                enabled = !isSending,
            )
        }
    }
}
