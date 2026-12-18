package com.pitaka.app.ui.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pitaka.app.data.auth.GoogleSignInHelper
import com.pitaka.app.data.auth.GoogleSignInOutcome
import com.pitaka.app.domain.model.AuthMode
import com.pitaka.app.ui.app.LocalSuppressNextAppLock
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
import com.pitaka.app.ui.components.tactilePress
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
    viewModel: AuthViewModel,
    showContinueOffline: Boolean,
    onBack: () -> Unit,
    onAuthSuccess: () -> Unit,
    onContinueOffline: () -> Unit = {},
    googleIdTokenProvider: (suspend () -> GoogleSignInOutcome)? = null,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val suppressNextAppLock = LocalSuppressNextAppLock.current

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
        onGoogleSignIn = {
            if (state.isBusy) return@AuthScreen
            viewModel.onGoogleSignInStarted()
            suppressNextAppLock()
            scope.launch {
                val outcome = googleIdTokenProvider?.invoke()
                    ?: GoogleSignInHelper.requestGoogleIdToken(context)
                when (outcome) {
                    is GoogleSignInOutcome.Success -> {
                        viewModel.signInWithGoogleIdToken(
                            idToken = outcome.idToken,
                            onAuthenticated = onAuthSuccess,
                        )
                    }

                    GoogleSignInOutcome.Cancelled -> {
                        viewModel.onGoogleSignInCancelled()
                    }

                    is GoogleSignInOutcome.Error -> {
                        viewModel.onGoogleSignInFailed(outcome.message)
                    }
                }
            }
        },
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
    onGoogleSignIn: () -> Unit,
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
    val headingText = if (isSignUp) "Create your account" else "Welcome back"
    val subtitleText = if (showContinueOffline) {
        "Optional. Sign in or stay offline."
    } else {
        "Your ledger stays saved on this phone."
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
                                size = 46.dp,
                                contentDescription = null,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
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

                        GoogleSignInButton(
                            isLoading = state.isGoogleSubmitting,
                            enabled = !state.isBusy,
                            reducedMotion = reducedMotion,
                            onClick = {
                                focusManager.clearFocus()
                                onGoogleSignIn()
                            },
                            modifier = Modifier.testTag("auth_google_button"),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            PitakaDivider(modifier = Modifier.weight(1f))
                            Text(
                                text = "or with email",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            PitakaDivider(modifier = Modifier.weight(1f))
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
                                        text = "Sign-in is not configured in this build. You can still use Pitaka offline.",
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
                                enabled = !state.isBusy,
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
                            enabled = !state.isBusy,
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
                            enabled = !state.isBusy,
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
                                enabled = !state.isBusy,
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
                                    enabled = !state.isBusy && !state.isSendingReset,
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
                            enabled = !state.isBusy,
                            isLoading = state.isSubmitting,
                            modifier = Modifier.testTag("auth_submit_button"),
                        )
                    }
                }

                if (showContinueOffline) {
                    SecondaryButton(
                        text = "Continue without an account",
                        onClick = onContinueOffline,
                        enabled = !state.isBusy,
                        modifier = Modifier.testTag("auth_continue_offline"),
                    )

                    Text(
                        text = "100% offline ledger. Sign in anytime in Profile.",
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

@Composable
private fun GoogleSignInButton(
    isLoading: Boolean,
    enabled: Boolean,
    reducedMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = PitakaThemeDefaults.colors
    val interactionSource = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current

    OutlinedButton(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        enabled = enabled && !isLoading,
        interactionSource = interactionSource,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .tactilePress(
                interactionSource = interactionSource,
                pressedScale = 0.98f,
                reducedMotion = reducedMotion,
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.primary,
                )
            } else {
                GoogleGMark(
                    modifier = Modifier.size(20.dp),
                )
            }
            Text(
                text = if (isLoading) "Connecting Google..." else "Continue with Google",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else extended.chartMutedInk,
            )
        }
    }
}

@Composable
private fun GoogleGMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.19f
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        val topLeft = Offset(inset, inset)

        // Google brand 4-color G mark arcs
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -140f,
            sweepAngle = 95f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt),
        )
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 145f,
            sweepAngle = 75f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt),
        )
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 40f,
            sweepAngle = 105f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt),
        )
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -5f,
            sweepAngle = 48f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt),
        )
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.52f, size.height * 0.50f),
            end = Offset(size.width - inset, size.height * 0.50f),
            strokeWidth = stroke,
            cap = StrokeCap.Butt,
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
