package com.cliuwu.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [AddonEntity::class], version = 1, exportSchema = false)
abstract class CliuwuDatabase : RoomDatabase() {
    abstract fun addonDao(): AddonDao
}
