package com.pitaka.app.domain.model

data class HomeLayoutPreferences(
    val showUpcomingCard: Boolean = true,
    val showBudgetsCard: Boolean = false,
    val showAlkansyaCard: Boolean = false,
    val showRoutineSuggestions: Boolean = true,
    val showChallengeCard: Boolean = true,
)
