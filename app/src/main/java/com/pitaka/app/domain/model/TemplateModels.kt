package com.pitaka.app.domain.model

data class EntryTemplate(
    val id: String,
    val title: String,
    val direction: CategoryDirection,
    val amountCentavos: Long,
    val walletId: String?,
    val categoryId: String,
    val note: String,
    val sortOrder: Int = 0,
    val useCount: Int = 0,
)
