package com.findx9pro.telemetry.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.findx9pro.telemetry.core.database.dao.TelemetryDao
import com.findx9pro.telemetry.core.database.entity.CalibrationEntity
import com.findx9pro.telemetry.core.database.entity.CapabilitySnapshotEntity
import com.findx9pro.telemetry.core.database.entity.DailyAggregateEntity
import com.findx9pro.telemetry.core.database.entity.MetricRegistryEntity
import com.findx9pro.telemetry.core.database.entity.TelemetrySampleEntity
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Database(
    entities = [
        TelemetrySampleEntity::class,
        MetricRegistryEntity::class,
        CalibrationEntity::class,
        CapabilitySnapshotEntity::class,
        DailyAggregateEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class TelemetryDatabase : RoomDatabase() {
    abstract fun telemetryDao(): TelemetryDao
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): TelemetryDatabase {
        return Room.databaseBuilder(
            context,
            TelemetryDatabase::class.java,
            "findx9pro_telemetry_wal.db"
        )
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onOpen(db: SupportSQLiteDatabase) {
                    super.onOpen(db)
                    db.query("PRAGMA page_size = 4096;").close()
                }
            })
            .build()
    }

    @Provides
    fun provideTelemetryDao(db: TelemetryDatabase): TelemetryDao = db.telemetryDao()
}
