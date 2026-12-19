package com.pitaka.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.pitaka.app.domain.model.WalletKind

@Entity(tableName = "wallets")
data class WalletEntity(
    @PrimaryKey val id: String,
    val name: String,
    val kind: WalletKind,
    val openingBalanceCentavos: Long,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0,
    @ColumnInfo(defaultValue = "0")
    val excludeFromTotal: Boolean = false,
    @ColumnInfo(defaultValue = "NULL")
    val creditLimitCentavos: Long? = null,
    @ColumnInfo(defaultValue = "NULL")
    val statementDayOfMonth: Int? = null,
    @ColumnInfo(defaultValue = "NULL")
    val dueDayOfMonth: Int? = null,
)
