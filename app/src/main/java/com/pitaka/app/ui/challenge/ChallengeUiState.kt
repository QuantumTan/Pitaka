package com.pitaka.app.ui.challenge

import com.pitaka.app.data.sync.ChallengeSyncStatus
import com.pitaka.app.domain.model.AuthSessionState
import com.pitaka.app.domain.model.ChallengeDetail
import com.pitaka.app.domain.model.ChallengeFilter
import com.pitaka.app.domain.model.ChallengeProgressSummary
import com.pitaka.app.domain.model.ChallengeSlip
import com.pitaka.app.domain.model.SavingsWalletBreakdown
import com.pitaka.app.domain.model.WalletKind
import com.pitaka.app.domain.model.WalletWithBalance

data class ChallengeUiState(
    val challenges: List<ChallengeProgressSummary> = emptyList(),
    val selectedChallengeId: String? = null,
    val activeDetail: ChallengeDetail? = null,
    val selectedFilter: ChallengeFilter = ChallengeFilter.ALL,
    val allWallets: List<WalletWithBalance> = emptyList(),
    val savingsBreakdowns: List<SavingsWalletBreakdown> = emptyList(),
    val defaultEverydayWalletId: String? = null,
    val profileDisplayName: String = "",
    val authSessionState: AuthSessionState = AuthSessionState.SignedOut,
    val isOnline: Boolean = true,
    val syncStatus: ChallengeSyncStatus = ChallengeSyncStatus(),
    val isLoading: Boolean = true,
) {
    val everydayWallets: List<WalletWithBalance> =
        allWallets.filter { !it.wallet.isArchived && it.wallet.kind != WalletKind.SAVINGS }

    val savingsWallets: List<WalletWithBalance> =
        allWallets.filter { !it.wallet.isArchived && it.wallet.kind == WalletKind.SAVINGS }

    val filteredSlips: List<ChallengeSlip>
        get() {
            val detail = activeDetail ?: return emptyList()
            val jar = detail.jar
            return when (selectedFilter) {
                ChallengeFilter.ALL -> detail.slips
                ChallengeFilter.MINE -> detail.slips.filter { it.isMine(jar) }
                ChallengeFilter.PARTNER -> detail.slips.filter { !it.isMine(jar) }
                ChallengeFilter.PENDING -> detail.slips.filter {
                    it.depositStatus == com.pitaka.app.domain.model.ChallengeDepositStatus.PENDING
                }
            }
        }

    val myPendingSlips: List<ChallengeSlip>
        get() {
            val detail = activeDetail ?: return emptyList()
            val jar = detail.jar
            return detail.slips.filter {
                it.isMine(jar) && it.depositStatus == com.pitaka.app.domain.model.ChallengeDepositStatus.PENDING
            }
        }
}
