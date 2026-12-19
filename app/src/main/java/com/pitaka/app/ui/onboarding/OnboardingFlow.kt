package com.pitaka.app.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pitaka.app.R
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.ui.auth.AuthScreen
import com.pitaka.app.ui.auth.AuthViewModel
import com.pitaka.app.ui.components.AdaptiveMaxContentWidth
import com.pitaka.app.ui.components.BayadStamp
import com.pitaka.app.ui.components.PitakaLogoMark
import com.pitaka.app.ui.components.PitakaMotion
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.ScreenPadding
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.components.tactilePress
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class OnboardingStage {
    WELCOME,
    ACCOUNT,
}

private enum class WelcomeSlide(
    val title: String,
    val subtitle: String,
    val tapHint: String,
) {
    RESIBO(
        title = "Every peso, one glance.",
        subtitle = "Cash, e-wallets, and banks in seconds.",
        tapHint = "Tap cards to shuffle",
    ),
    KWADERNO(
        title = "Bills & utang, settled.",
        subtitle = "Group dues by person and stamp them paid.",
        tapHint = "Tap to stamp BAYAD",
    ),
    ALKANSYA(
        title = "Fill your Alkansya.",
        subtitle = "Real savings goals, private on your phone.",
        tapHint = "Tap to drop a coin",
    ),
}

@Composable
fun OnboardingFlow(
    authViewModel: AuthViewModel,
    onContinueOffline: () -> Unit,
    onAuthenticated: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OnboardingFlow(
        onContinueOffline = onContinueOffline,
        accountContent = { onBackToWelcome ->
            AuthScreen(
                viewModel = authViewModel,
                showContinueOffline = true,
                onBack = onBackToWelcome,
                onAuthSuccess = onAuthenticated,
                onContinueOffline = onContinueOffline,
            )
        },
        modifier = modifier,
    )
}

@Composable
internal fun OnboardingFlow(
    onContinueOffline: () -> Unit,
    accountContent: @Composable (onBackToWelcome: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotionEnabled()
    val scope = rememberCoroutineScope()
    val slides = WelcomeSlide.entries
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { slides.size })
    var stage by rememberSaveable { mutableStateOf(OnboardingStage.WELCOME) }

    BackHandler(enabled = stage == OnboardingStage.ACCOUNT || pagerState.currentPage > 0) {
        when {
            stage == OnboardingStage.ACCOUNT -> {
                stage = OnboardingStage.WELCOME
            }

            pagerState.currentPage > 0 -> {
                scope.launch {
                    if (reducedMotion) {
                        pagerState.scrollToPage(pagerState.currentPage - 1)
                    } else {
                        pagerState.animateScrollToPage(pagerState.currentPage - 1)
                    }
                }
            }
        }
    }

    AnimatedContent(
        targetState = stage,
        transitionSpec = {
            if (reducedMotion) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                val forward = targetState == OnboardingStage.ACCOUNT
                val enter = slideInHorizontally(
                    animationSpec = tween(PitakaMotion.EnterMs, easing = PitakaMotion.EaseOutExpo),
                    initialOffsetX = { full ->
                        if (forward) (full * 0.08f).roundToInt() else -(full * 0.04f).roundToInt()
                    },
                ) + fadeIn(tween(140, easing = PitakaMotion.EaseOutExpo))
                val exit = slideOutHorizontally(
                    animationSpec = tween(PitakaMotion.ExitMs, easing = PitakaMotion.EaseOutExpo),
                    targetOffsetX = { full ->
                        if (forward) -(full * 0.04f).roundToInt() else (full * 0.08f).roundToInt()
                    },
                ) + fadeOut(tween(110, easing = PitakaMotion.EaseOutExpo))
                enter togetherWith exit
            }
        },
        label = "onboardingStageTransition",
        modifier = modifier.fillMaxSize(),
    ) { currentStage ->
        when (currentStage) {
            OnboardingStage.WELCOME -> {
                WelcomeIntroStage(
                    slides = slides,
                    pagerState = pagerState,
                    reducedMotion = reducedMotion,
                    onSkip = { stage = OnboardingStage.ACCOUNT },
                    onNext = {
                        if (pagerState.currentPage < slides.lastIndex) {
                            scope.launch {
                                val next = pagerState.currentPage + 1
                                if (reducedMotion) {
                                    pagerState.scrollToPage(next)
                                } else {
                                    pagerState.animateScrollToPage(next)
                                }
                            }
                        } else {
                            stage = OnboardingStage.ACCOUNT
                        }
                    },
                    onContinueOffline = onContinueOffline,
                )
            }

            OnboardingStage.ACCOUNT -> {
                accountContent { stage = OnboardingStage.WELCOME }
            }
        }
    }
}

@Composable
private fun WelcomeIntroStage(
    slides: List<WelcomeSlide>,
    pagerState: PagerState,
    reducedMotion: Boolean,
    onSkip: () -> Unit,
    onNext: () -> Unit,
    onContinueOffline: () -> Unit,
) {
    val appName = stringResource(R.string.app_name)
    val isLastSlide = pagerState.currentPage == slides.lastIndex
    val haptics = LocalHapticFeedback.current
    val nextInteraction = remember { MutableInteractionSource() }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxSize()
            .testTag("onboarding_welcome_stage"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = ScreenPadding, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = AdaptiveMaxContentWidth),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PitakaLogoMark(
                            size = 32.dp,
                            contentDescription = null,
                        )
                        Text(
                            text = appName,
                            style = PitakaAmountStyles.brandWordmark,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    TextButton(
                        onClick = onSkip,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("onboarding_skip_button"),
                    ) {
                        Text("Skip")
                    }
                }

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                ) { pageIndex ->
                    val slide = slides[pageIndex]
                    WelcomeSlidePage(
                        slide = slide,
                        pageIndex = pageIndex,
                        pagerState = pagerState,
                        isActive = pagerState.currentPage == pageIndex,
                        reducedMotion = reducedMotion,
                    )
                }

                if (isLastSlide) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp, bottom = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        WelcomePageIndicators(
                            pageCount = slides.size,
                            currentPage = pagerState.currentPage,
                            reducedMotion = reducedMotion,
                        )
                        PrimaryButton(
                            text = "Get started",
                            onClick = onNext,
                            modifier = Modifier.testTag("onboarding_next_button"),
                        )
                        TextButton(
                            onClick = onContinueOffline,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("onboarding_continue_offline_quick"),
                        ) {
                            Text("Start offline")
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        WelcomePageIndicators(
                            pageCount = slides.size,
                            currentPage = pagerState.currentPage,
                            reducedMotion = reducedMotion,
                        )

                        Button(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onNext()
                            },
                            interactionSource = nextInteraction,
                            shape = MaterialTheme.shapes.medium,
                            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 14.dp),
                            modifier = Modifier
                                .heightIn(min = 52.dp)
                                .tactilePress(
                                    interactionSource = nextInteraction,
                                    reducedMotion = reducedMotion,
                                )
                                .testTag("onboarding_next_button"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Next",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeSlidePage(
    slide: WelcomeSlide,
    pageIndex: Int,
    pagerState: PagerState,
    isActive: Boolean,
    reducedMotion: Boolean,
) {
    val largeFont = LocalDensity.current.fontScale >= 1.35f

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        val stageSize = if (largeFont) 244.dp else 286.dp
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (largeFont) 250.dp else 310.dp)
                .graphicsLayer {
                    if (!reducedMotion) {
                        val pageOffset = pagerState.getOffsetDistanceInPages(pageIndex).coerceIn(-1f, 1f)
                        val absOffset = abs(pageOffset)
                        val scaleValue = 1f - absOffset * 0.08f
                        scaleX = scaleValue
                        scaleY = scaleValue
                        translationX = pageOffset * size.width * 0.12f
                        rotationZ = pageOffset * -3.5f
                        alpha = (1f - absOffset * 0.35f).coerceIn(0.4f, 1f)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            when (slide) {
                WelcomeSlide.RESIBO -> WalletDeckResiboStage(
                    isActive = isActive,
                    reducedMotion = reducedMotion,
                    stageSize = stageSize,
                )

                WelcomeSlide.KWADERNO -> KwadernoBayadStage(
                    isActive = isActive,
                    reducedMotion = reducedMotion,
                    stageSize = stageSize,
                )

                WelcomeSlide.ALKANSYA -> AlkansyaCoinDropStage(
                    isActive = isActive,
                    reducedMotion = reducedMotion,
                    stageSize = stageSize,
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = slide.tapHint,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = slide.title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { heading() },
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = slide.subtitle,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
        )
    }
}

/**
 * Slide 1: Interactive 3-wallet fan (Bank, E-wallet, Cash) with an animated serrated thermal
 * Resibo slip printing out from the top. Tap to shuffle the front wallet card with spring physics.
 */
@Composable
private fun WalletDeckResiboStage(
    isActive: Boolean,
    reducedMotion: Boolean,
    stageSize: Dp = 286.dp,
) {
    val extended = PitakaThemeDefaults.colors
    val colorScheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }

    var frontCardIndex by remember { mutableIntStateOf(0) }
    val fanProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val resiboProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val shufflePulse = remember { Animatable(1f) }

    LaunchedEffect(isActive, reducedMotion) {
        if (reducedMotion) {
            fanProgress.snapTo(1f)
            resiboProgress.snapTo(1f)
            return@LaunchedEffect
        }
        if (isActive) {
            fanProgress.snapTo(0.2f)
            resiboProgress.snapTo(0f)
            coroutineScope {
                launch {
                    fanProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessLow),
                    )
                }
                launch {
                    delay(120L)
                    resiboProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f),
                    )
                }
            }
        }
    }

    LaunchedEffect(frontCardIndex, reducedMotion) {
        if (!reducedMotion && frontCardIndex > 0) {
            shufflePulse.snapTo(0.93f)
            shufflePulse.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.56f, stiffness = 500f),
            )
        }
    }

    val cardOrder = remember(frontCardIndex) {
        listOf(
            (frontCardIndex + 2) % 3,
            (frontCardIndex + 1) % 3,
            frontCardIndex % 3,
        )
    }

    val bankColor = extended.vaultHero.surface
    val bankAccent = extended.vaultHero.warningAccent
    val ewalletColor = extended.ewalletHero.surface
    val ewalletAccent = extended.ewalletHero.onSurface
    val cashColor = extended.walletCardColors(WalletKind.CASH).surface
    val cashAccent = extended.positiveContainer
    val frontCardLabel = when (frontCardIndex % 3) {
        0 -> "Cash"
        1 -> "E-wallet"
        else -> "Bank"
    }

    Box(
        modifier = Modifier
            .size(stageSize)
            .clip(MaterialTheme.shapes.large)
            .tactilePress(
                interactionSource = interactionSource,
                pressedScale = 0.97f,
                reducedMotion = reducedMotion,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = "Shuffle wallet cards",
            ) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                frontCardIndex = (frontCardIndex + 1) % 3
            }
            .semantics {
                contentDescription = "Interactive wallet deck showing $frontCardLabel card in front with printed receipt"
            }
            .testTag("onboarding_stage_resibo"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = shufflePulse.value
                    scaleY = shufflePulse.value
                },
        ) {
            val basePx = 286.dp.toPx()
            val stageScale = (size.minDimension / basePx).coerceAtMost(1f)
            val offsetX = (size.width - basePx * stageScale) / 2f
            val offsetY = (size.height - basePx * stageScale) / 2f
            translate(left = offsetX, top = offsetY) {
                scale(scale = stageScale, pivot = Offset.Zero) {
            val cx = basePx / 2f
            val cy = basePx / 2f + 14.dp.toPx()
            val fan = fanProgress.value
            val slip = resiboProgress.value

            // Soft ambient backdrop halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colorScheme.primary.copy(alpha = 0.14f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy - 8.dp.toPx()),
                    radius = basePx * 0.48f,
                ),
                radius = basePx * 0.48f,
                center = Offset(cx, cy - 8.dp.toPx()),
            )

            // Printed thermal Resibo slip rising from behind the wallet stack
            val slipWidth = 128.dp.toPx()
            val slipHeight = 84.dp.toPx()
            val slipTop = cy - 42.dp.toPx() - (slip * 76.dp.toPx())
            val slipLeft = cx - slipWidth / 2f

            if (slip > 0.02f) {
                clipRect(
                    left = 0f,
                    top = 0f,
                    right = basePx,
                    bottom = cy + 8.dp.toPx(),
                ) {
                    val slipPath = Path().apply {
                        val zigCount = 10
                        val zigW = slipWidth / zigCount
                        val zigH = 5.dp.toPx()
                        moveTo(slipLeft, slipTop + zigH)
                        for (i in 0 until zigCount) {
                            val peakX = slipLeft + i * zigW + zigW / 2f
                            val endX = slipLeft + (i + 1) * zigW
                            lineTo(peakX, slipTop)
                            lineTo(endX, slipTop + zigH)
                        }
                        lineTo(slipLeft + slipWidth, slipTop + slipHeight)
                        lineTo(slipLeft, slipTop + slipHeight)
                        close()
                    }
                    drawPath(path = slipPath, color = extended.resiboPaper)
                    drawPath(
                        path = slipPath,
                        color = extended.resiboBorder,
                        style = Stroke(width = 1.2.dp.toPx()),
                    )

                    // Check badge + clean abstract thermal receipt lines
                    val badgeCenter = Offset(slipLeft + 22.dp.toPx(), slipTop + 26.dp.toPx())
                    drawCircle(
                        color = extended.positiveContainer,
                        radius = 10.dp.toPx(),
                        center = badgeCenter,
                    )
                    drawPath(
                        path = Path().apply {
                            moveTo(badgeCenter.x - 4.dp.toPx(), badgeCenter.y)
                            lineTo(badgeCenter.x - 1.dp.toPx(), badgeCenter.y + 3.5.dp.toPx())
                            lineTo(badgeCenter.x + 5.dp.toPx(), badgeCenter.y - 3.5.dp.toPx())
                        },
                        color = extended.positive,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                    )
                    drawRoundRect(
                        color = extended.resiboInk.copy(alpha = 0.72f),
                        topLeft = Offset(slipLeft + 40.dp.toPx(), slipTop + 19.dp.toPx()),
                        size = Size(56.dp.toPx(), 6.dp.toPx()),
                        cornerRadius = CornerRadius(3.dp.toPx()),
                    )
                    drawRoundRect(
                        color = extended.resiboInk.copy(alpha = 0.25f),
                        topLeft = Offset(slipLeft + 40.dp.toPx(), slipTop + 30.dp.toPx()),
                        size = Size(38.dp.toPx(), 4.5.dp.toPx()),
                        cornerRadius = CornerRadius(2.dp.toPx()),
                    )
                    // Perforation dashes
                    val dashY = slipTop + 46.dp.toPx()
                    var dx = slipLeft + 12.dp.toPx()
                    while (dx < slipLeft + slipWidth - 14.dp.toPx()) {
                        drawLine(
                            color = extended.resiboBorder,
                            start = Offset(dx, dashY),
                            end = Offset(dx + 6.dp.toPx(), dashY),
                            strokeWidth = 1.2.dp.toPx(),
                        )
                        dx += 11.dp.toPx()
                    }
                    drawRoundRect(
                        color = extended.resiboInk.copy(alpha = 0.22f),
                        topLeft = Offset(slipLeft + 14.dp.toPx(), slipTop + 55.dp.toPx()),
                        size = Size(44.dp.toPx(), 4.5.dp.toPx()),
                        cornerRadius = CornerRadius(2.dp.toPx()),
                    )
                    drawRoundRect(
                        color = colorScheme.primary.copy(alpha = 0.75f),
                        topLeft = Offset(slipLeft + slipWidth - 38.dp.toPx(), slipTop + 54.dp.toPx()),
                        size = Size(24.dp.toPx(), 6.dp.toPx()),
                        cornerRadius = CornerRadius(3.dp.toPx()),
                    )
                }
            }

            // 3 physical fanned wallet cards
            val cardW = 186.dp.toPx()
            val cardH = 114.dp.toPx()
            val angles = listOf(-11f * fan, 9f * fan, 0f)
            val offsetsY = listOf(-14.dp.toPx() * fan, -6.dp.toPx() * fan, 8.dp.toPx())
            val offsetsX = listOf(-14.dp.toPx() * fan, 14.dp.toPx() * fan, 0f)

            cardOrder.forEachIndexed { layerIndex, cardType ->
                val centerCard = Offset(cx + offsetsX[layerIndex], cy + offsetsY[layerIndex])
                val angle = angles[layerIndex]
                val cardBg = when (cardType) {
                    0 -> cashColor
                    1 -> ewalletColor
                    else -> bankColor
                }
                val accent = when (cardType) {
                    0 -> cashAccent
                    1 -> ewalletAccent
                    else -> bankAccent
                }

                drawContext.canvas.save()
                drawContext.transform.rotate(degrees = angle, pivot = centerCard)
                val rectTopLeft = Offset(centerCard.x - cardW / 2f, centerCard.y - cardH / 2f)
                val cardRadius = CornerRadius(18.dp.toPx())

                // Subtle depth shadow
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.12f),
                    topLeft = rectTopLeft + Offset(0f, 5.dp.toPx()),
                    size = Size(cardW, cardH),
                    cornerRadius = cardRadius,
                )
                drawRoundRect(
                    color = cardBg,
                    topLeft = rectTopLeft,
                    size = Size(cardW, cardH),
                    cornerRadius = cardRadius,
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.18f),
                    topLeft = rectTopLeft,
                    size = Size(cardW, cardH),
                    cornerRadius = cardRadius,
                    style = Stroke(width = 1.dp.toPx()),
                )

                // Material craft signature per card type
                when (cardType) {
                    0 -> {
                        // Cash banknote guilloche seal & notched inner border
                        drawRoundRect(
                            color = accent.copy(alpha = 0.28f),
                            topLeft = rectTopLeft + Offset(10.dp.toPx(), 10.dp.toPx()),
                            size = Size(cardW - 20.dp.toPx(), cardH - 20.dp.toPx()),
                            cornerRadius = CornerRadius(10.dp.toPx()),
                            style = Stroke(width = 1.2.dp.toPx()),
                        )
                        drawCircle(
                            color = accent.copy(alpha = 0.25f),
                            radius = 22.dp.toPx(),
                            center = Offset(rectTopLeft.x + cardW - 36.dp.toPx(), centerCard.y),
                        )
                        drawPesoGlyph(
                            center = Offset(rectTopLeft.x + cardW - 36.dp.toPx(), centerCard.y),
                            radius = 12.dp.toPx(),
                            color = Color.White.copy(alpha = 0.92f),
                        )
                    }

                    1 -> {
                        // E-wallet contactless arcs
                        val arcOrigin = Offset(rectTopLeft.x + cardW - 34.dp.toPx(), rectTopLeft.y + 30.dp.toPx())
                        listOf(9.dp, 15.dp, 21.dp).forEach { r ->
                            val rp = r.toPx()
                            drawArc(
                                color = accent.copy(alpha = 0.45f),
                                startAngle = -45f,
                                sweepAngle = 90f,
                                useCenter = false,
                                topLeft = Offset(arcOrigin.x - rp, arcOrigin.y - rp),
                                size = Size(rp * 2f, rp * 2f),
                                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                            )
                        }
                    }

                    else -> {
                        // Bank EMV chip
                        val chipOrigin = Offset(rectTopLeft.x + 22.dp.toPx(), rectTopLeft.y + 24.dp.toPx())
                        drawRoundRect(
                            color = accent.copy(alpha = 0.85f),
                            topLeft = chipOrigin,
                            size = Size(30.dp.toPx(), 22.dp.toPx()),
                            cornerRadius = CornerRadius(5.dp.toPx()),
                        )
                        drawLine(
                            color = bankColor.copy(alpha = 0.45f),
                            start = chipOrigin + Offset(0f, 11.dp.toPx()),
                            end = chipOrigin + Offset(30.dp.toPx(), 11.dp.toPx()),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                }

                // Clean abstract label bars on bottom-left of each card
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.88f),
                    topLeft = Offset(rectTopLeft.x + 20.dp.toPx(), rectTopLeft.y + cardH - 36.dp.toPx()),
                    size = Size(54.dp.toPx(), 7.dp.toPx()),
                    cornerRadius = CornerRadius(3.5.dp.toPx()),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.42f),
                    topLeft = Offset(rectTopLeft.x + 20.dp.toPx(), rectTopLeft.y + cardH - 23.dp.toPx()),
                    size = Size(84.dp.toPx(), 5.dp.toPx()),
                    cornerRadius = CornerRadius(2.5.dp.toPx()),
                )

                drawContext.canvas.restore()
            }
                }
            }
        }
    }
}

/**
 * Slide 2: Tactile spiral-bound Kwaderno ledger page with ruled lines and a live animated
 * BAYAD ink stamp slam + ripple ring. Tap to re-stamp with haptic feedback.
 */
@Composable
private fun KwadernoBayadStage(
    isActive: Boolean,
    reducedMotion: Boolean,
    stageSize: Dp = 286.dp,
) {
    val extended = PitakaThemeDefaults.colors
    val colorScheme = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }

    var slamTrigger by remember { mutableIntStateOf(0) }
    val stampScale = remember { Animatable(if (reducedMotion) 1f else 1.85f) }
    val stampAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val stampRotation = remember { Animatable(if (reducedMotion) -6f else -18f) }
    val rippleProgress = remember { Animatable(0f) }

    LaunchedEffect(isActive, slamTrigger, reducedMotion) {
        if (reducedMotion) {
            stampScale.snapTo(1f)
            stampAlpha.snapTo(1f)
            stampRotation.snapTo(-6f)
            rippleProgress.snapTo(0f)
            return@LaunchedEffect
        }
        if (isActive) {
            if (slamTrigger == 0) delay(160L)
            stampScale.snapTo(1.9f)
            stampAlpha.snapTo(0f)
            stampRotation.snapTo(-18f)
            rippleProgress.snapTo(0f)

            coroutineScope {
                launch {
                    stampAlpha.animateTo(1f, tween(90))
                }
                launch {
                    stampScale.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(dampingRatio = 0.54f, stiffness = 560f),
                    )
                }
                launch {
                    stampRotation.animateTo(
                        targetValue = -6f,
                        animationSpec = spring(dampingRatio = 0.6f, stiffness = 460f),
                    )
                }
                launch {
                    delay(90L)
                    if (slamTrigger > 0) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    rippleProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(420, easing = PitakaMotion.EaseOutExpo),
                    )
                }
            }
        }
    }

    val stageScale = (stageSize / 286.dp).coerceAtMost(1f)
    Box(
        modifier = Modifier
            .size(stageSize)
            .clip(MaterialTheme.shapes.large)
            .tactilePress(
                interactionSource = interactionSource,
                pressedScale = 0.97f,
                reducedMotion = reducedMotion,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = "Stamp BAYAD on ledger",
            ) {
                slamTrigger++
            }
            .testTag("onboarding_stage_kwaderno"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val basePx = 286.dp.toPx()
            val drawScale = (size.minDimension / basePx).coerceAtMost(1f)
            val offsetX = (size.width - basePx * drawScale) / 2f
            val offsetY = (size.height - basePx * drawScale) / 2f
            translate(left = offsetX, top = offsetY) {
                scale(scale = drawScale, pivot = Offset.Zero) {
            val cx = basePx / 2f
            val cy = basePx / 2f

            // Ambient soft emerald halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        extended.positive.copy(alpha = 0.14f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = basePx * 0.48f,
                ),
                radius = basePx * 0.48f,
                center = Offset(cx, cy),
            )

            // Kwaderno notebook page
            val pageW = 204.dp.toPx()
            val pageH = 224.dp.toPx()
            val left = cx - pageW / 2f + 4.dp.toPx()
            val top = cy - pageH / 2f
            val pageCorner = CornerRadius(18.dp.toPx())

            // Shadow
            drawRoundRect(
                color = Color.Black.copy(alpha = 0.08f),
                topLeft = Offset(left + 2.dp.toPx(), top + 6.dp.toPx()),
                size = Size(pageW, pageH),
                cornerRadius = pageCorner,
            )
            // Paper body
            drawRoundRect(
                color = extended.resiboPaper,
                topLeft = Offset(left, top),
                size = Size(pageW, pageH),
                cornerRadius = pageCorner,
            )
            drawRoundRect(
                color = extended.resiboBorder,
                topLeft = Offset(left, top),
                size = Size(pageW, pageH),
                cornerRadius = pageCorner,
                style = Stroke(width = 1.2.dp.toPx()),
            )

            // Red vertical margin rule
            val marginX = left + 30.dp.toPx()
            drawLine(
                color = extended.negative.copy(alpha = 0.30f),
                start = Offset(marginX, top + 14.dp.toPx()),
                end = Offset(marginX, top + pageH - 14.dp.toPx()),
                strokeWidth = 1.2.dp.toPx(),
            )

            // Horizontal notebook rules
            val ruleStart = top + 40.dp.toPx()
            val ruleStep = 34.dp.toPx()
            repeat(5) { idx ->
                val y = ruleStart + idx * ruleStep
                drawLine(
                    color = extended.divider.copy(alpha = 0.72f),
                    start = Offset(left + 14.dp.toPx(), y),
                    end = Offset(left + pageW - 14.dp.toPx(), y),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            // Spiral binding rings along the left edge
            val ringCount = 6
            val ringStep = (pageH - 44.dp.toPx()) / (ringCount - 1)
            repeat(ringCount) { idx ->
                val ry = top + 22.dp.toPx() + idx * ringStep
                drawCircle(
                    color = extended.control,
                    radius = 4.dp.toPx(),
                    center = Offset(left + 11.dp.toPx(), ry),
                )
                drawArc(
                    color = colorScheme.outline.copy(alpha = 0.7f),
                    startAngle = 110f,
                    sweepAngle = 220f,
                    useCenter = false,
                    topLeft = Offset(left - 11.dp.toPx(), ry - 6.dp.toPx()),
                    size = Size(22.dp.toPx(), 12.dp.toPx()),
                    style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // Abstract ledger rows (person avatar dot + line + progress bar)
            val rowColors = listOf(colorScheme.primary, extended.warning, extended.positive)
            rowColors.forEachIndexed { idx, tone ->
                val ry = ruleStart + idx * ruleStep + 17.dp.toPx()
                drawCircle(
                    color = tone.copy(alpha = 0.22f),
                    radius = 9.dp.toPx(),
                    center = Offset(marginX + 16.dp.toPx(), ry),
                )
                drawCircle(
                    color = tone,
                    radius = 4.dp.toPx(),
                    center = Offset(marginX + 16.dp.toPx(), ry),
                )
                drawRoundRect(
                    color = extended.resiboInk.copy(alpha = 0.62f),
                    topLeft = Offset(marginX + 32.dp.toPx(), ry - 5.dp.toPx()),
                    size = Size((72 - idx * 10).dp.toPx(), 5.5.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                )
                drawRoundRect(
                    color = extended.resiboInk.copy(alpha = 0.20f),
                    topLeft = Offset(marginX + 32.dp.toPx(), ry + 4.dp.toPx()),
                    size = Size(42.dp.toPx(), 4.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
            }

            // Ink impact ripple on stamp slam
            val r = rippleProgress.value
            if (r > 0.01f && r < 0.99f) {
                val stampCenter = Offset(cx + 20.dp.toPx(), cy + 36.dp.toPx())
                drawCircle(
                    color = extended.positive.copy(alpha = (1f - r) * 0.45f),
                    radius = 24.dp.toPx() + r * 54.dp.toPx(),
                    center = stampCenter,
                    style = Stroke(width = (3.dp.toPx() * (1f - r)).coerceAtLeast(1f)),
                )
            }
                }
            }
        }

        // Physical BAYAD stamp slamming onto the lower-right of the Kwaderno
        Box(
            modifier = Modifier
                .padding(top = 74.dp * stageScale, start = 40.dp * stageScale)
                .graphicsLayer {
                    scaleX = stampScale.value * stageScale
                    scaleY = stampScale.value * stageScale
                    rotationZ = stampRotation.value
                    alpha = stampAlpha.value
                },
        ) {
            BayadStamp(
                compact = false,
                animateSlam = false,
                reducedMotion = true,
            )
        }
    }
}

/**
 * Slide 3: Interactive terracotta Alkansya vessel with spinning Peso coin drop, squash-and-stretch
 * landing physics, rising liquid meniscus, and sparkle burst when tapped.
 */
@Composable
private fun AlkansyaCoinDropStage(
    isActive: Boolean,
    reducedMotion: Boolean,
    stageSize: Dp = 286.dp,
) {
    val extended = PitakaThemeDefaults.colors
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }

    val fillSteps = remember { listOf(0.42f, 0.65f, 0.85f, 1.0f) }
    var tapCount by remember { mutableIntStateOf(0) }
    var targetFill by remember { mutableFloatStateOf(if (reducedMotion) 0.65f else 0.20f) }

    val animatedFill by animateFloatAsState(
        targetValue = targetFill,
        animationSpec = if (reducedMotion) snap() else PitakaMotion.LiquidSettleSpring,
        label = "onboardingAlkansyaFill",
    )

    val coinDrop = remember { Animatable(1f) }
    val coinSpin = remember { Animatable(0f) }
    val vesselScaleX = remember { Animatable(1f) }
    val vesselScaleY = remember { Animatable(1f) }
    val sparkleBurst = remember { Animatable(0f) }

    LaunchedEffect(isActive, tapCount, reducedMotion) {
        if (reducedMotion) {
            targetFill = fillSteps[tapCount % fillSteps.size]
            coinDrop.snapTo(1f)
            vesselScaleX.snapTo(1f)
            vesselScaleY.snapTo(1f)
            sparkleBurst.snapTo(0f)
            return@LaunchedEffect
        }
        if (isActive) {
            if (tapCount == 0) delay(120L)
            val nextFill = fillSteps[tapCount % fillSteps.size]
            coinDrop.snapTo(0f)
            coinSpin.snapTo(0f)
            sparkleBurst.snapTo(0f)

            coroutineScope {
                launch {
                    coinDrop.animateTo(1f, tween(260, easing = FastOutLinearInEasing))
                }
                launch {
                    coinSpin.animateTo(1.5f, tween(260, easing = LinearEasing))
                }
                launch {
                    delay(210L)
                    targetFill = nextFill
                    if (tapCount > 0) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    coroutineScope {
                        launch {
                            vesselScaleX.animateTo(1.09f, tween(70, easing = PitakaMotion.EaseOutExpo))
                            vesselScaleX.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 520f))
                        }
                        launch {
                            vesselScaleY.animateTo(0.91f, tween(70, easing = PitakaMotion.EaseOutExpo))
                            vesselScaleY.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 520f))
                        }
                        if (nextFill >= 0.99f) {
                            launch {
                                sparkleBurst.animateTo(1f, tween(480, easing = PitakaMotion.EaseOutExpo))
                            }
                        }
                    }
                }
            }
        }
    }

    val hero = extended.alkansyaHero
    val reached = animatedFill >= 0.96f
    val stageScale = (stageSize / 286.dp).coerceAtMost(1f)

    Box(
        modifier = Modifier
            .size(stageSize)
            .clip(MaterialTheme.shapes.large)
            .tactilePress(
                interactionSource = interactionSource,
                pressedScale = 0.97f,
                reducedMotion = reducedMotion,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClickLabel = "Drop a peso coin into Alkansya",
            ) {
                tapCount++
            }
            .testTag("onboarding_stage_alkansya"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val basePx = 286.dp.toPx()
            val drawScale = (size.minDimension / basePx).coerceAtMost(1f)
            val offsetX = (size.width - basePx * drawScale) / 2f
            val offsetY = (size.height - basePx * drawScale) / 2f
            translate(left = offsetX, top = offsetY) {
                scale(scale = drawScale, pivot = Offset.Zero) {
            val cx = basePx / 2f
            val vesselCy = basePx / 2f + 26.dp.toPx()

            // Warm terracotta ambient halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        extended.alkansyaClay.copy(alpha = 0.18f),
                        Color.Transparent,
                    ),
                    center = Offset(cx, vesselCy),
                    radius = basePx * 0.48f,
                ),
                radius = basePx * 0.48f,
                center = Offset(cx, vesselCy),
            )

            val vesselW = 152.dp.toPx()
            val vesselH = 148.dp.toPx()
            val vesselTop = vesselCy - vesselH / 2f
            val slotY = vesselTop + 14.dp.toPx()

            // Falling spinning Peso coin clipped at the coin slot line
            val drop = coinDrop.value
            if (drop < 0.995f) {
                val startY = 24.dp.toPx()
                val endY = slotY + 18.dp.toPx()
                val coinY = startY + (endY - startY) * drop
                val spinCos = cos(coinSpin.value * PI * 2.0).toFloat()
                val squashX = abs(spinCos).coerceAtLeast(0.22f)
                val coinR = 17.dp.toPx()

                clipRect(left = 0f, top = 0f, right = basePx, bottom = slotY) {
                    val coinCenter = Offset(cx, coinY)
                    scale(scaleX = squashX, scaleY = 1f, pivot = coinCenter) {
                        drawCircle(color = extended.warningContainer, radius = coinR, center = coinCenter)
                        drawCircle(
                            color = extended.warning,
                            radius = coinR,
                            center = coinCenter,
                            style = Stroke(width = 2.6.dp.toPx()),
                        )
                        drawPesoGlyph(
                            center = coinCenter,
                            radius = coinR * 0.52f,
                            color = extended.warning,
                        )
                    }
                }
            }

            // Celebration burst rays when Alkansya reaches 100%
            val burst = sparkleBurst.value
            if (burst > 0.01f && burst < 0.99f) {
                val rayCount = 8
                val alpha = (1f - burst).coerceIn(0f, 1f)
                repeat(rayCount) { i ->
                    val angleRad = (i * (360.0 / rayCount) - 90.0) * PI / 180.0
                    val innerR = 76.dp.toPx() + burst * 12.dp.toPx()
                    val outerR = 92.dp.toPx() + burst * 28.dp.toPx()
                    val start = Offset(
                        cx + cos(angleRad).toFloat() * innerR,
                        vesselCy + sin(angleRad).toFloat() * innerR,
                    )
                    val end = Offset(
                        cx + cos(angleRad).toFloat() * outerR,
                        vesselCy + sin(angleRad).toFloat() * outerR,
                    )
                    drawLine(
                        color = extended.warning.copy(alpha = alpha),
                        start = start,
                        end = end,
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }

            // Alkansya clay vessel with squash-and-stretch
            scale(scaleX = vesselScaleX.value, scaleY = vesselScaleY.value, pivot = Offset(cx, vesselCy + vesselH * 0.4f)) {
                val bodyRect = Rect(
                    left = cx - vesselW / 2f,
                    top = vesselTop,
                    right = cx + vesselW / 2f,
                    bottom = vesselTop + vesselH,
                )
                val bodyPath = Path().apply {
                    addRoundRect(
                        androidx.compose.ui.geometry.RoundRect(
                            rect = bodyRect,
                            topLeft = CornerRadius(42.dp.toPx(), 36.dp.toPx()),
                            topRight = CornerRadius(42.dp.toPx(), 36.dp.toPx()),
                            bottomLeft = CornerRadius(52.dp.toPx(), 46.dp.toPx()),
                            bottomRight = CornerRadius(52.dp.toPx(), 46.dp.toPx()),
                        ),
                    )
                }

                // Soft shadow under vessel
                drawOval(
                    color = Color.Black.copy(alpha = 0.12f),
                    topLeft = Offset(cx - vesselW * 0.40f, bodyRect.bottom - 4.dp.toPx()),
                    size = Size(vesselW * 0.80f, 14.dp.toPx()),
                )

                // Base vessel shell
                drawPath(path = bodyPath, color = hero.surface)

                // Rising liquid fill clipped to vessel silhouette
                clipPath(bodyPath) {
                    val fillH = vesselH * animatedFill.coerceIn(0.05f, 1f)
                    val waveY = bodyRect.bottom - fillH
                    val fillColorTop = if (reached) hero.positiveAccent else hero.warningAccent
                    val fillColorBottom = if (reached) {
                        extended.positive
                    } else {
                        extended.alkansyaClay
                    }

                    val wavePath = Path().apply {
                        moveTo(bodyRect.left, bodyRect.bottom)
                        lineTo(bodyRect.left, waveY)
                        cubicTo(
                            cx - vesselW * 0.22f,
                            waveY - 9.dp.toPx(),
                            cx + vesselW * 0.22f,
                            waveY + 9.dp.toPx(),
                            bodyRect.right,
                            waveY,
                        )
                        lineTo(bodyRect.right, bodyRect.bottom)
                        close()
                    }
                    drawPath(
                        path = wavePath,
                        brush = Brush.verticalGradient(
                            colors = listOf(fillColorTop, fillColorBottom),
                            startY = waveY,
                            endY = bodyRect.bottom,
                        ),
                    )
                }

                // Vessel border + ceramic specular highlight
                drawPath(
                    path = bodyPath,
                    color = hero.border,
                    style = Stroke(width = 1.6.dp.toPx()),
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.24f),
                    start = Offset(bodyRect.left + 18.dp.toPx(), bodyRect.top + 38.dp.toPx()),
                    end = Offset(bodyRect.left + 18.dp.toPx(), bodyRect.bottom - 38.dp.toPx()),
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round,
                )

                // Recessed coin slot on top
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.42f),
                    topLeft = Offset(cx - 24.dp.toPx(), slotY - 3.dp.toPx()),
                    size = Size(48.dp.toPx(), 6.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                )

                // High-contrast backing circle behind white Peso emblem
                drawCircle(
                    color = hero.footerSurface.copy(alpha = 0.76f),
                    radius = 22.dp.toPx(),
                    center = Offset(cx, vesselCy + 8.dp.toPx()),
                )
                drawPesoGlyph(
                    center = Offset(cx, vesselCy + 8.dp.toPx()),
                    radius = 12.dp.toPx(),
                    color = Color.White.copy(alpha = 0.92f),
                )
            }
                }
            }
        }

        // Crisp live progress badge near vessel bottom-right
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (reached) extended.positiveContainer else extended.fill,
            border = BorderStroke(1.dp, if (reached) extended.positive.copy(alpha = 0.4f) else extended.divider),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 26.dp * stageScale, bottom = 22.dp * stageScale)
                .semantics(mergeDescendants = true) {
                    liveRegion = LiveRegionMode.Polite
                    stateDescription = if (reached) "Alkansya goal reached" else "Alkansya fill"
                },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (reached) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = extended.positive,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Text(
                    text = "${(animatedFill * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (reached) extended.positive else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

private fun DrawScope.drawPesoGlyph(
    center: Offset,
    radius: Float,
    color: Color,
) {
    val strokeW = (radius * 0.22f).coerceAtLeast(1.6f)
    val stemX = center.x - radius * 0.28f
    val topY = center.y - radius * 0.65f
    val bottomY = center.y + radius * 0.68f
    val bowlMidY = center.y + radius * 0.06f

    val path = Path().apply {
        moveTo(stemX, bottomY)
        lineTo(stemX, topY)
        lineTo(center.x + radius * 0.16f, topY)
        cubicTo(
            center.x + radius * 0.60f,
            topY,
            center.x + radius * 0.60f,
            bowlMidY,
            center.x + radius * 0.16f,
            bowlMidY,
        )
        lineTo(stemX, bowlMidY)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = strokeW, cap = StrokeCap.Round),
    )

    val barLeft = center.x - radius * 0.54f
    val barRight = center.x + radius * 0.54f
    val barStroke = (radius * 0.16f).coerceAtLeast(1.3f)
    drawLine(
        color = color,
        start = Offset(barLeft, center.y - radius * 0.36f),
        end = Offset(barRight, center.y - radius * 0.36f),
        strokeWidth = barStroke,
        cap = StrokeCap.Round,
    )
    drawLine(
        color = color,
        start = Offset(barLeft, center.y - radius * 0.12f),
        end = Offset(barRight, center.y - radius * 0.12f),
        strokeWidth = barStroke,
        cap = StrokeCap.Round,
    )
}

@Composable
private fun WelcomePageIndicators(
    pageCount: Int,
    currentPage: Int,
    reducedMotion: Boolean,
) {
    val extended = PitakaThemeDefaults.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics {
            liveRegion = LiveRegionMode.Polite
            contentDescription = "Step ${currentPage + 1} of $pageCount"
        },
    ) {
        repeat(pageCount) { index ->
            val selected = index == currentPage
            val width by animateDpAsState(
                targetValue = if (selected) 28.dp else 8.dp,
                animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.72f, stiffness = 460f),
                label = "onboardingDotWidth",
            )
            val color by animateColorAsState(
                targetValue = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    extended.divider
                },
                animationSpec = if (reducedMotion) snap() else tween(180),
                label = "onboardingDotColor",
            )
            Box(
                modifier = Modifier
                    .height(8.dp)
                    .width(width)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}
