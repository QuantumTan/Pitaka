package com.pitaka.app.domain.model

data class Label(
    val id: String,
    val name: String,
    val toneIndex: Int = 0,
    val createdAtMillis: Long = 0L,
)

data class LabelWithCount(
    val label: Label,
    val usageCount: Int,
)
