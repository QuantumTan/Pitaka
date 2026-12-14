package com.pitaka.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "people",
    indices = [Index(value = ["normalizedName"], unique = true)],
)
data class PersonEntity(
    @PrimaryKey val id: String,
    val name: String,
    val normalizedName: String,
    val note: String = "",
)
