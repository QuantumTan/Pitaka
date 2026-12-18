package com.pitaka.app.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pitaka.app.R
import com.pitaka.app.ui.auth.AuthScreen
import com.pitaka.app.ui.auth.AuthViewModel
import com.pitaka.app.ui.components.AdaptiveMaxContentWidth
import com.pitaka.app.ui.components.BayadStamp
import com.pitaka.app.ui.components.PitakaDivider
import com.pitaka.app.ui.components.PitakaLogoMark
import com.pitaka.app.ui.components.PitakaMotion
import com.pitaka.app.ui.components.PrimaryButton
import com.pitaka.app.ui.components.ScreenPadding
import com.pitaka.app.ui.components.passbookSpineCraft
import com.pitaka.app.ui.components.rememberReducedMotionEnabled
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class OnboardingStage {
    WELCOME,
    ACCOUNT,
}

private enum class WelcomeSlide(
    val eyebrow: String,
    val title: String,
    val body: String,
) {
    RESIBO(
        eyebrow = "Resibo",
        title = "Log every peso in seconds",
        body = "Keep cash, GCash, Maya, and bank balances in one clear ledger with a fast expression keypad and printed receipt confirmation.",
    ),
    KWADERNO(
        eyebrow = "Kwaderno",
        title = "Keep bills and utang clear",
        body = "Track recurring bills and personal debts grouped by person, record partial payments, and stamp settled entries BAYAD.",
    ),
    ALKANSYA(
        eyebrow = "Alkansya",
        title = "Grow your Alkansya with purpose",
        body = "Set aside real savings balances toward concrete goals. Everything stays private and stored locally on your phone.",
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
    pagerState: androidx.compose.foundation.pager.PagerState,
    reducedMotion: Boolean,
    onSkip: () -> Unit,
    onNext: () -> Unit,
    onContinueOffline: () -> Unit,
) {
    val appName = stringResource(R.string.app_name)
    val isLastSlide = pagerState.currentPage == slides.lastIndex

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
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PitakaLogoMark(
                            size = 34.dp,
                            contentDescription = null,
                        )
                        Text(
                            text = appName,
                            style = PitakaAmountStyles.brandWordmark,
                            color = MaterialTheme.colorScheme.onBackground,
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
                        reducedMotion = reducedMotion,
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    WelcomePageIndicators(
                        pageCount = slides.size,
                        currentPage = pagerState.currentPage,
                        reducedMotion = reducedMotion,
                    )

                    PrimaryButton(
                        text = if (isLastSlide) "Get started" else "Next",
                        onClick = onNext,
                        modifier = Modifier.testTag("onboarding_next_button"),
                    )

                    if (isLastSlide) {
                        TextButton(
                            onClick = onContinueOffline,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("onboarding_continue_offline_quick"),
                        ) {
                            Text("Skip account and start offline")
                        }
                    } else {
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeSlidePage(
    slide: WelcomeSlide,
    reducedMotion: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        when (slide) {
            WelcomeSlide.RESIBO -> ResiboCraftVisual()
            WelcomeSlide.KWADERNO -> KwadernoCraftVisual(reducedMotion = reducedMotion)
            WelcomeSlide.ALKANSYA -> AlkansyaCraftVisual()
        }

        Spacer(modifier = Modifier.height(26.dp))

        Text(
            text = slide.eyebrow.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = slide.title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.semantics { heading() },
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = slide.body,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResiboCraftVisual() {
    val extended = PitakaThemeDefaults.colors
    Surface(
        shape = MaterialTheme.shapes.large,
        color = extended.resiboPaper,
        border = BorderStroke(1.dp, extended.resiboBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp).size(22.dp),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "RESIBO SLIP",
                        style = MaterialTheme.typography.labelSmall,
                        color = extended.resiboInk.copy(alpha = 0.72f),
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Instant everyday logging",
                        style = MaterialTheme.typography.titleMedium,
                        color = extended.resiboInk,
                    )
                }
            }

            PitakaDivider()

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CraftPill(icon = Icons.Outlined.Payments, label = "Cash")
                CraftPill(icon = Icons.Outlined.Smartphone, label = "GCash & Maya")
                CraftPill(icon = Icons.Outlined.AccountBalance, label = "Banks")
            }

            Text(
                text = "Type math right in the keypad, attach local receipts, and undo in one tap.",
                style = MaterialTheme.typography.bodySmall,
                color = extended.resiboInk.copy(alpha = 0.78f),
            )
        }
    }
}

@Composable
private fun KwadernoCraftVisual(reducedMotion: Boolean) {
    val extended = PitakaThemeDefaults.colors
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
                .padding(start = 26.dp, end = 20.dp, top = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "KWADERNO LEDGER",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Bills & person-grouped utang",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                BayadStamp(
                    compact = true,
                    animateSlam = false,
                    reducedMotion = reducedMotion,
                )
            }

            PitakaDivider()

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                KwadernoFeatureRow(
                    title = "Recurring bills",
                    detail = "Due reminders before payday or billing dates",
                )
                KwadernoFeatureRow(
                    title = "Partial repayments",
                    detail = "Every payment updates your wallet balance cleanly",
                )
            }
        }
    }
}

@Composable
private fun KwadernoFeatureRow(
    title: String,
    detail: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AlkansyaCraftVisual() {
    val extended = PitakaThemeDefaults.colors
    val hero = extended.alkansyaHero
    Surface(
        shape = MaterialTheme.shapes.large,
        color = hero.surface,
        border = BorderStroke(1.dp, hero.border),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = hero.chipSurface,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Savings,
                            contentDescription = null,
                            tint = hero.onSurface,
                            modifier = Modifier.padding(10.dp).size(24.dp),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "ALKANSYA GOALS",
                            style = MaterialTheme.typography.labelSmall,
                            color = hero.onSurfaceMuted,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Backed by real savings",
                            style = MaterialTheme.typography.titleMedium,
                            color = hero.onSurface,
                        )
                    }
                }

                Text(
                    text = "Separate everyday spending from emergency funds, tuition, or travel goals without ever over-allocating.",
                    style = MaterialTheme.typography.bodySmall,
                    color = hero.onSurfaceMuted,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(hero.footerSurface)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = hero.positiveAccent,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Offline-first ledger saved on this device",
                    style = MaterialTheme.typography.labelMedium,
                    color = hero.onSurface,
                )
            }
        }
    }
}

@Composable
private fun CraftPill(
    icon: ImageVector,
    label: String,
) {
    val extended = PitakaThemeDefaults.colors
    Surface(
        shape = MaterialTheme.shapes.small,
        color = extended.control,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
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
            contentDescription = "Step ${currentPage + 1} of $pageCount"
        },
    ) {
        repeat(pageCount) { index ->
            val selected = index == currentPage
            val width by animateDpAsState(
                targetValue = if (selected) 24.dp else 8.dp,
                animationSpec = if (reducedMotion) tween(0) else tween(180),
                label = "onboardingDotWidth",
            )
            val color by animateColorAsState(
                targetValue = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    extended.divider
                },
                animationSpec = if (reducedMotion) tween(0) else tween(180),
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
