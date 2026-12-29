package com.cliuwu.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "addons")
data class AddonEntity(
    @PrimaryKey val baseUrl: String,
    val manifestId: String,
    val name: String,
    val description: String,
    val version: String,
    val manifestJson: String,
    val enabled: Boolean,
    val position: Int,
)
