package dev.ywjang.subnote.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [SubscriptionEntity::class], version = 1, exportSchema = true)
abstract class SubNoteDatabase : RoomDatabase() {
    abstract fun subscriptionDao(): SubscriptionDao

    companion object {
        const val NAME = "subnote.db"

        // 스키마를 바꾸면 버전을 올리고 마이그레이션을 addMigrations()로 등록한다.
        fun build(context: Context): SubNoteDatabase =
            Room.databaseBuilder(context, SubNoteDatabase::class.java, NAME).build()
    }
}
