package com.pitaka.app

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pitaka.app.domain.LedgerOverview
import com.pitaka.app.domain.Money
import com.pitaka.app.domain.MonthlySummary
import com.pitaka.app.ui.theme.PitakaAmountStyles
import com.pitaka.app.ui.theme.PitakaTheme
import com.pitaka.app.ui.theme.PitakaThemeDefaults
import java.time.YearMonth
import java.time.ZoneId

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        val repository = (application as PitakaApplication).ledgerRepository

        setContent {
            PitakaTheme {
                val currentMonth = remember { YearMonth.now() }
                val overviewFlow = remember(currentMonth) {
                    repository.observeLedgerOverview(currentMonth, ZoneId.systemDefault())
                }
                val overview by overviewFlow.collectAsStateWithLifecycle(
                    initialValue = LedgerOverview(
                        totalMoneyCentavos = 0L,
                        everydayTotalCentavos = 0L,
                        totalSavingsCentavos = 0L,
                        monthlySummary = MonthlySummary(0L, 0L, emptyList()),
                    ),
                )

                FoundationShell(overview = overview)
            }
        }
    }
}

@Composable
private fun FoundationShell(
    overview: LedgerOverview,
    modifier: Modifier = Modifier,
) {
    val extendedColors = PitakaThemeDefaults.colors

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Pitaka",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )

            HorizontalDivider(color = extendedColors.hairlineRule)

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Total money",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = Money.formatPhp(overview.totalMoneyCentavos),
                    style = PitakaAmountStyles.hero,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                )
                Text(
                    text = "Everyday ${Money.formatPhp(overview.everydayTotalCentavos)} · Savings ${Money.formatPhp(overview.totalSavingsCentavos)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            HorizontalDivider(color = extendedColors.hairlineRule)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "This month income",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = Money.formatPhp(overview.monthlySummary.incomeCentavos, showSign = true),
                        style = PitakaAmountStyles.section,
                        color = extendedColors.savingsAccent,
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "This month expenses",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = Money.formatPhp(-overview.monthlySummary.expenseCentavos),
                        style = PitakaAmountStyles.section,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Milestone 1 foundation active. Ledger engine and Room v1 schema ready.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
