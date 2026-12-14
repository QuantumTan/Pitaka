package com.pitaka.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.pitaka.app.data.local.model.CategoryDirection

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val name: String,
    val direction: CategoryDirection,
    val iconKey: String,
    val isSystem: Boolean = false,
    val sortOrder: Int = 0,
)
