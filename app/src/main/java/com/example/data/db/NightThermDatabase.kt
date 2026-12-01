package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [RecordingSession::class, TemperatureReading::class],
  version = 1,
  exportSchema = false,
)
abstract class NightThermDatabase : RoomDatabase() {
  abstract fun sessionDao(): SessionDao
  abstract fun readingDao(): ReadingDao

  companion object {
    @Volatile private var instance: NightThermDatabase? = null

    fun getInstance(context: Context): NightThermDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                NightThermDatabase::class.java,
                "nighttherm.db",
              )
              .build()
              .also { instance = it }
        }
    }
  }
}
