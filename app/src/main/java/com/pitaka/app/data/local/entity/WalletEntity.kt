package com.pitaka.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.pitaka.app.data.local.model.WalletKind

@Entity(tableName = "wallets")
data class WalletEntity(
    @PrimaryKey val id: String,
    val name: String,
    val kind: WalletKind,
    val openingBalanceCentavos: Long,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
)
